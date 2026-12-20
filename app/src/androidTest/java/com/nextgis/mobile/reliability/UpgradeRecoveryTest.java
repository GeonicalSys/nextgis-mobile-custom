package com.nextgis.mobile.reliability;

import android.accounts.Account;
import android.accounts.AccountManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Bitmap;
import android.os.Bundle;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.nextgis.maplib.datasource.Field;
import com.nextgis.maplib.datasource.GeoPoint;
import com.nextgis.maplib.datasource.ngw.Connection;
import com.nextgis.maplib.map.MapBase;
import com.nextgis.maplib.map.MapDrawable;
import com.nextgis.maplib.util.*;
import com.nextgis.maplibui.GISApplication;
import com.nextgis.maplibui.mapui.LocalChangesWorker;
import com.nextgis.maplibui.mapui.NGWVectorLayerUI;
import com.nextgis.maplibui.util.CollectorProjectRegistry;
import com.nextgis.maplibui.util.LocalChangesRepository;
import com.nextgis.maplibui.util.ProjectOperationCoordinator;
import com.nextgis.mobile.reliability.LocalChangesUploadTest.Endpoint;
import com.nextgis.mobile.util.VerificationEnvironment;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

/** The legacy fixture is built in a new, inactive project. Its DB is CLOSED before
 * the app opens it through the real worker. No Wi-Fi, display, or active-map changes. */
@RunWith(AndroidJUnit4.class)
public class UpgradeRecoveryTest {
    private static final String LAYER = "legacy_field_points";
    private static final String QUEUE = LAYER + "_changes";
    private static final long START = 10000001L, PHOTO = 10000091L;
    private static EmulatorNetworkFixture network;

    @org.junit.BeforeClass public static void prepareIsolatedConnectivity() throws Exception {
        var context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        VerificationEnvironment.requireIsolated(context);
        if (VerificationEnvironment.isEmulator()) {
            network=new EmulatorNetworkFixture(context);
            network.connected(true);
        }
    }

    @org.junit.AfterClass public static void restoreEmulatorRadios() throws Exception {
        if (network!=null) network.close();
        network=null;
    }

    @org.junit.Before public void waitForThePreviousOwner() throws Exception {
        var context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        long until=android.os.SystemClock.elapsedRealtime()+15_000;
        while ((ProjectOperationCoordinator.isBusy() || !new NetworkUtil(context).isNetworkAvailable())
                && android.os.SystemClock.elapsedRealtime()<until) Thread.sleep(50);
        assertFalse("The previous project still owns its operation",ProjectOperationCoordinator.isBusy());
        assertTrue("Network admission must be open before the loopback scenario",
                new NetworkUtil(context).isNetworkAvailable());
    }

    static class Project implements AutoCloseable {
        final GISApplication app = (GISApplication)InstrumentationRegistry.getInstrumentation()
                .getTargetContext().getApplicationContext();
        final File registry = new File(app.getExternalFilesDir(SettingsConstants.KEY_PREF_MAP),
                "collector_projects/collector_projects_registry.json");
        final byte[] before;
        final CollectorProjectRegistry.ProjectInfo info;
        final File directory, layer;
        final Account account;
        final Endpoint server;
        final MapBase active;
        final String stamp = "upgrade-" + UUID.randomUUID();
        final Map<Integer,byte[]> originals = new HashMap<>();
        final JSONObject metadata;
        Project(Endpoint server) throws Exception {
            assertEquals("com.nextgis.mobile.verification.debug",app.getPackageName());
            this.server = server;
            server.pointServer();
            metadata = new JSONObject()
                    .put("resource",new JSONObject().put("id",1329).put("cls","vector_layer"))
                    .put("vector_layer",new JSONObject().put("geometry_type","POINT").put("srs",new JSONObject().put("id",3857)))
                    .put("feature_layer",new JSONObject().put("fields",new JSONArray()
                            .put(new JSONObject().put("keyname","name").put("datatype","STRING"))
                            .put(new JSONObject().put("keyname","code").put("datatype","STRING"))));
            server.resourceMetadata=metadata.toString();
            active = app.getMap();
            before = registry.isFile() ? Files.readAllBytes(registry.toPath()) : null;
            info = CollectorProjectRegistry.createLocalProject(app,stamp);
            assertNotNull(info);
            directory = new File(info.getMapPath()).getCanonicalFile();
            assertTrue(directory.getName().startsWith("local_"));
            assertNotEquals(active.getPath().getCanonicalFile(),directory);
            layer = new File(directory,LAYER);
            account = new Account(stamp,app.getAccountsType());
            Bundle data = new Bundle();
            data.putString("url",server.url()); data.putString("login","synthetic");
            assertTrue(AccountManager.get(app).addAccountExplicitly(account,"",data));
            ContentResolver.setIsSyncable(account,app.getAuthority(),0);
            ContentResolver.setSyncAutomatically(account,app.getAuthority(),false);
        }

        void seed(int count, boolean photos, boolean preUuid) throws Exception {
            seed(count, photos, preUuid, GeoConstants.GTPoint, null);
        }
        void seed(int count, boolean photos, boolean preUuid, int type, String shape) throws Exception {
            if (shape != null) {
                metadata.getJSONObject("vector_layer").put("geometry_type",shape.substring(0,shape.indexOf(' ')));
                server.resourceMetadata = metadata.toString();
            }
            MapDrawable map = new MapDrawable(Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888),app,
                    new File(directory,info.getMapName()+Constants.MAP_EXT),app.getLayerFactory(),false);
            try (SyncWorkspaceSession session = new SyncWorkspaceSession(map); SyncWorkspaceSession.Scope scope = session.enter()) {
                map.setName(stamp);
                NGWVectorLayerUI vector = new NGWVectorLayerUI(app,layer);
                map.addLayer(vector);
                vector.setName("Old points");
                vector.beginBulkImport();
                vector.create(type,Arrays.asList(new Field(GeoConstants.FTString,"name","Name"),
                        new Field(GeoConstants.FTString,"code","Code")));
                vector.endBulkImport();
                vector.setAccountName(account.name);
                vector.setRemoteId(1329);
                vector.fromJSON(vector.toJSON().put("ngw_layer_type",Connection.NGWResourceTypeVectorLayer)
                        .put("ngw_version_major",4));
                vector.setSyncType(Constants.SYNC_ALL);
                vector.setSyncDirection(3);
                assertTrue(vector.save()); assertTrue(map.save());
                SQLiteDatabase db=DatabaseContext.getDatabaseForLayer(vector,false);
                assertEquals(directory,new File(db.getPath()).getParentFile().getCanonicalFile());
                // Recreate the PRE-upgrade schema in this disposable, empty workspace only.
                assertEquals(0,android.database.DatabaseUtils.queryNumEntries(db,"ngm_upload_upgrade_230"));
                db.execSQL("ALTER TABLE ngm_upload_upgrade_230 RENAME TO fixture_empty_cutover");
                if (preUuid) {
                    db.execSQL("ALTER TABLE "+QUEUE+" RENAME TO fixture_empty_modern_queue");
                    db.execSQL("CREATE TABLE "+QUEUE+"(_id INTEGER PRIMARY KEY AUTOINCREMENT,feature_id INTEGER,"
                            + "operation INTEGER,attach_id INTEGER,attach_operation INTEGER)");
                }
                for (int i=0;i<count;i++) {
                    long fid=START+i, aid=PHOTO+i;
                    ContentValues row = new ContentValues();
                    row.put("_id",fid);row.put("name","legacy-"+i);row.put("code",i==0?"":("00"+i));
                    row.put(Constants.FIELD_GEOM,shape == null ? new GeoPoint(11+i,21+i).toBlob()
                            : com.nextgis.maplib.datasource.GeoGeometryFactory.fromWKT(shape,
                            GeoConstants.CRS_WEB_MERCATOR).toBlob());
                    db.insertOrThrow(LAYER,null,row);
                    change(db,fid,Constants.CHANGE_OPERATION_NEW,-1,0,preUuid);
                    if (!photos) continue;
                    byte[] jpeg=LocalChangesUploadTest.testJpeg(i);
                    originals.put(i,jpeg);
                    File folder=new File(layer,Long.toString(fid));
                    assertTrue(folder.mkdir());
                    Files.write(new File(folder,Long.toString(aid)).toPath(),jpeg);
                    AttachItem item = new AttachItem(Long.toString(aid),"photo.jpg","image/jpeg","description-"+i,jpeg.length);
                    Files.write(new File(folder,"meta.json").toPath(),
                            new JSONArray().put(item.toJSON()).toString().getBytes(StandardCharsets.UTF_8));
                    change(db,fid,Constants.CHANGE_OPERATION_ATTACH,aid,Constants.CHANGE_OPERATION_NEW,preUuid);
                }
                assertEquals(count*(photos?2:1),FeatureChanges.getChangeCount(db,QUEUE));
                assertEquals(!preUuid,FeatureChanges.hasOperationIdentity(db,QUEUE));
            } finally { map.closeSyncWorkspace(); }
        }
        void change(SQLiteDatabase db,long fid,int flags,long aid,int operation,boolean preUuid) {
            ContentValues row=new ContentValues();
            row.put("feature_id",fid);row.put("operation",flags);row.put("attach_id",aid);row.put("attach_operation",operation);
            if (!preUuid) row.put(FeatureChanges.OPERATION_UUID,UUID.randomUUID().toString());
            db.insertOrThrow(QUEUE,null,row);
        }
        SQLiteDatabase open() {
            return SQLiteDatabase.openDatabase(new File(directory,"layers.db").getPath(),null,SQLiteDatabase.OPEN_READWRITE);
        }
        boolean send() {
            boolean done=LocalChangesWorker.uploadProject(app,directory.getPath());
            assertSame(active,app.getMap());assertSame(active,MapBase.getActiveInstance());
            assertEquals(0,ProjectSyncState.lastComplete(app,directory.getPath()));
            return done;
        }
        /** Simulate a review with independent knowledge of our synthetic server's IDs.
         * The app itself cannot infer ownership from the submitted values. */
        void reviewCreates(int count, boolean recorded) throws Exception {
            java.util.List<UploadOperationJournal.Entry> entries;
            try (SQLiteDatabase db=open()) {
                entries = new java.util.ArrayList<>(UploadOperationJournal.entries(db,LAYER));
            }
            int checked = 0;
            for (UploadOperationJournal.Entry entry : entries) {
                if (!"create".equals(entry.operation) || !entry.needsReconciliation()) continue;
                int fid = Math.toIntExact(42 + entry.featureId - START);
                assertEquals(recorded, server.remoteFeatures.containsKey(fid));
                boolean done = LocalChangesRepository.withLayer(app,info.getProjectUid(),LAYER,vector ->
                        recorded ? vector.reconcileCreatedFeature(entry.id,fid)
                                : vector.authorizeCreationRetry(entry.id));
                assertTrue(done);
                checked++;
            }
            assertEquals(count, checked);
        }
        void pull() throws Exception {
            MapDrawable map = new MapDrawable(Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888),app,
                    new File(directory,info.getMapName()+Constants.MAP_EXT),app.getLayerFactory(),false);
            try (SyncWorkspaceSession session=new SyncWorkspaceSession(map);
                 SyncWorkspaceSession.Scope ignored=session.enter()) {
                assertTrue(map.load());
                var vector=(NGWVectorLayerUI)map.getLayerByPathName(LAYER);
                assertNotNull(vector);
                android.content.SyncResult result=new android.content.SyncResult();
                assertTrue(vector.getChangesFromServer(app.getAuthority(),result));
                assertFalse(result.toString(),result.hasError());
            } finally { map.closeSyncWorkspace(); }
        }
        void checkNine() throws Exception {
            assertEquals(9,server.remoteFeatures.size());assertEquals(9,server.photos.size());
            assertEquals(9,server.associations);
            Set<Integer> seen=new HashSet<>();
            for (Map.Entry<Integer,String> row:server.remoteFeatures.entrySet()) {
                JSONObject body=new JSONObject(row.getValue()), fields=body.getJSONObject("fields");
                int i=Integer.parseInt(fields.getString("name").substring(7));
                assertTrue(i>=0 && i<9 && seen.add(i));
                assertEquals(i==0?"":("00"+i),fields.getString("code"));
                assertEquals("POINT ("+(11+i)+".0 "+(21+i)+".0)",body.getString("geom"));
                int fid=row.getKey();
                assertEquals("description-"+i,server.photoInfo.get(fid).getString("description"));
                assertArrayEquals(originals.get(i),server.photos.get(fid));
                assertArrayEquals(originals.get(i),Files.readAllBytes(new File(layer,fid+"/"+(fid+100)).toPath()));
            }
            try (SQLiteDatabase db=open()) {
                assertEquals(0,FeatureChanges.getChangeCount(db,QUEUE));
                assertEquals(18,UploadOperationJournal.count(db,LAYER,UploadOperationJournal.CONFIRMED));
            }
            assertTrue(send()); assertEquals(9,server.featureWrites.get());assertEquals(9,server.associations);
        }
        @Override public void close() throws Exception {
            assertTrue(AccountManager.get(app).removeAccountExplicitly(account));
            assertEquals(info.getName(),stamp);
            assertEquals(directory,new File(info.getMapPath()).getCanonicalFile());
            assertNotEquals(app.getMap().getPath().getCanonicalFile(),directory);
            UnderlayFiles.deleteChildTree(directory.getParentFile(),directory);
            if (before!=null) Files.write(registry.toPath(),before);
            else Files.deleteIfExists(registry.toPath());
        }
    }

    private static JSONObject version(int serverId,int i) throws Exception {
        return new JSONObject().put("id",serverId).put("geom","POINT ("+(11+i)+" "+(21+i)+")")
                .put("fields",new JSONObject().put("name","legacy-"+i).put("code",i==0?"":("00"+i)));
    }

    @Test public void lostResponsePreservesLinePartsHolesAndTheLaterSavedVersion() throws Exception {
        for (String shape : new String[]{
                "LINESTRING (11 23, 17 29, 19 44)",
                "MULTIPOLYGON (((0 0,20 0,20 20,0 20,0 0),(2 2,2 5,5 5,5 2,2 2)),((100 100,110 100,110 110,100 100)))"}) {
            try (Endpoint server = new Endpoint(); Project p = new Project(server)) {
                p.seed(1,true,true,shape.startsWith("LINE") ? GeoConstants.GTLineString
                        : GeoConstants.GTMultiPolygon,shape);
                byte[] original;
                try (SQLiteDatabase db=p.open(); Cursor row=db.rawQuery(
                        "SELECT "+Constants.FIELD_GEOM+" FROM "+LAYER,null)) {
                    assertTrue(row.moveToFirst()); original = row.getBlob(0);
                }
                server.dropCreationResponse=true;
                assertFalse(p.send());
                assertEquals(1,server.featureWrites.get());
                String first=server.remoteFeatures.get(42);
                JSONObject expectedShape = new JSONObject().put("geom", shape);
                assertTrue(first,NgwFeatureData.sameSubmittedData(expectedShape,new JSONObject(first)));
                try (SQLiteDatabase db=p.open()) {
                    db.execSQL("UPDATE "+LAYER+" SET name='saved-later' WHERE _id=?",new Object[]{START});
                }
                server.dropCreationResponse=false;
                assertFalse(p.send());
                assertEquals(1,server.featureWrites.get());
                assertEquals(0,server.associations);
                p.reviewCreates(1,true);
                for(int round=0;round<4 && !p.send();round++) { /* Each new version has its own ACK boundary. */ }
                assertTrue(p.send());
                assertEquals(1,server.featureWrites.get());
                assertEquals(1,server.remoteFeatures.size());
                JSONObject later = new JSONObject(server.remoteFeatures.get(42));
                assertEquals("saved-later",later.getJSONObject("fields").getString("name"));
                assertTrue(NgwFeatureData.sameSubmittedData(expectedShape,later));
                assertEquals(1,server.associations);
                assertArrayEquals(p.originals.get(0),server.photos.get(42));
                try (SQLiteDatabase db=p.open();Cursor row=db.rawQuery(
                        "SELECT "+Constants.FIELD_GEOM+",name FROM "+LAYER+" WHERE _id=42",null)) {
                    assertTrue(row.moveToFirst()); assertArrayEquals(original,row.getBlob(0));
                    assertEquals("saved-later",row.getString(1));
                    assertEquals(0,FeatureChanges.getChangeCount(db,QUEUE));
                }
            }
        }
    }

    @Test public void databaseAtItsLimitRollsBackTheWholeUpgradeAndRecoversOnReopen() throws Exception {
        try (Endpoint server = new Endpoint(); Project p = new Project(server)) {
            p.seed(2,true,true);
            try (SQLiteDatabase db=p.open()) {
                // Bound only this owned SQLite file. Never fill the storage of the device.
                db.execSQL("VACUUM");
                long pages=android.database.DatabaseUtils.longForQuery(db,"PRAGMA page_count",null);
                long allowed=android.database.DatabaseUtils.longForQuery(db,"PRAGMA max_page_count="+pages,null);
                assertEquals(pages,allowed);
                try { LegacyUploadStore.capture(db); fail("Expected the file-local SQLite limit"); }
                catch (android.database.sqlite.SQLiteFullException expected) { }
                assertEquals(4,FeatureChanges.getChangeCount(db,QUEUE));
                assertFalse(FeatureChanges.hasOperationIdentity(db,QUEUE));
                assertEquals(0,android.database.DatabaseUtils.longForQuery(db,
                        "SELECT count(*) FROM sqlite_master WHERE name='ngm_upload_upgrade_230'",null));
                assertEquals(0,server.featureWrites.get());
            }
            assertTrue(p.send()); assertEquals(2,server.featureWrites.get());
            for (int i=0;i<2;i++) assertArrayEquals(p.originals.get(i),server.photos.get(42+i));
            assertTrue(p.send()); assertEquals(2,server.associations);
        }
    }

    @Test public void unreadablePhotoStageDoesNotBlockTheOtherFeatureOrRepeatItsPost() throws Exception {
        try (Endpoint server = new Endpoint(); Project p = new Project(server)) {
            p.seed(2,true,true);
            server.resourceMetadata = null;
            assertFalse(p.send());
            File blocked;
            try (SQLiteDatabase db=p.open()) {
                String id=FeatureChanges.operationId(db,QUEUE,2);
                blocked=new File(p.layer,".upload-attachment-"+id+"/payload.bin");
            }
            assertArrayEquals(p.originals.get(0), Files.readAllBytes(blocked.toPath()));
            File saved=new File(p.directory,"verified-synthetic-stage");
            Files.move(blocked.toPath(),saved.toPath());
            assertTrue(blocked.mkdir());
            File obstacle = new File(blocked,"owned-test");
            Files.write(obstacle.toPath(),new byte[]{1});
            server.resourceMetadata = p.metadata.toString();
            assertFalse(p.send());
            assertEquals(2,server.featureWrites.get());
            assertEquals(1,server.associations);
            assertArrayEquals(p.originals.get(1),server.photos.get(43));
            assertArrayEquals(p.originals.get(0),Files.readAllBytes(saved.toPath()));
            Files.delete(obstacle.toPath()); Files.delete(blocked.toPath());
            Files.move(saved.toPath(),blocked.toPath());
            assertTrue(p.send()); assertEquals(2,server.featureWrites.get());
            assertArrayEquals(p.originals.get(0),server.photos.get(42));
            assertTrue(p.send());assertEquals(2,server.associations);
        }
    }

    @Test public void cancellationAndForbiddenWriteRetainOwnerUntilPermissionReturns() throws Exception {
        try (Endpoint server = new Endpoint(); Project p = new Project(server)) {
            p.seed(1,true,true);
            server.holdRead=true;
            // The pre-upgrade workspace is synthetic and exclusively owned. A delayed
            // startup job for the initially empty emulator workspace must have finished
            // before triggering the read which will be cancelled.
            waitForThePreviousOwner();
            var task=new java.util.concurrent.FutureTask<Boolean>(p::send);
            Thread worker=new Thread(task,"upgrade-controlled-cancel");
            worker.start();
            try {
                long until=android.os.SystemClock.elapsedRealtime()+20_000;
                while (!server.readEntered.await(50,java.util.concurrent.TimeUnit.MILLISECONDS)) {
                    if (task.isDone()) fail("Worker ended before controlled read, result="+task.get()
                            +" busy="+ProjectOperationCoordinator.isBusy()
                            +" connected="+new NetworkUtil(p.app).isNetworkAvailable()
                            +" account="+(p.app.getAccount(p.account.name)!=null));
                    assertTrue("Read did not start within 20 seconds",android.os.SystemClock.elapsedRealtime()<until);
                }
                worker.interrupt();
            } finally {
                server.holdRead=false;
                server.releaseRead.countDown();
                worker.join(15000);
                assertFalse("The controlled sender must release the workspace",worker.isAlive());
            }
            assertFalse(task.get(15,java.util.concurrent.TimeUnit.SECONDS));
            assertEquals(0,server.featureWrites.get());
            server.status=403;
            assertFalse(p.send());
            assertEquals(0,server.featureWrites.get());
            try (SQLiteDatabase db=p.open()) {
                assertEquals(2,FeatureChanges.getChangeCount(db,QUEUE));
                assertArrayEquals(p.originals.get(0), Files.readAllBytes(new File(p.layer,START+"/"+PHOTO).toPath()));
            }
            server.status=200;
            Thread.sleep(10100);
            assertTrue(p.send()); assertEquals(1,server.featureWrites.get());
            assertArrayEquals(p.originals.get(0),server.photos.get(42));
            assertTrue(p.send());assertEquals(1,server.associations);
        }
    }

    @Test public void oldVectorLayerNineRejectedThenAllowedWithNoHistory() throws Exception {
        try (Endpoint server=new Endpoint(); Project p=new Project(server)) {
            p.seed(9,true,false);
            server.status=503;
            assertFalse(p.send()); assertEquals(0,server.remoteFeatures.size());
            try (SQLiteDatabase db=p.open()) {
                assertEquals(18,FeatureChanges.getChangeCount(db,QUEUE));
                assertEquals(9,UploadOperationJournal.count(db,LAYER,UploadOperationJournal.UNCERTAIN));
                assertEquals(9,UploadOperationJournal.count(db,LAYER,UploadOperationJournal.PREPARING));
                for (UploadOperationJournal.Entry entry : UploadOperationJournal.entries(db,LAYER)) {
                    if (entry.operation.equals("create")) assertEquals("http_503",entry.reason);
                    else assertEquals("upgrade_prepared",entry.reason);
                }
            }
            LocalChangesRepository.Page page=LocalChangesRepository.load(p.app,p.info.getProjectUid(),50,0);
            assertEquals(18,page.queueCount);
            assertEquals(9,page.pendingFeatures);
            assertEquals(9,page.pendingFiles);
            assertEquals(0,page.unqueuedFeatures);
            LocalChangesRepository.Page last=LocalChangesRepository.load(p.app,p.info.getProjectUid(),1,17);
            assertEquals(9,last.pendingFeatures);
            assertEquals(9,last.pendingFiles);
            int review = 0;
            for (LocalChangesRepository.Row row:page.rows)
                if (row.action == LocalChangesRepository.Action.REVIEW) review++;
            assertEquals(9,review);
            server.status=200;
            Thread.sleep(10100); // allow the real persisted retry interval to expire
            assertFalse(p.send());
            assertEquals(0,server.featureWrites.get());
            p.reviewCreates(9,false);
            assertTrue(p.send());
            p.checkNine();
            LocalChangesRepository.Page drained=LocalChangesRepository.load(p.app,p.info.getProjectUid(),1,0);
            assertEquals(0,drained.pendingFeatures);
            assertEquals(0,drained.pendingFiles);
        }
    }

    @Test public void noUuidOldVectorLosesNineCreationResponsesAndOnePhotoResponse() throws Exception {
        try (Endpoint server=new Endpoint(); Project p=new Project(server)) {
            p.seed(9,true,true);
            server.dropCreationResponse=true;
            assertFalse(p.send());
            assertEquals(9,server.featureWrites.get());
            assertEquals(0,server.associations);
            server.dropCreationResponse=false;
            server.losePhotoAck=true;
            assertFalse(p.send());
            assertEquals(0,server.associations);
            assertEquals(9,server.featureWrites.get());
            p.reviewCreates(9,true);
            assertFalse(p.send());
            assertEquals(9,server.associations);
            server.losePhotoAck=false;
            assertTrue(p.send());
            p.checkNine();
        }
    }

    @Test public void assignedIdAlreadyInUseKeepsExistingRowAndUsesASeparateLinkAfterRestart() throws Exception {
        try (Endpoint server=new Endpoint();Project p=new Project(server)) {
            p.seed(1,true,true);
            byte[] other=new GeoPoint(251,482).toBlob();
            try(SQLiteDatabase db=p.open()) {
                ContentValues unrelated=new ContentValues();
                unrelated.put("_id",42); unrelated.put("name","occupied"); unrelated.put(Constants.FIELD_GEOM,other);
                db.insertOrThrow(LAYER,null,unrelated);
            }
            File sibling=new File(p.layer,"42/919");
            assertTrue(sibling.getParentFile().mkdir());
            byte[] siblingBytes=new byte[]{4,2,9,1,9};
            Files.write(sibling.toPath(),siblingBytes);
            server.losePhotoAck=true;
            assertFalse(p.send());
            assertEquals(1,server.featureWrites.get());
            assertEquals(1,server.associations);
            server.losePhotoAck=false;
            assertTrue(p.send()); assertEquals(1,server.associations);
            assertArrayEquals(p.originals.get(0),server.photos.get(42));
            assertArrayEquals(p.originals.get(0),Files.readAllBytes(new File(p.layer,START+"/142").toPath()));
            assertArrayEquals(siblingBytes,Files.readAllBytes(sibling.toPath()));
            try(SQLiteDatabase db=p.open()) {
                assertEquals(0,FeatureChanges.getChangeCount(db,QUEUE));
                assertEquals(2,UploadOperationJournal.count(db,LAYER,UploadOperationJournal.CONFIRMED));
                assertEquals(42,android.database.DatabaseUtils.longForQuery(db,
                        "SELECT server_id FROM ngm_upload_links_230 WHERE active=1 AND local_id="+START,null));
                db.execSQL("UPDATE "+LAYER+" SET name='next-save' WHERE _id=?",new Object[]{START});
                FeatureChanges.add(db,QUEUE,START,Constants.CHANGE_OPERATION_CHANGED);
            }
            assertTrue(p.send());
            assertEquals("next-save",new JSONObject(server.remoteFeatures.get(42)).getJSONObject("fields").getString("name"));
            assertEquals(1,server.featureWrites.get());
            JSONObject remote=new JSONObject(server.remoteFeatures.get(42));
            remote.getJSONObject("fields").put("name","office-new");
            server.remoteFeatures.put(42,remote.toString());
            p.pull();
            try(SQLiteDatabase db=p.open();Cursor c=db.rawQuery("SELECT _id,name,"+Constants.FIELD_GEOM+
                    " FROM "+LAYER+" ORDER BY _id",null)) {
                assertTrue(c.moveToFirst());assertEquals(42,c.getLong(0));assertEquals("occupied",c.getString(1));
                assertArrayEquals(other,c.getBlob(2));
                assertTrue(c.moveToNext());assertEquals(START,c.getLong(0));assertEquals("office-new",c.getString(1));
                assertFalse(c.moveToNext());
            }
            assertArrayEquals(siblingBytes,Files.readAllBytes(sibling.toPath()));
            assertTrue(p.send());assertEquals(1,server.featureWrites.get());assertEquals(1,server.associations);
        }
    }

    @Test public void maximumExactIdAndBusyIdDoNotReplaceOtherObjects() throws Exception {
        try (Endpoint server=new Endpoint(); Project p=new Project(server)) {
            p.seed(2,true,true);
            server.remoteFeatures.put(77,version(77,0).toString());
            server.remoteFeatures.put(83,version(83,0).toString());
            server.remoteFeatures.put(89,version(89,1).toString());
            try (SQLiteDatabase db=p.open()) {
                db.execSQL("INSERT INTO "+LAYER+"(_id,name) VALUES(89,'unrelated')");
            }
            assertFalse(p.send());
            assertEquals(3,server.remoteFeatures.size());
            assertEquals(0,server.featureWrites.get());
            assertArrayEquals(p.originals.get(0),Files.readAllBytes(new File(p.layer,START+"/"+PHOTO).toPath()));
            assertArrayEquals(p.originals.get(1),Files.readAllBytes(new File(p.layer,(START+1)+"/"+(PHOTO+1)).toPath()));
            assertTrue(server.photos.isEmpty());
            assertFalse(server.photos.containsKey(77));assertFalse(server.photos.containsKey(89));
            try (SQLiteDatabase db=p.open(); Cursor c=db.rawQuery("SELECT name FROM "+LAYER+" WHERE _id=89",null)) {
                assertTrue(c.moveToFirst()); assertEquals("unrelated",c.getString(0));
            }
            assertFalse(p.send()); assertEquals(0,server.associations);
            try (SQLiteDatabase db=p.open()) { assertEquals(4,FeatureChanges.getChangeCount(db,QUEUE)); }
        }
    }

    @Test public void officeVersionSurvivesOldUpdateAndOldDeleteKeepsIntent() throws Exception {
        try (Endpoint server=new Endpoint(); Project p=new Project(server)) {
            p.seed(1,true,false);
            try (SQLiteDatabase db=p.open()) {
                db.execSQL("UPDATE "+QUEUE+" SET operation=4 WHERE _id=1");
                p.change(db,21,Constants.CHANGE_OPERATION_DELETE,-1,0,false);
            }
            String office=version((int)START,0).put("geom","POINT (101 102)").toString();
            String changed=version(21,3).toString();
            server.remoteFeatures.put((int)START,office); server.remoteFeatures.put(21,changed);
            assertFalse(p.send());
            assertEquals(office,server.remoteFeatures.get((int)START));assertEquals(changed,server.remoteFeatures.get(21));
            assertEquals(2,server.remoteFeatures.size());
            assertArrayEquals(p.originals.get(0),Files.readAllBytes(new File(p.layer,START+"/"+PHOTO).toPath()));
            assertFalse(server.photos.containsKey((int)START));
            try (SQLiteDatabase db=p.open()) {
                assertEquals(1,UploadOperationJournal.count(db,LAYER,UploadOperationJournal.PRESERVED));
                assertEquals(2,FeatureChanges.getChangeCount(db,QUEUE));
            }
            assertFalse(p.send());assertEquals(0,server.featureWrites.get());
            assertEquals(0,server.associations);
        }
    }

    @Test public void missingFieldIsRetainedAndDeliveredAfterSchemaReturns() throws Exception {
        try (Endpoint server=new Endpoint(); Project p=new Project(server)) {
            p.seed(1,true,true);
            JSONObject old=new JSONObject(p.metadata.toString());
            old.getJSONObject("feature_layer").getJSONArray("fields").remove(1);
            server.resourceMetadata=old.toString();
            assertFalse(p.send());assertEquals(0,server.featureWrites.get());
            assertEquals(0,server.associations);
            assertFalse(p.send());assertEquals(0,server.featureWrites.get());
            try (SQLiteDatabase db=p.open()) { assertEquals(2,FeatureChanges.getChangeCount(db,QUEUE)); }
            server.resourceMetadata=p.metadata.toString();
            p.reviewCreates(1,false);
            for (int n=0;n<3 && !p.send();n++) { /* a dependent file can require its own pass */ }
            assertTrue(p.send());
            assertEquals("",new JSONObject(server.remoteFeatures.get(42)).getJSONObject("fields").getString("code"));
            assertArrayEquals(p.originals.get(0),server.photos.get(42));
            assertEquals(1,server.featureWrites.get());
        }
    }

    @Test public void partialListAndLargeResourceNeverCreateCopiesOrUseAnUnverifiedId() throws Exception {
        try (Endpoint server=new Endpoint(); Project p=new Project(server)) {
            p.seed(2,false,true);
            server.partial=true;
            server.remoteFeatures.put(81,version(81,0).toString());
            assertFalse(p.send());assertEquals(1,server.remoteFeatures.size());
            assertEquals(0,server.featureWrites.get());
            server.partial=false;assertFalse(p.send());assertEquals(0,server.featureWrites.get());
            try (SQLiteDatabase db=p.open()) { assertEquals(2,FeatureChanges.getChangeCount(db,QUEUE)); }
        }
        try (Endpoint server=new Endpoint(); Project p=new Project(server)) {
            p.seed(1,false,false);
            for (int i=0;i<5001;i++) server.remoteFeatures.put(200+i,"{\"id\":"+(200+i)+"}");
            assertFalse(p.send());assertEquals(5001,server.remoteFeatures.size());
            assertFalse(p.send());assertEquals(0,server.featureWrites.get());
            try (SQLiteDatabase db=p.open()) { assertEquals(1,FeatureChanges.getChangeCount(db,QUEUE)); }
        }
    }

    @Test public void twoWorkspacesAndChangedAccountNeverShareIdentifiersOrFiles() throws Exception {
        try (Endpoint one=new Endpoint(); Project a=new Project(one);
             Endpoint two=new Endpoint(); Project b=new Project(two)) {
            a.seed(1,true,false);b.seed(1,true,true);
            one.resourceMetadata=null;
            assertFalse(a.send());assertEquals(0,one.featureWrites.get());
            AccountManager manager=AccountManager.get(a.app);
            manager.setUserData(a.account,"url",two.url());
            one.resourceMetadata=a.metadata.toString();
            assertFalse(a.send());assertEquals(0,two.featureWrites.get());
            assertTrue(b.send());assertEquals(1,two.featureWrites.get());
            manager.setUserData(a.account,"url",one.url());
            assertTrue(a.send());assertEquals(1,one.featureWrites.get());
            assertEquals(1,two.associations);assertEquals(1,one.associations);
            assertTrue(a.send());assertTrue(b.send());
        }
    }
}
