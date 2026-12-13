package com.nextgis.mobile.diagnostics;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.LinkedHashMap;
import java.util.Map;

/** Runs on the journal writer. Only the measured point stages affect the comparison:
 * the device fix, camera and temporary geometry seed are context, never a replacement. */
final class PointSummary {
    private static final int MAX = 64;
    private static final double TOLERANCE_METRES = .10;
    private final Map<Long,Point> operations = new LinkedHashMap<>();
    private int omitted;

    static double[] coordinates(JSONObject event) {
        if (event.has("lon") && event.has("lat"))
            return degrees(event.optDouble("lon"),event.optDouble("lat"));
        double x = event.optDouble("x"), y = event.optDouble("y");
        if (event.optInt("crs") == 4326) return degrees(x,y);
        if (event.optInt("crs") != 3857 || Math.abs(x)>20037509 || Math.abs(y)>20037509) return null;
        return degrees(Math.toDegrees(x/6378137.),Math.toDegrees(Math.atan(Math.sinh(y/6378137.))));
    }

    private static double[] degrees(double x, double y) {
        return Math.abs(x)<=180 && Math.abs(y)<=90 ? new double[]{x,y} : null;
    }

    private static double metres(double[] a,double[] b) {
        if (a==null || b==null) return Double.NaN;
        double h=Math.pow(Math.sin(Math.toRadians(a[1]-b[1])/2),2)
                + Math.cos(Math.toRadians(a[1])) * Math.cos(Math.toRadians(b[1]))
                * Math.pow(Math.sin(Math.toRadians(a[0]-b[0])/2),2);
        return 12742000 * Math.asin(Math.sqrt(Math.min(1,h)));
    }

    private static Object distance(double[] a,double[] b) {
        double d=metres(a,b);
        return Double.isFinite(d) ? Math.round(d*1000.)/1000. : JSONObject.NULL;
    }

    private static class Point {
        String source="unknown", from, to, previous, choice;
        long row=-1;
        double[] tap, selected, gps, camera, saved, previousPosition, display;
        double shift;
        boolean missing, launched, created;
        void stage(String label, double[] value) {
            if (value == null) { missing=true; return; }
            double delta=metres(previousPosition,value);
            if (to==null && delta>TOLERANCE_METRES) { from=previous; to=label; shift=delta; }
            previousPosition=value;
            previous=label;
        }
    }

    void observe(JSONObject item) {
        String label=item.optString("event");
        long op=item.optLong("op");
        if (op<=0 || !(label.startsWith("geometry.") || label.startsWith("form.")
                || label.startsWith("map.") || label.equals("sync.sent_geometry"))) return;
        Point p=operations.get(op);
        if (p==null) {
            if (!label.equals("geometry.create") && !label.equals("map.tap_wgs84")
                    && !label.equals("map.selected_wgs84") && !label.equals("form.launch")) return;
            if (operations.size()>=MAX) {
                Point removed=operations.remove(operations.keySet().iterator().next());
                if (removed.created || removed.launched) omitted++;
            }
            operations.put(op,p=new Point());
        }
        switch (label) {
            case "geometry.create":
                p.created=true; p.source=item.optString("source","unknown");
                if ("manual_tap".equals(p.source)) {
                    if (p.tap!=null) p.stage("map.tap_wgs84",p.tap);
                    p.stage("map.selected_wgs84",p.selected);
                }
                break;
            case "map.tap_wgs84": p.tap=coordinates(item);break;
            case "map.selected_wgs84":
                p.selected=coordinates(item);
                if (p.created) p.stage(label,p.selected);
                break;
            case "map.camera": p.camera=coordinates(item);break;
            case "form.device": case "geometry.device": p.gps=coordinates(item);break;
            case "form.launch": p.launched=true;break;
            case "form.geometry_choice": p.choice=item.optString("branch","unknown");break;
            case "form.committed": p.row=item.optLong("row",-1);break;
            case "geometry.overlay_applied": case "geometry.valid":
            case "form.outgoing": case "form.incoming": case "form.draft": case "form.to_database":
                p.stage(label,coordinates(item));break;
            case "form.readback": p.saved=coordinates(item);p.stage(label,p.saved);break;
            case "map.published": p.display=coordinates(item);p.stage(label,p.display);break;
        }
    }

    JSONObject finish() throws JSONException {
        JSONArray points=new JSONArray();
        for (Map.Entry<Long,Point> row:operations.entrySet()) {
            Point p=row.getValue();
            if (!p.created && !p.launched) continue;
            JSONObject value=new JSONObject().put("op",row.getKey()).put("source",p.source)
                    .put("row",p.row).put("branch",p.choice==null?"unknown":p.choice)
                    .put("sqlite_read",p.saved!=null).put("map_published",p.display!=null)
                    .put("saved_to_selection_m",distance(p.saved,p.selected))
                    .put("saved_to_gps_m",distance(p.saved,p.gps))
                    .put("saved_to_camera_m",distance(p.saved,p.camera))
                    .put("saved_to_display_m",distance(p.saved,p.display))
                    .put("tap_to_marker_m",distance(p.tap,p.selected))
                    .put("missing_stage",p.missing || p.saved==null || !p.launched);
            if (p.saved!=null) value.put("sqlite_lon",p.saved[0]).put("sqlite_lat",p.saved[1]);
            if (p.to!=null) value.put("first_from",p.from).put("first_to",p.to)
                    .put("shift_m",Math.round(p.shift*1000.)/1000.);
            points.put(value);
        }
        return new JSONObject().put("items",points).put("omitted",omitted);
    }

    static String text(JSONObject end) {
        JSONObject data=end.optJSONObject("points");
        JSONArray rows=data==null ? null:data.optJSONArray("items");
        if (rows==null || rows.length()==0) return "";
        StringBuilder text=new StringBuilder("\nPoint operations (metres, WGS84)\n");
        for(int i=0;i<rows.length();i++) {
            JSONObject p=rows.optJSONObject(i);
            if(p==null) continue;
            text.append("op ").append(p.optLong("op")).append("  ").append(p.optString("source"))
                    .append("  choice ").append(p.optString("branch")).append("  SQLite ")
                    .append(p.optLong("row")).append("  ").append(p.optString("sqlite_lon","?"))
                    .append(", ").append(p.optString("sqlite_lat","?"))
                    .append("\nselection ").append(p.opt("saved_to_selection_m"))
                    .append("  GPS ").append(p.opt("saved_to_gps_m"))
                    .append("  camera ").append(p.opt("saved_to_camera_m"))
                    .append("  map source ").append(p.opt("saved_to_display_m"))
                    .append("\nFirst observed shift ");
            if(p.has("first_to")) text.append(p.optString("first_from")).append(" -> ").append(p.optString("first_to"))
                    .append("  ").append(p.opt("shift_m")).append(" m");
            else text.append(p.optBoolean("missing_stage") ? "insufficient stages" : "none observed");
            if (!p.optBoolean("map_published")) text.append("  map source unobserved");
            text.append("\n");
        }
        return text.toString();
    }
}
