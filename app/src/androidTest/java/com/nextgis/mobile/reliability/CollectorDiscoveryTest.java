package com.nextgis.mobile.reliability;

import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckedTextView;
import android.widget.ListView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.nextgis.maplib.datasource.ngw.Connection;
import com.nextgis.maplib.map.CollectorProjectMetadata;
import com.nextgis.maplib.util.LisaCatalog;
import com.nextgis.maplib.util.LisaCatalogLookup;
import com.nextgis.maplibui.activity.NGActivity;
import com.nextgis.maplibui.util.CollectorProjectRegistry;
import com.nextgis.maplibui.util.LoadLisaCollectorProject;
import com.nextgis.maplibui.util.SettingsConstantsUI;
import com.nextgis.mobile.activity.MainActivity;
import com.nextgis.mobile.util.AppSettingsConstants;
import com.nextgis.mobile.util.VerificationEnvironment;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Real HTTP discovery and project chooser, synthetic permissions, isolated emulator only. */
@RunWith(AndroidJUnit4.class)
public class CollectorDiscoveryTest {
    private static JSONObject page(int n) throws Exception {
        int id=711+n, parent=31+n;
        JSONObject project=new JSONObject().put("id",id).put("display_name","Делянки")
                .put("cls","collector_project").put("parent",new JSONObject().put("id",parent));
        JSONArray path=new JSONArray().put(new JSONObject().put("id",0).put("display_name","Root"))
                .put(new JSONObject().put("id",parent).put("display_name",n==0?"А":"Б")).put(project);
        return new JSONObject().put("items",new JSONArray().put(new JSONObject().put("resource",project)))
                .put("total_count",2).put("limit",1).put("offset",n)
                .put("breadcrumb",new JSONObject().put(String.valueOf(id),path));
    }

    private static ListView list(View v) {
        if (v instanceof ListView) return (ListView)v;
        if (v instanceof ViewGroup group) for (int i=0;i<group.getChildCount();i++) {
            ListView child=list(group.getChildAt(i));
            if (child!=null) return child;
        }
        return null;
    }

    private static void choose(ActivityScenario<MainActivity> screen, Connection connection,
                               List<LisaCatalog.Ref> projects, boolean cancel, List<String> requests) throws Exception {
        var show=LoadLisaCollectorProject.class.getDeclaredMethod("showProjectList",
                NGActivity.class, Connection.class, List.class);
        show.setAccessible(true);
        screen.onActivity(activity->{
            try { show.invoke(null,activity,connection,projects); }
            catch(ReflectiveOperationException error) { throw new AssertionError(error); }
        });
        var inst=InstrumentationRegistry.getInstrumentation();
        inst.waitForIdleSync();
        AtomicReference<View> ready=new AtomicReference<>();
        long until=android.os.SystemClock.elapsedRealtime()+10000;
        do {
            inst.runOnMainSync(()->{
                for (View root:android.view.inspector.WindowInspector.getGlobalWindowViews()) {
                    ListView view=list(root);
                    if (view!=null && view.getChildCount()>=2 && root.findViewById(android.R.id.button1)!=null
                            && view.getItemAtPosition(0) instanceof LisaCatalog.Ref) ready.set(root);
                }
            });
            if(ready.get()==null)Thread.sleep(60);
        } while(ready.get()==null && android.os.SystemClock.elapsedRealtime()<until);
        assertNotNull(ready.get());
        inst.runOnMainSync(()->{
            View root=ready.get();
            ListView list=list(root);
            Button load=root.findViewById(android.R.id.button1);
            assertFalse(load.isEnabled());
            assertTrue(((CheckedTextView)list.getChildAt(0)).getText().toString().contains("/А"));
            assertTrue(((CheckedTextView)list.getChildAt(1)).getText().toString().contains("/Б"));
            int index=cancel?0:1;
            assertTrue(list.performItemClick(list.getChildAt(index),index,list.getItemIdAtPosition(index)));
            assertTrue(load.isEnabled());assertEquals(2,requests.size());
            View button=cancel?root.findViewById(android.R.id.button2):load;
            assertTrue(button.performClick());
        });
        inst.waitForIdleSync();
    }

    @Test public void pagesKeepSelectedIdentityWhileFolderMoveReusesTheSameWorkspace() throws Exception {
        var context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        VerificationEnvironment.requireIsolated(context);
        assertTrue(VerificationEnvironment.isEmulator());
        String account="catalog-"+UUID.randomUUID();
        var prefs=android.preference.PreferenceManager.getDefaultSharedPreferences(context);
        var before=prefs.getAll();
        String intro=AppSettingsConstants.KEY_PREF_INTRO, geo=SettingsConstantsUI.KEY_PREF_SHOW_GEO_DIALOG;
        assertTrue(prefs.edit().putBoolean(intro,true).putBoolean(geo,false).commit());
        List<String> requests=new CopyOnWriteArrayList<>();
        try(ServerSocket server=new ServerSocket(0,5,InetAddress.getByName("127.0.0.1"))) {
            server.setSoTimeout(30000);
            var receiver=new FutureTask<Void>(()->{
                for (int n=0;n<3;n++) try (Socket socket=server.accept()) {
                    socket.setSoTimeout(10000);
                    BufferedReader in=new BufferedReader(new InputStreamReader(socket.getInputStream(),StandardCharsets.US_ASCII));
                    String first=in.readLine();
                    assertNotNull(first);assertTrue(first.startsWith("GET "));
                    String url=first.split(" ")[1]; requests.add(url);
                    for(String line;(line=in.readLine())!=null&&!line.isEmpty();) { }
                    if(n<2) {
                        assertTrue(url.startsWith("/api/resource/search/?cls=collector_project"));
                        assertTrue(url.contains("offset="+n));
                    } else assertEquals("/api/resource/712",url);
                    byte[] bytes=(n<2?page(n).toString():"{}").getBytes(StandardCharsets.UTF_8);
                    socket.getOutputStream().write(("HTTP/1.1 "+(n<2?"200 OK":"403 Denied")
                            +"\r\nContent-Type: application/json\r\nContent-Length: "+bytes.length
                            +"\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                    socket.getOutputStream().write(bytes);
                }
                return null;
            });
            new Thread(receiver,"catalog-fixture").start();
            Connection connection=new Connection(account,"synthetic","test-only","http://127.0.0.1:"+server.getLocalPort());
            List<LisaCatalog.Ref> projects=LisaCatalogLookup.listAccessibleProjects(connection);
            assertNotNull(projects);assertEquals(2,projects.size());
            assertEquals(711L,projects.get(0).remoteId);assertEquals(712L,projects.get(1).remoteId);
            try(var screen=ActivityScenario.launch(MainActivity.class)) {
                choose(screen,connection,projects,true,requests);
                assertEquals(2,requests.size());
                choose(screen,connection,projects,false,requests);
                receiver.get(12,TimeUnit.SECONDS);
                InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            }
            // The selected resource became unreadable. No import can have been created.
            String uid=CollectorProjectMetadata.buildProjectUid(account,712);
            assertFalse(CollectorProjectRegistry.listProjects(context).stream().anyMatch(p->uid.equals(p.getProjectUid())));
            // An independent successful registry admission uses the same account + ID on both visits.
            var first=CollectorProjectRegistry.ensureProject(context,account,712,"Делянки",null);
            var moved=CollectorProjectRegistry.ensureProject(context,account,712,"Делянки после переноса",null);
            var second=CollectorProjectRegistry.ensureProject(context,account+"-2",712,"Делянки",null);
            assertNotNull(first);assertNotNull(moved);assertNotNull(second);
            assertEquals(first.getMapPath(),moved.getMapPath());
            assertEquals(uid,moved.getProjectUid());assertNotEquals(uid,second.getProjectUid());
            assertNotEquals(first.getMapPath(),second.getMapPath());
            assertEquals(1,CollectorProjectRegistry.listProjects(context).stream().filter(p->uid.equals(p.getProjectUid())).count());
        } finally {
            var edit=prefs.edit();
            for(String key:new String[]{intro,geo}) {
                if(before.containsKey(key))edit.putBoolean(key,(Boolean)before.get(key));
                else edit.remove(key);
            }
            assertTrue(edit.commit());
        }
    }
}
