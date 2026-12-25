package com.nextgis.mobile.diagnostics;

import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class PointSummaryTest {
    private static JSONObject at(String label,long op,double lon,double lat) throws Exception {
        return new JSONObject().put("event",label).put("op",op).put("lon",lon).put("lat",lat);
    }
    private static void marker(PointSummary p,long op) throws Exception {
        p.observe(at("map.tap_wgs84",op,37,56));
        p.observe(at("map.camera",op,35,57));
        p.observe(at("map.selected_wgs84",op,37,56));
        p.observe(at("geometry.create",op,0,0).put("source","manual_tap"));
        p.observe(at("geometry.seed",op,38,55));
        p.observe(at("geometry.overlay_applied",op,37,56));
        p.observe(at("form.launch",op,0,0));
        p.observe(at("form.incoming",op,37,56));
    }
    @Test public void markerBeforeCreateAndTemporaryDeviceSeedRemainDistinct() throws Exception {
        PointSummary p=new PointSummary(); marker(p,23);
        p.observe(at("form.device",23,38,55));
        p.observe(at("form.geometry_choice",23,0,0).put("branch","gps_change_flag_reset"));
        p.observe(at("form.to_database",23,38,55));
        p.observe(at("form.committed",23,0,0).put("row",10000001));
        p.observe(at("form.readback",23,38,55));
        JSONObject row=p.finish().getJSONArray("items").getJSONObject(0);
        assertEquals(0,row.getDouble("saved_to_gps_m"),0);
        assertTrue(row.getDouble("saved_to_selection_m")>120000);
        assertTrue(row.getDouble("saved_to_camera_m")>200000);
        assertEquals("form.incoming",row.getString("first_from"));
        assertEquals("form.to_database",row.getString("first_to"));
        assertEquals("gps_change_flag_reset",row.getString("branch"));
        assertEquals(10000001,row.getLong("row"));
    }

    @Test public void interleavedFormsAndProjectedReadbackDoNotInventGpsOrShift() throws Exception {
        PointSummary p=new PointSummary(); marker(p,4);marker(p,8);
        p.observe(at("form.device",8,1,2));
        p.observe(new JSONObject().put("event","form.readback").put("op",4).put("crs",3857)
                .put("x",6378137*Math.toRadians(37)).put("y",6378137*Math.log(Math.tan(Math.toRadians(73)))));
        p.observe(at("form.readback",8,37,56));
        p.observe(at("map.published",4,37,56));
        JSONObject a=p.finish().getJSONArray("items").getJSONObject(0);
        assertTrue(a.isNull("saved_to_gps_m"));assertFalse(a.has("first_to"));
        assertEquals(0,a.getDouble("saved_to_display_m"),.001);
        assertTrue(p.finish().getJSONArray("items").getJSONObject(1).getDouble("saved_to_gps_m")>1000);
    }
    @Test public void missingGeometryIsReportedRatherThanTreatedAsOrigin() throws Exception {
        PointSummary p=new PointSummary();marker(p,1);
        p.observe(new JSONObject().put("event","form.readback").put("op",1).put("x",0).put("y",0));
        JSONObject row=p.finish().getJSONArray("items").getJSONObject(0);
        assertFalse(row.getBoolean("sqlite_read"));assertTrue(row.getBoolean("missing_stage"));
        assertTrue(row.isNull("saved_to_selection_m"));
    }
}
