package com.nextgis.mobile.diagnostics;

import com.nextgis.mobile.util.ProductionTelemetry;
import com.nextgis.maplib.util.UnderlayFiles;
import io.sentry.RequestDetails;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** A manual report owns its own immutable ZIP and event. Never enters the automatic SDK cache. */
public final class FieldDelivery {
    private static volatile RequestDetails target;
    public static void configure(RequestDetails details) {
        if (ProductionTelemetry.enabled() && "https".equals(details.getUrl().getProtocol())) target=details;
    }
    private FieldDelivery() {}

    static String sha(File file) throws Exception {
        MessageDigest md=MessageDigest.getInstance("SHA-256");
        try (InputStream in=new FileInputStream(file)) {
            byte[] buf=new byte[32768];
            for (int size; (size=in.read(buf))!=-1;) md.update(buf,0,size);
        }
        StringBuilder value=new StringBuilder();
        for(byte b:md.digest()) value.append(String.format(Locale.ROOT,"%02x",b&255));
        return value.toString();
    }

    static byte[] envelope(JSONObject start,JSONObject end,String url,String hash) throws JSONException {
        String id=start.getString("event_id");
        JSONObject event=new JSONObject().put("event_id",id).put("platform","java").put("level","info")
                .put("timestamp",start.getLong("start")/1000.0)
                .put("logger","mobile.field").put("message","DIAG-01 / "+start.getString("flavor")+" / "+id)
                .put("fingerprint",new JSONArray().put("mobile-field-report").put(id))
                .put("release",start.getString("version")+"+"+start.getInt("build"))
                .put("tags",new JSONObject().put("brand",start.getString("flavor")).put("type","field_report")
                        .put("stop",end.optString("reason")).put("revision",start.getString("revision")))
                .put("extra",new JSONObject().put("event_id",id).put("artifacts_url",url)
                        .put("archive_sha256",hash).put("marks",end.optInt("bookmarks"))
                        .put("lost",end.optString("lost","unknown")).put("duration_ms",end.optLong("duration",-1)));
        String payload=event.toString();
        return (new JSONObject().put("event_id",id).toString()+"\n"+
                new JSONObject().put("type","event").put("length",payload.getBytes(StandardCharsets.UTF_8).length)
                +"\n"+payload+"\n").getBytes(StandardCharsets.UTF_8);
    }

    static HttpURLConnection connect(URL url,String method,int size) throws IOException {
        HttpURLConnection c=(HttpURLConnection)url.openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(30000);
        c.setInstanceFollowRedirects(false);
        c.setUseCaches(false);
        c.setDoOutput(true);
        c.setRequestMethod(method);
        c.setFixedLengthStreamingMode(size);
        return c;
    }

    static boolean submit(File dir) throws Exception {
        if (!ProductionTelemetry.enabled()) return fail(dir,"build");
        RequestDetails details=target;
        String base=ProductionTelemetry.artifactEndpoint();
        if (details==null || !"https://apps-geonical.ru/error-artifacts".equals(base)
                || ProductionTelemetry.artifactToken().isEmpty()) return fail(dir,"config");
        return deliver(dir,base,ProductionTelemetry.artifactToken(),details.getUrl(),details.getHeaders());
    }

    static boolean fail(File dir,String reason) throws IOException {
        FieldReport.write(dir,"error",reason);
        return false;
    }

    static boolean deliver(File dir,String base,String token,URL eventUrl,Map<String,String> headers) throws Exception {
        synchronized (FieldRecorder.REPORT_LOCK) {
            return sendLocked(dir,base,token,eventUrl,headers);
        }
    }

    private static boolean sendLocked(File dir,String base,String token,URL eventUrl,Map<String,String> headers) throws Exception {
        String id=dir.getName();
        File zip=new File(dir,"report.zip");
        String hash=FieldReport.read(dir,"sealed");
        if (!zip.isFile() || !sha(zip).equals(hash)) return fail(dir,"hash");
        if (zip.length()>RecorderPolicy.ZIP) return fail(dir,"413");
        FieldReport.validate(zip,id);
        if (FieldReport.delivered(dir)) return true;
        if (!FieldReport.accepted(dir,"uploaded")) {
            HttpURLConnection c=connect(new URL(base+"/api/"+id),"PUT",(int)zip.length());
            try {
                c.setRequestProperty("Authorization","Bearer "+token);
                c.setRequestProperty("Content-Type","application/zip");
                c.setRequestProperty("X-Content-SHA256",hash);
                try(OutputStream out=c.getOutputStream()) { java.nio.file.Files.copy(zip.toPath(),out); }
                int status=c.getResponseCode();
                if (RecorderPolicy.temporary(status)) throw new IOException();
                if (status!=200 && status!=201) return fail(dir,"zip "+status);
                try(InputStream in=c.getInputStream()) {
                    JSONObject ack=new JSONObject(new String(UnderlayFiles.readBounded(in,4096),StandardCharsets.UTF_8));
                    if (!id.equals(ack.optString("event_id")) || !hash.equals(ack.optString("sha256")))
                        return fail(dir,"ack");
                }
                FieldReport.write(dir,"uploaded",hash);
                if (FieldRecorder.observer!=null) FieldRecorder.MAIN.post(FieldRecorder.observer::refresh);
            } finally {c.disconnect();}
        }
        File pending = new File(dir,"event.envelope");
        if (!pending.exists()) {
            JSONObject start=new JSONObject(FieldReport.read(dir,"start"));
            if (!id.equals(start.optString("event_id"))) return fail(dir,"event_identity");
            byte[] frozen=envelope(start,new JSONObject(FieldReport.read(dir,"end")),base+"/events/"+id,hash);
            FieldReport.write(dir,"event.envelope",new String(frozen,StandardCharsets.UTF_8));
        }
        byte[] bytes=FieldReport.read(dir,"event.envelope").getBytes(StandardCharsets.UTF_8);
        if (!matchesEnvelope(bytes,id,hash)) return fail(dir,"event_identity");
        HttpURLConnection c=connect(eventUrl,"POST",bytes.length);
        try {
            for(Map.Entry<String,String> h:headers.entrySet()) c.setRequestProperty(h.getKey(),h.getValue());
            c.setRequestProperty("Content-Type","application/x-sentry-envelope");
            try(OutputStream out=c.getOutputStream()) {out.write(bytes);}
            int status=c.getResponseCode();
            if (RecorderPolicy.temporary(status)) throw new IOException();
            if (status<200 || status>=300) return fail(dir,"event "+status);
            try(InputStream input=c.getInputStream()) {
                String response = new String(UnderlayFiles.readBounded(input,4096),StandardCharsets.UTF_8).trim();
                if (!eventAccepted(response,id)) return fail(dir,"event_ack");
            }
            FieldReport.write(dir,"sent",hash);
            return true;
        } finally { c.disconnect(); }
    }

    static boolean matchesEnvelope(byte[] bytes,String id,String hash) {
        try {
            String[] lines=new String(bytes,StandardCharsets.UTF_8).split("\n");
            if (lines.length!=3 || !id.equals(new JSONObject(lines[0]).optString("event_id"))) return false;
            JSONObject event=new JSONObject(lines[2]);
            return id.equals(event.optString("event_id"))
                    && hash.equals(event.getJSONObject("extra").optString("archive_sha256"));
        } catch (JSONException invalid) {return false;}
    }

    static boolean eventAccepted(String response,String id) {
        try {
            JSONObject ack=new JSONObject(response);
            if (!ack.has("id") && !ack.has("event_id")) return false;
            return (!ack.has("id") || id.equals(ack.opt("id")))
                    && (!ack.has("event_id") || id.equals(ack.opt("event_id")));
        } catch (JSONException badReply) { return false; }
    }
}
