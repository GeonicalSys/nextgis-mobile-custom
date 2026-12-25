package com.nextgis.mobile.reliability;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.nextgis.maplib.map.*;
import com.nextgis.maplib.util.*;
import com.nextgis.maplibui.GISApplication;
import com.nextgis.maplibui.util.*;
import com.nextgis.mobile.R;
import com.nextgis.mobile.activity.ChangesCentreActivity;
import java.io.*;
import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Real screen, SQLite queue and loopback acknowledgements; no production account or phone. */
@RunWith(AndroidJUnit4.class)
public class ChangesCentreNativeTest {
    private GISApplication app;
    private EmulatorNetworkFixture network;
    @Before public void isolatedEmulator() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        com.nextgis.mobile.util.VerificationEnvironment.requireIsolated(context);
        assertTrue("Emulator only","ranchu".equals(android.os.Build.HARDWARE)||"goldfish".equals(android.os.Build.HARDWARE));
        app=(GISApplication)context.getApplicationContext();network=new EmulatorNetworkFixture(app);network.connected(true);
    }
    @After public void restoreNetwork() throws Exception {if(network!=null)network.close();}
    private interface Condition {boolean ready() throws Exception;}
    private static void await(Condition condition) throws Exception {
        long until=SystemClock.elapsedRealtime()+30000;
        do {if(condition.ready())return;Thread.sleep(100);}while(SystemClock.elapsedRealtime()<until);
        fail("Expected changes state did not appear");
    }
    private static Button button(View root,String text) {
        if(root instanceof Button&&text.contentEquals(((Button)root).getText()))return (Button)root;
        if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++) {
            Button found=button(((ViewGroup)root).getChildAt(i),text);if(found!=null)return found;
        }
        return null;
    }
    private static boolean hasText(View root,String text) {
        if(root instanceof TextView&&((TextView)root).getText().toString().contains(text))return true;
        if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++)
            if(hasText(((ViewGroup)root).getChildAt(i),text))return true;
        return false;
    }
    private static EditText input(View root) {
        if(root instanceof EditText)return (EditText)root;
        if(root instanceof ViewGroup)for(int i=0;i<((ViewGroup)root).getChildCount();i++) {
            EditText found=input(((ViewGroup)root).getChildAt(i));if(found!=null)return found;
        }
        return null;
    }
    private void ready(ActivityScenario<ChangesCentreActivity> scenario) throws Exception {
        await(()->{AtomicBoolean ready=new AtomicBoolean();scenario.onActivity(activity->ready.set(
                activity.findViewById(R.id.changes_progress).getVisibility()!=View.VISIBLE
                        &&activity.findViewById(R.id.changes_send).isEnabled()));return ready.get();});
    }
    private boolean clickDialog(String text) {
        AtomicBoolean clicked = new AtomicBoolean();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            for (View root : android.view.inspector.WindowInspector.getGlobalWindowViews()) {
                Button action = button(root, text);
                if (action != null && action.isShown() && root.hasWindowFocus()) {
                    assertTrue(action.performClick()); clicked.set(true); break;
                }
            }
        });
        return clicked.get();
    }

    @Test public void real226QueueIsReadOnlyOnOpenAndSendsWithoutAnOperatorDecision() throws Exception {
        try (LocalChangesUploadTest.Endpoint endpoint = new LocalChangesUploadTest.Endpoint();
             LocalChangesUploadTest.Fixture f = new LocalChangesUploadTest.Fixture(endpoint, true, true)) {
            endpoint.resourceMetadata = LocalChangesUploadTest.lisaResourceMetadata(false).toString();
            endpoint.serveFeatures = true;
            long local = f.raw226Line("saved in version 226"); f.reopenLayerFromSaved226Config();
            SQLiteDatabase db = DatabaseContext.getDatabaseForLayer(f.layer, false);
            assertFalse(FeatureChanges.hasOperationIdentity(db, f.layer.getChangeTableName()));
            byte[] before;
            try (Cursor row = db.query(f.layer.getPath().getName(), new String[]{Constants.FIELD_GEOM},
                    Constants.FIELD_ID + "=?", new String[]{Long.toString(local)}, null, null, null)) {
                assertTrue(row.moveToFirst()); before = row.getBlob(0);
            }
            String uid = CollectorProjectRegistry.getActiveProject(app).getProjectUid();
            try (ActivityScenario<ChangesCentreActivity> scenario = ActivityScenario.launch(new Intent(app, ChangesCentreActivity.class)
                    .putExtra(ChangesCentreActivity.EXTRA_PROJECT_UID, uid))) {
                ready(scenario);
                assertTrue("Viewing an old queue must not send or migrate it", endpoint.mutations.isEmpty());
                assertFalse(FeatureChanges.hasOperationIdentity(db, f.layer.getChangeTableName()));
                scenario.onActivity(activity -> {
                    assertTrue(hasText(activity.findViewById(R.id.changes_rows), activity.getString(R.string.changes_reason_legacy)));
                    assertNull(input(activity.findViewById(R.id.changes_rows)));
                });
                assertTrue(endpoint.mutations.isEmpty());
                try (Cursor retained = db.rawQuery("SELECT " + Constants.FIELD_GEOM + " FROM "
                        + f.layer.getPath().getName() + " WHERE " + Constants.FIELD_ID + "=?",
                        new String[]{Long.toString(local)})) {
                    assertTrue("The original saved point must still exist", retained.moveToFirst());
                    assertArrayEquals(before, retained.getBlob(0));
                }
                boolean delivered = f.send();
                assertTrue("226 delivery failed. Mutations " + endpoint.mutations.size() + ", pending "
                        + f.pending(f.layer) + ", receipts " + UploadOperationJournal.entries(db,
                        f.layer.getPath().getName()).stream().map(e -> e.reason).collect(java.util.stream.Collectors.toList()),
                        delivered);
                await(() -> f.pending(f.layer) == 0);
            }
            assertEquals(1, endpoint.mutations.size());
            try (Cursor row = db.query(f.layer.getPath().getName(), null, Constants.FIELD_ID + "=42", null, null, null, null)) {
                assertTrue(row.moveToFirst()); assertEquals("saved in version 226", row.getString(row.getColumnIndexOrThrow("name")));
                assertArrayEquals(before, row.getBlob(row.getColumnIndexOrThrow(Constants.FIELD_GEOM)));
                assertEquals(-1, row.getColumnIndex("deletion_operation_id"));
            }
        }
    }
    @Test public void readOnlyPagesThenActualSendShowServerAcknowledgementWithoutFullSyncTimeOrMapSwitch() throws Exception {
        try(LocalChangesUploadTest.Endpoint endpoint=new LocalChangesUploadTest.Endpoint();
            LocalChangesUploadTest.Fixture f=new LocalChangesUploadTest.Fixture(endpoint)) {
            long id=f.savedLine(f.layer,false);String uid=CollectorProjectRegistry.getActiveProject(app).getProjectUid();
            long fullBefore=ProjectSyncState.lastComplete(app,f.path);
            LocalChangesRepository.Page before=LocalChangesRepository.load(app,uid,50,0);
            assertEquals(1,before.queueCount);assertTrue(endpoint.mutations.isEmpty());assertSame(f.map,MapBase.getActiveInstance());
            assertTrue(UploadOperationJournal.entries(f.map.getDatabase(false),f.layer.getPath().getName()).isEmpty());
            assertEquals(LocalChangesRepository.State.QUEUED,before.rows.stream().filter(row->row.featureId==id).findFirst().get().state);
            try(ActivityScenario<ChangesCentreActivity> scenario=ActivityScenario.launch(new Intent(app,ChangesCentreActivity.class)
                    .putExtra(ChangesCentreActivity.EXTRA_PROJECT_UID,uid))) {
                ready(scenario);scenario.onActivity(activity->{
                    assertTrue(hasText(activity.findViewById(R.id.changes_rows),"field-line"));
                    assertNotNull(button(activity.findViewById(R.id.changes_rows),activity.getString(R.string.changes_show_map)));
                    Button report = button(activity.findViewById(R.id.changes_rows),activity.getString(R.string.changes_operation_report));
                    assertNotNull(report);
                    assertTrue(report.performClick());
                });
                await(()->clickDialog(app.getString(android.R.string.ok)));
                assertTrue(endpoint.mutations.isEmpty());
                scenario.onActivity(activity->{
                    assertTrue(activity.findViewById(R.id.changes_send).performClick());
                });
                f.awaitSent(f.layer);await(()->LocalChangesRepository.load(app,uid,50,0).confirmedCount>before.confirmedCount);
                scenario.onActivity(activity->activity.findViewById(R.id.changes_refresh).performClick());ready(scenario);
                scenario.onActivity(activity->assertTrue(hasText(activity.findViewById(R.id.changes_rows),activity.getString(R.string.changes_confirmed))));
            }
            assertNotNull(f.layer.getFeature(42));assertEquals(fullBefore,ProjectSyncState.lastComplete(app,f.path));assertSame(f.map,MapBase.getActiveInstance());
        }
    }
    @Test public void officeEditIsKeptAndTheFieldCopyAppearsWithoutIdEntry() throws Exception {
        checkAutomaticPoint(true);
    }

    @Test public void lostResponseIsVisibleAndServerReadFinishesWithoutASecondCreation() throws Exception {
        checkAutomaticPoint(false);
    }

    private void checkAutomaticPoint(boolean conflict) throws Exception {
        try (LocalChangesUploadTest.Endpoint endpoint = new LocalChangesUploadTest.Endpoint()) {
            endpoint.pointServer();
            try (LocalChangesUploadTest.Fixture f = new LocalChangesUploadTest.Fixture(endpoint,true,false)) {
                LocalChangesUploadTest.seedPoints(f,1,false);
                endpoint.dropCreationResponse = true;
                assertFalse(f.send());
                endpoint.dropCreationResponse = false;
                if (conflict) {
                    org.json.JSONObject row = new org.json.JSONObject(endpoint.remoteFeatures.get(42));
                    row.getJSONObject("fields").put("name","office");
                    endpoint.remoteFeatures.put(42,row.toString());
                }
                String saved = endpoint.remoteFeatures.get(42);
                String uid = CollectorProjectRegistry.getActiveProject(app).getProjectUid();
                long full = ProjectSyncState.lastComplete(app,f.path);
                assertEquals(2,LocalChangesRepository.load(app,uid,50,0).queueCount);
                try (ActivityScenario<ChangesCentreActivity> screen = ActivityScenario.launch(
                        new Intent(app,ChangesCentreActivity.class).putExtra(ChangesCentreActivity.EXTRA_PROJECT_UID,uid))) {
                    ready(screen);
                    screen.onActivity(activity -> assertNull(input(activity.findViewById(R.id.changes_rows))));
                    assertEquals(1,endpoint.featureWrites.get());
                    assertTrue(f.send());
                    assertTrue(f.send());
                    screen.onActivity(activity -> activity.findViewById(R.id.changes_refresh).performClick());
                    ready(screen);
                    screen.onActivity(activity -> assertTrue(hasText(activity.findViewById(R.id.changes_rows),
                            activity.getString(R.string.changes_confirmed))));
                }
                assertEquals(0,LocalChangesRepository.load(app,uid,50,0).queueCount);
                assertEquals(conflict ? 2 : 1,endpoint.featureWrites.get());
                assertEquals(saved,endpoint.remoteFeatures.get(42));
                assertEquals(1,endpoint.associations);
                assertEquals(full,ProjectSyncState.lastComplete(app,f.path));
                assertSame(f.map,MapBase.getActiveInstance());
            }
        }
    }
    @Test public void recoveredCopyWaitsForOriginalAndConsumesItsVerifiedReceipt() throws Exception {
        try(LocalChangesUploadTest.Endpoint endpoint=new LocalChangesUploadTest.Endpoint();
            LocalChangesUploadTest.Fixture f=new LocalChangesUploadTest.Fixture(endpoint)) {
            long originalId=f.savedLine(f.layer,false);CollectorProjectRegistry.ProjectInfo original=CollectorProjectRegistry.getActiveProject(app);
            File archive=null;CollectorProjectRegistry.ProjectInfo copy=null;
            try {
                archive=ProjectArchiveManager.create(app,f.map,original);
                copy=ProjectArchiveManager.restore(app,archive,original,"Reviewed copy fixture",MapContentProviderHelper.getCurrentDatabaseVersion());
                String uid=copy.getProjectUid();endpoint.serveFeatures=true;
                LocalChangesRepository.Page page=LocalChangesRepository.load(app,uid,50,0);assertTrue(page.recoveryHeld);
                LocalChangesRepository.Row row=page.rows.stream().filter(item->item.featureId==originalId&&item.queued).findFirst().get();
                assertFalse(upload(copy.getMapPath()));assertTrue(endpoint.mutations.isEmpty());
                assertNotNull(row.identity);
                assertFalse(ProjectRecoveryGuard.isDeliveryBlocked(f.map.getPath()));
                assertTrue(f.send());
                assertEquals(0,f.pending(f.layer));
                assertNotNull(f.layer.getFeature(42));
                assertTrue(upload(copy.getMapPath()));assertEquals(1,endpoint.mutations.size());
                assertFalse(ProjectRecoveryGuard.isHeld(new File(copy.getMapPath())));
                assertTrue(ProjectRecoveryGuard.isRecoveryCopy(new File(copy.getMapPath())));
                assertSame(f.map,MapBase.getActiveInstance());
                long lastSync=ProjectSyncState.lastComplete(app,f.path);
                assertTrue(f.send());assertTrue(upload(copy.getMapPath()));
                assertEquals(1,endpoint.mutations.size());
                assertEquals(lastSync,ProjectSyncState.lastComplete(app,f.path));
                assertFalse(LocalChangesRepository.load(app,original.getProjectUid(),50,0).deliveryBlocked);
                try(SQLiteDatabase db=SQLiteDatabase.openDatabase(new File(copy.getMapPath(),"layers.db").getPath(),null,SQLiteDatabase.OPEN_READONLY);
                    Cursor c=db.rawQuery("SELECT name FROM \""+f.layer.getPath().getName()+"\" WHERE _id=42",null)) {assertTrue(c.moveToFirst());assertEquals("field-line",c.getString(0));}
            }finally {
                if(copy!=null)UnderlayFiles.deleteChildTree(new File(copy.getMapPath()).getParentFile(),new File(copy.getMapPath()));
                if(archive!=null)assertTrue(archive.delete());
                if(f.registryBefore!=null)Files.write(f.registry.toPath(),f.registryBefore);else if(f.registry.exists())assertTrue(f.registry.delete());
            }
        }
    }
    @Test public void aNewSourceAcknowledgementBlocksStaleCopyRetryUntilReadOnlyServerReconciliation() throws Exception {
        try(LocalChangesUploadTest.Endpoint endpoint=new LocalChangesUploadTest.Endpoint();
            LocalChangesUploadTest.Fixture f=new LocalChangesUploadTest.Fixture(endpoint)) {
            endpoint.serveFeatures=true;
            long id=f.savedLine(f.layer,false);CollectorProjectRegistry.ProjectInfo original=CollectorProjectRegistry.getActiveProject(app);
            File archive=null;CollectorProjectRegistry.ProjectInfo copy=null;
            try {
                archive=ProjectArchiveManager.create(app,f.map,original);
                copy=ProjectArchiveManager.restore(app,archive,original,"Acknowledged source fixture",MapContentProviderHelper.getCurrentDatabaseVersion());
                String uid=copy.getProjectUid();LocalChangesRepository.Row row=LocalChangesRepository.load(app,uid,50,0).rows.stream()
                        .filter(item->item.featureId==id&&item.queued).findFirst().get();
                assertNotNull(row.identity);
                assertTrue(f.send());assertEquals(1,endpoint.mutations.size());assertEquals(0,f.pending(f.layer));
                endpoint.serveFeatures=false;
                assertFalse(upload(copy.getMapPath()));
                assertEquals(1,endpoint.mutations.size());
                assertTrue(ProjectRecoveryGuard.isHeld(new File(copy.getMapPath())));
                assertFalse(ProjectRecoveryGuard.isDeliveryBlocked(f.map.getPath()));
                endpoint.serveFeatures=true;
                assertTrue(upload(copy.getMapPath()));
                assertFalse(ProjectRecoveryGuard.isHeld(new File(copy.getMapPath())));
                assertEquals("Recovery must only read",1,endpoint.mutations.size());
                assertTrue(f.send());assertEquals(1,endpoint.mutations.size());assertNotNull(f.layer.getFeature(42));
            }finally {
                if(copy!=null)UnderlayFiles.deleteChildTree(new File(copy.getMapPath()).getParentFile(),new File(copy.getMapPath()));
                if(archive!=null)assertTrue(archive.delete());
                if(f.registryBefore!=null)Files.write(f.registry.toPath(),f.registryBefore);else if(f.registry.exists())assertTrue(f.registry.delete());
            }
        }
    }
    private boolean upload(String path) {return com.nextgis.maplibui.mapui.LocalChangesWorker.uploadProject(app,path);}
}
