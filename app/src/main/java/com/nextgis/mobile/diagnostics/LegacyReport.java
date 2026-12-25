package com.nextgis.mobile.diagnostics;

import com.hypertrack.hyperlog.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.regex.*;
import org.json.*;

/** Read-only projection of historical HyperLog. Free text, raw tags, UUIDs and network bodies stay local. */
final class LegacyReport {
    private static final Pattern VALUE=Pattern.compile("(?:^| )(acc|ageMs|gpsAgeMs|netAgeMs|sats|lat|lon|http_status|elapsed_ms|attempts|count|duration|status)=(-?[0-9]{1,16}(?:\\.[0-9]{1,14})?)(?:$|(?= ))");
    private static final List<String> KNOWN=Arrays.asList("NGID_LOGIN","GNSS","GPS","BLE GNSS","NMEA","FormSave",
            "LayerFillService","TileDownloadService","Sync","Project","Updater","Map","Track","SQLite","Geometry");
    private LegacyReport() {}
    static JSONObject select(String message,String severity,boolean gps) throws JSONException {
        if (message==null) return null;
        String type="other";
        for(String name:KNOWN) if(message.startsWith(name)) {type=name;break;}
        boolean location=type.equals("GNSS")||type.equals("BLE GNSS")||type.equals("NMEA")||type.equals("GPS");
        if (location!=gps) return null;
        JSONObject event=new JSONObject().put("event",gps?"legacy.gps":"legacy.app").put("type",type);
        if (severity!=null && severity.matches("(?i)verbose|debug|info|warn|error|assert|[VDIWE]")) event.put("level",severity);
        if (!type.equals("other")) {
            Matcher match=VALUE.matcher(message.substring(0,Math.min(2048,message.length())));
            while(match.find()) {
                String key=match.group(1);
                if(!gps && (key.equals("lat") || key.equals("lon")))continue;
                event.put(key,Double.parseDouble(match.group(2)));
            }
        }
        return event;
    }
    static File collect(boolean gps,int minutes) throws Exception {
        long now=System.currentTimeMillis(),since=now-minutes*60000L;
        int pages=HyperLog.getDeviceLogBatchCount();
        if(pages<=0) return null;
        if(FieldReport.list().size()>=6)throw new IOException();
        File dir=new File(FieldRecorder.root,UUID.randomUUID().toString().replace("-",""));
        FieldRecorder.Session session=new FieldRecorder.Session(dir,0);
        if(!dir.mkdirs())throw new IOException();
        int n=0;
        boolean keep=false;
        try {
            JSONObject start=FieldReport.header(session).put("source",(gps?"GPS":"HyperLog")+" · "+minutes+" min")
                    .put("from",since).put("until",now).put("kind","mobile-legacy-projection");
            FieldReport.write(dir,"start",start.toString());
            try(FileOutputStream stream=new FileOutputStream(new File(dir,"events.jsonl"));
                BufferedOutputStream out=new BufferedOutputStream(stream)) {
                for(int p=Math.max(1,pages-3);p<=pages;p++) {
                    List<DeviceLogModel> logs=HyperLog.getDeviceLogs(false,p);
                    if(logs==null)continue;
                    for(DeviceLogModel row:logs) {
                        long timestamp;
                        try { timestamp=Instant.parse(row.getTimeStamp()).toEpochMilli(); }
                        catch(RuntimeException invalid){continue;}
                        if(timestamp<since || timestamp>now)continue;
                        JSONObject item=select(row.getMessage(),row.getLogLevelName(),gps);
                        if(item==null)continue;
                        item.put("seq",++n).put("wall",timestamp).put("ms",timestamp-since);
                        out.write((item.toString()+"\n").getBytes(StandardCharsets.UTF_8));
                    }
                }
            }
            if(n==0)return null;
            FieldReport.write(dir,"end",new JSONObject().put("reason","export").put("count",n)
                    .put("limited",pages>4).put("duration",now-since).toString());
            keep=true;
            return dir;
        } finally { if(!keep)FieldReport.erase(dir); }
    }
}
