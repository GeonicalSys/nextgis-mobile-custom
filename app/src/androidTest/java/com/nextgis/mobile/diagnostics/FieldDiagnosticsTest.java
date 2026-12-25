package com.nextgis.mobile.diagnostics;

import android.app.*;
import android.content.*;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.nextgis.maplib.util.FieldTrace;
import com.nextgis.mobile.util.VerificationEnvironment;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.ZipFile;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class FieldDiagnosticsTest {
    private final Instrumentation inst=InstrumentationRegistry.getInstrumentation();
    private Context app;
    private File dir;
    @Before public void check() {
        app=inst.getTargetContext();
        VerificationEnvironment.requireIsolated(app);
        assertFalse(FieldRecorder.running());
        assertFalse(FieldTrace.active());
    }
    private void flush() throws Exception {FieldRecorder.IO.submit(()->{}).get(15,TimeUnit.SECONDS);}
    @After public void clean() throws Exception {
        if (app==null) return;
        FieldRecorder.stop(FieldRecorder.current,"test");
        flush();
        if(dir!=null && dir.isDirectory())FieldReport.erase(dir);
        FieldRecorder.arm(false);
    }
    @Test public void controlScreenAndUnattendedDeadline() throws Exception {
        Activity a=inst.startActivitySync(new Intent(app,DiagnosticActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        assertNotNull(a);
        inst.runOnMainSync(a::finish);
        inst.waitForIdleSync();
        assertTrue(FieldRecorder.begin(1800000-2200));
        dir=FieldRecorder.current.dir;
        assertFalse(FieldRecorder.start());
        assertFalse(FieldRecorder.arm(true));
        FieldRecorder.mark();
        SystemClock.sleep(3400);
        assertNull(FieldRecorder.current);
        assertFalse(FieldTrace.active());
        FieldTrace.event("should_never_appear");
        flush();
        JSONObject end=new JSONObject(FieldReport.read(dir,"end"));
        assertEquals("timeout",end.getString("reason"));
        assertEquals(1800000,end.getLong("duration"));
        assertEquals(1,end.getInt("bookmarks"));
        assertFalse(FieldReport.read(dir,"events.jsonl").contains("should_never_appear"));
        assertFalse(new File(dir,"queued").exists());
    }
    @Test public void independentGpsAndLocalReport() throws Exception {
        SharedPreferences prefs=androidx.preference.PreferenceManager.getDefaultSharedPreferences(app);
        boolean old=prefs.getBoolean("verbose_log",false);
        try {
            for(boolean enabled:new boolean[]{false,true}) {
                prefs.edit().putBoolean("verbose_log",enabled).commit();
                assertTrue(FieldRecorder.arm(true));
                assertTrue(FieldRecorder.start());
                dir=FieldRecorder.current.dir;
                assertFalse(new File(FieldRecorder.root,"once").exists());
                FieldTrace.event("form.complete","op",43);
                FieldRecorder.mark();
                FieldRecorder.stop(FieldRecorder.current,"user");
                flush();
                assertEquals(enabled,prefs.getBoolean("verbose_log",!enabled));
                assertFalse(FieldTrace.active());
                try(ZipFile zip=new ZipFile(FieldReport.archive(dir,"test"))) {
                    assertNotNull(zip.getEntry("summary.txt"));
                    assertNotNull(zip.getEntry("events.jsonl"));
                    assertNotNull(zip.getEntry("device.json"));
                    assertNull(zip.getEntry("report.envelope"));
                    assertTrue(FieldReport.read(dir,"events.jsonl").contains("form.complete"));
                }
                assertFalse(new File(dir,"queued").exists());
                FieldReport.erase(dir);
            }
        } finally { prefs.edit().putBoolean("verbose_log",old).commit(); }
    }
    @Test public void recoveryTrimsPartialJsonAndDoesNotRestartOrSend() throws Exception {
        assertTrue(FieldRecorder.start());
        dir=FieldRecorder.current.dir;
        FieldRecorder.mark();
        FieldRecorder.stop(FieldRecorder.current,"user");
        flush();
        String complete=FieldReport.read(dir,"events.jsonl");
        assertTrue(complete.endsWith("\n"));
        Files.delete(new File(dir,"end").toPath());
        try(FileOutputStream stream=new FileOutputStream(new File(dir,"events.jsonl"),true)) {
            stream.write("{partial".getBytes(StandardCharsets.UTF_8));
        }
        FieldReport.recover(dir,app);
        assertEquals(complete,FieldReport.read(dir,"events.jsonl"));
        assertEquals(1,new JSONObject(FieldReport.read(dir,"end")).getInt("bookmarks"));
        assertEquals("interrupted",new JSONObject(FieldReport.read(dir,"end")).getString("reason"));
        assertFalse(FieldRecorder.running());
        assertFalse(new File(dir,"queued").exists());
    }
    /** The flag change exists only in the test Intent. Real form save, provider, SQLite,
     * journal and archive are used for both the control and the injected failure. */
    @Test public void pointHandoffIdentifiesGpsFallbackAndActualDatabaseValue() throws Exception {
        com.nextgis.maplibui.GISApplication application=(com.nextgis.maplibui.GISApplication)app.getApplicationContext();
        assertNull(com.nextgis.maplibui.util.FeatureFormDraftStore.load(app));
        com.nextgis.maplib.map.MapContentProviderHelper map=(com.nextgis.maplib.map.MapContentProviderHelper)application.getMap();
        String name="diag_control_"+UUID.randomUUID().toString().replace("-","");
        com.nextgis.maplibui.mapui.VectorLayerUI layer=new com.nextgis.maplibui.mapui.VectorLayerUI(application,new File(map.getPath(),name));
        layer.setName("DIAG-01 control");map.addLayer(layer);
        layer.create(com.nextgis.maplib.util.GeoConstants.GTPoint,Collections.emptyList());
        layer.setIsEditable(true);
        try {
            assertTrue(FieldRecorder.start());dir=FieldRecorder.current.dir;
            for (int i=0;i<3;i++) {
                boolean inject=i==1;
                long op=FieldTrace.tap();
                FieldTrace.event("map.tap_wgs84","op",op,"lon",37.1,"lat",55.1);
                FieldTrace.event("map.camera","op",op,"lon",36.9,"lat",55.3);
                com.nextgis.maplib.datasource.GeoPoint chosen=new com.nextgis.maplib.datasource.GeoPoint(37.1,55.1);
                chosen.setCRS(4326);
                FieldTrace.point("map.selected_wgs84",chosen);
                assertEquals(op,FieldTrace.beginPoint("manual_tap",layer.getId()));
                assertTrue(chosen.project(3857));
                FieldTrace.point("geometry.overlay_applied",chosen);
                assertEquals(op,FieldTrace.handoff(layer.getId(),true));
                FieldTrace.event("form.launch","op",op,"layer",layer.getId(),"changed",true,"new",true);
                FieldTrace.point("form.outgoing",chosen,op,3857);
                Intent intent=new Intent(app,com.nextgis.maplibui.activity.ModifyAttributesActivity.class)
                        .putExtra(com.nextgis.maplibui.util.ConstantsUI.KEY_LAYER_ID,layer.getId())
                        .putExtra(com.nextgis.maplibui.util.ConstantsUI.KEY_FEATURE_ID,-1L)
                        .putExtra(com.nextgis.maplibui.util.ConstantsUI.KEY_GEOMETRY,chosen)
                        .putExtra(com.nextgis.maplibui.util.ConstantsUI.KEY_GEOMETRY_CHANGED,!inject)
                        .putExtra("diagnostics.form",op);
                java.lang.reflect.Field position=com.nextgis.maplibui.activity.ModifyAttributesActivity.class
                        .getDeclaredField("mLocation");
                position.setAccessible(true);
                final int n=i;
                try (androidx.test.core.app.ActivityScenario<com.nextgis.maplibui.activity.ModifyAttributesActivity> form=
                             androidx.test.core.app.ActivityScenario.launch(intent)) {
                    if (i==2) form.recreate();
                    form.onActivity(activity -> {
                        android.location.Location gps=new android.location.Location("gps");
                        gps.setLongitude(37.4);gps.setLatitude(55.4);gps.setAccuracy(3);
                        gps.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());
                        try { position.set(activity,n==2?null:gps); }
                        catch (IllegalAccessException failure) {throw new AssertionError(failure);}
                        FieldRecorder.mark();
                        android.widget.PopupMenu menu=new android.widget.PopupMenu(activity,new android.view.View(activity));
                        activity.onOptionsItemSelected(menu.getMenu().add(0,com.nextgis.maplibui.R.id.menu_apply,0,"Save"));
                    });
                    long until=SystemClock.elapsedRealtime()+15000;
                    while (SystemClock.elapsedRealtime()<until && (android.database.DatabaseUtils.queryNumEntries(
                            map.getDatabase(false),name)!=i+1 || com.nextgis.maplibui.util.FeatureFormDraftStore.load(app)!=null))
                        Thread.sleep(50);
                    assertEquals(i+1,android.database.DatabaseUtils.queryNumEntries(map.getDatabase(false),name));
                    assertNull(com.nextgis.maplibui.util.FeatureFormDraftStore.load(app));
                    try (android.database.Cursor rows=map.getDatabase(false).rawQuery(
                            "SELECT _geom FROM "+name+" ORDER BY _id DESC LIMIT 1",null)) {
                        assertTrue(rows.moveToFirst());
                        com.nextgis.maplib.datasource.GeoPoint actual=(com.nextgis.maplib.datasource.GeoPoint)
                                com.nextgis.maplib.datasource.GeoGeometryFactory.fromBlob(rows.getBlob(0));
                        actual.setCRS(3857); assertTrue(actual.project(4326));
                        assertEquals(inject?37.4:37.1,actual.getX(),0.00001);
                        assertEquals(inject?55.4:55.1,actual.getY(),0.00001);
                    }
                }
            }
            FieldRecorder.stop(FieldRecorder.current,"user");flush();
            JSONObject end=new JSONObject(FieldReport.read(dir,"end"));
            org.json.JSONArray points=end.getJSONObject("points").getJSONArray("items");
            assertEquals(3,points.length());
            assertFalse(points.getJSONObject(0).has("first_to"));
            JSONObject failing=points.getJSONObject(1);
            assertEquals("gps_change_flag_reset",failing.getString("branch"));
            assertEquals("form.to_database",failing.getString("first_to"));
            assertEquals(37.4,failing.getDouble("sqlite_lon"),.00001);
            assertEquals(0,failing.getDouble("saved_to_gps_m"),.01);
            assertTrue(failing.getDouble("saved_to_selection_m")>10000);
            assertFalse(points.getJSONObject(2).has("first_to"));
            assertTrue(points.getJSONObject(2).isNull("saved_to_gps_m"));
            File zip=FieldReport.archive(dir,"");
            try (ZipFile archive=new ZipFile(zip)) {
                String text=new String(com.nextgis.maplib.util.UnderlayFiles.readBounded(
                        archive.getInputStream(archive.getEntry("summary.txt")),256*1024),StandardCharsets.UTF_8);
                assertTrue(text.contains("form.incoming -> form.to_database"));
                assertTrue(text.contains("gps_change_flag_reset"));
            }
            if ("true".equals(InstrumentationRegistry.getArguments().getString("retainSyntheticPoint"))) {
                Files.copy(zip.toPath(),new File(app.getFilesDir(),"point-control-"+dir.getName()+".zip").toPath());
            }
        } finally {
            com.nextgis.maplibui.util.FeatureFormDraftStore.clear(app);
            assertTrue(layer.delete(false));map.save();
        }
    }

    @Test public void immutableArchiveThenEventRetry() throws Exception {
        assertTrue(FieldRecorder.start());
        dir=FieldRecorder.current.dir;
        FieldRecorder.stop(FieldRecorder.current,"user");
        flush();
        File zip=FieldReport.archive(dir,"");
        String hash=FieldDelivery.sha(zip);
        byte[] originalZip=Files.readAllBytes(zip.toPath());
        FieldReport.write(dir,"sealed",hash);
        assertTrue(new File(dir,"end").setLastModified(System.currentTimeMillis()-RecorderPolicy.RETAIN-5000));
        assertFalse(FieldReport.expired(dir));
        try(ServerSocket server=new ServerSocket(0,4,InetAddress.getByName("127.0.0.1"))) {
            server.setSoTimeout(15000);
            String base="http://127.0.0.1:"+server.getLocalPort();
            URL url=new URL(base+"/envelope");
            FutureTask<Void> receiver=new FutureTask<>(()->{
                byte[] originalEvent=null;
                for(int i=0;i<5;i++) try(Socket socket=server.accept()) {
                    DataInputStream in=new DataInputStream(socket.getInputStream());
                    String line=in.readLine();
                    assertTrue(line,line.startsWith(i<2?"PUT /api/"+dir.getName():"POST /envelope"));
                    int bytes=0;
                    while(!(line=in.readLine()).isEmpty()) {
                        if(line.toLowerCase(Locale.ROOT).startsWith("content-length:")) bytes=Integer.parseInt(line.split(":")[1].trim());
                    }
                    assertTrue(bytes>0);
                    byte[] body=new byte[bytes];in.readFully(body);
                    if(i<2)assertArrayEquals(originalZip,body);
                    else {
                        assertTrue(new String(body,StandardCharsets.UTF_8).contains(hash));
                        if (originalEvent==null) originalEvent=body; else assertArrayEquals(originalEvent,body);
                    }
                    String data=new JSONObject().put("event_id",i==3?"wrong-id":dir.getName())
                            .put("sha256",i==0?"wrong-hash":hash).toString();
                    socket.getOutputStream().write(("HTTP/1.1 "+(i==2?"503 Busy":"200 OK")+"\r\nContent-Length: "+
                            data.length()+"\r\nConnection: close\r\n\r\n"+data).getBytes(StandardCharsets.UTF_8));
                }
                return null;
            });
            new Thread(receiver).start();
            Files.write(zip.toPath(),Arrays.copyOf(originalZip,originalZip.length-1));
            assertFalse(FieldDelivery.deliver(dir,base,"fixture",url,Collections.emptyMap()));
            assertEquals("hash",FieldReport.read(dir,"error"));
            assertFalse(new File(dir,"uploaded").exists());
            Files.write(zip.toPath(),originalZip);
            assertFalse(FieldDelivery.deliver(dir,base,"fixture",url,Collections.emptyMap()));
            assertEquals("ack",FieldReport.read(dir,"error"));
            assertFalse(FieldReport.accepted(dir,"uploaded"));
            try {FieldDelivery.deliver(dir,base,"fixture",url,Collections.emptyMap());fail("503");}
            catch(IOException expected) {assertFalse(new File(dir,"sent").exists());}
            assertFalse(FieldReport.expired(dir));
            assertTrue(FieldReport.accepted(dir,"uploaded")); assertFalse(FieldReport.delivered(dir));
            // Reopen from durable artifacts only, with no recorder or cached event object.
            File reopened = new File(dir.getCanonicalPath());
            assertFalse(FieldDelivery.deliver(reopened,base,"fixture",url,Collections.emptyMap()));
            assertEquals("event_ack",FieldReport.read(reopened,"error"));
            assertFalse(FieldReport.delivered(reopened));
            assertTrue(FieldDelivery.deliver(reopened,base,"fixture",url,Collections.emptyMap()));
            receiver.get(15,TimeUnit.SECONDS);
            assertEquals(hash,FieldReport.read(dir,"sent"));
            assertTrue(FieldReport.delivered(dir));
            assertTrue(FieldDelivery.deliver(dir,base,"fixture",url,Collections.emptyMap()));
            assertTrue(FieldReport.expired(dir));
        }
    }
}
