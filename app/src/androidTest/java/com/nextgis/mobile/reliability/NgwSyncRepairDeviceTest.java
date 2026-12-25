package com.nextgis.mobile.reliability;

import android.accounts.Account;
import android.accounts.AccountManager;
import android.content.*;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.nextgis.maplib.datasource.GeoPoint;
import com.nextgis.maplib.map.*;
import com.nextgis.maplib.util.*;
import com.nextgis.maplibui.GISApplication;
import com.nextgis.maplibui.mapui.NGWVectorLayerUI;
import java.io.File;
import java.nio.file.Files;
import com.nextgis.maplibui.util.ProjectOperationCoordinator;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Use -e repair319 seed on the old verification APK, install -r, then run upgrade and guard. */
@RunWith(AndroidJUnit4.class)
public class NgwSyncRepairDeviceTest {
    private static final long ID=10000006L, PHOTO=10000050L;
    private static final String STATE="repair319";
    private static GISApplication app() {
        GISApplication app=(GISApplication)InstrumentationRegistry.getInstrumentation()
                .getTargetContext().getApplicationContext();
        assertEquals("com.nextgis.mobile.verification.debug",app.getPackageName());
        assertTrue("Isolated emulator only", "ranchu".equals(android.os.Build.HARDWARE)
                || "goldfish".equals(android.os.Build.HARDWARE));
        return app;
    }

    // Each slot has a separate account, the same resource ID, and a private HTTP fixture.
    private static final int DISABLED = 11;
    private static void seedLayer(int slot, boolean old) throws Exception {
        boolean manual = slot % 2 != 0;
        GISApplication app=app();
        try(LocalChangesUploadTest.Endpoint endpoint=new LocalChangesUploadTest.Endpoint()) {
            endpoint.pointServer();
            // Use the unique-name fixture for both origins. Upload receipts outlive deleted tables.
            LocalChangesUploadTest.Fixture f=new LocalChangesUploadTest.Fixture(endpoint,true,true);
            NGWVectorLayerUI layer=f.layer;
            JSONObject config=layer.toJSON().put("sync_type",14).put("sync_direction",3);
            config.remove("id"); config.remove("account");
            String raw=config.toString();
            layer.applyMobileConfigPreservingAuthoritativeSchema(config);
            layer.setLayerOriginMetadata(manual ? LayerOriginMetadata.manualNgwLayer(0)
                    : LayerOriginMetadata.collectorLayer("test-319",0,0));
            layer.setCollectorEditable(true);
            assertEquals(old?1:14,layer.getSyncType());
            assertTrue(layer.save());
            assertTrue(layer.getPreferences().edit().putString(SettingsConstants.KEY_PREF_LAST_CONFIG_HASH,
                    LayerConfigUtil.md5(raw)).commit());
            SQLiteDatabase db=DatabaseContext.getDatabaseForLayer(layer,false);
            String table=layer.getPath().getName();
            for(long i=1;i<=4;i++){
                ContentValues values=new ContentValues();
                values.put("_id",i); values.put("name","server-"+i);
                values.put(Constants.FIELD_GEOM,new GeoPoint(i,i).toBlob());
                db.insertOrThrow(table,null,values);
            }
            assertTrue(UploadOperationJournal.entries(db,table).isEmpty());
            String op=java.util.UUID.randomUUID().toString();
            byte[] geometry=new GeoPoint(10,20).toBlob();
            LayerDatabaseTransaction.run(db,()->{
                ContentValues row=new ContentValues();
                row.put("_id",ID); row.put("name","pending");
                row.put(Constants.FIELD_GEOM,geometry);
                android.net.Uri saved=layer.insert(android.net.Uri.parse("content://"+app.getAuthority()+"/"+table).buildUpon()
                        .appendQueryParameter(FeatureSaveJournal.URI_PARAMETER,op).build(),row);
                assertEquals(ID,ContentUris.parseId(saved));
                FeatureSaveJournal.holdUpload(db,table,ID,op);
                return null;
            });
            File folder=new File(layer.getPath(),Long.toString(ID));
            assertTrue(folder.isDirectory()||folder.mkdirs());
            byte[] jpeg=LocalChangesUploadTest.testJpeg(0);
            Files.write(new File(folder,Long.toString(PHOTO)).toPath(),jpeg);
            AttachItem photo=new AttachItem(Long.toString(PHOTO),"field.jpg","image/jpeg","field",jpeg.length);
            Files.write(new File(folder,"meta.json").toPath(),new JSONArray().put(photo.toJSON()).toString()
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            layer.addChange(ID,PHOTO,Constants.CHANGE_OPERATION_NEW);
            LayerDatabaseTransaction.run(db,()->{FeatureSaveJournal.completeForm(db,table,op,ID);return null;});
            FeatureSaveJournal.releaseUpload(db,table,op);
            assertEquals(old?0:2,f.pending(layer));
            assertTrue(layer.save()); assertTrue(f.map.save());
            if (old && slot == DISABLED) {
                // The operator already fixed the switch, but not the missing queue.
                layer.setSyncType(Constants.SYNC_ALL);
                assertEquals(14, layer.getSyncType());
                assertEquals(0, f.pending(layer));
                assertTrue(layer.save());
            }
            assertTrue(app.getSharedPreferences(STATE,0).edit().putString("table"+slot,table)
                    .putString("raw"+slot,raw).putString("account"+slot,f.account.name).commit());
        }
    }

    @Test public void repairAfterUpdate() throws Exception {
        String phase=InstrumentationRegistry.getArguments().getString("repair319","fresh");
        if ("guard".equals(phase)) {
            try (LocalChangesUploadTest.Endpoint endpoint = new LocalChangesUploadTest.Endpoint()) {
                endpoint.pointServer();
                try (LocalChangesUploadTest.Fixture f = new LocalChangesUploadTest.Fixture(endpoint,true,false)) {
                    JSONObject cfg = f.layer.toJSON().put("sync_type",14).put("sync_direction",3);
                    cfg.remove("account"); cfg.remove("id");
                    JSONObject metadata = new JSONObject(endpoint.resourceMetadata);
                    metadata.getJSONObject("resource").put("description",cfg.toString());
                    endpoint.resourceMetadata = metadata.toString();
                    f.layer.setLayerOriginMetadata(LayerOriginMetadata.manualNgwLayer(0));
                    SQLiteDatabase db = DatabaseContext.getDatabaseForLayer(f.layer,false);
                    ContentValues row = new ContentValues();
                    row.put("name","ambiguous");row.put("_id",ID);
                    row.put(Constants.FIELD_GEOM,new GeoPoint(10,20).toBlob());
                    db.insertOrThrow(f.layerBasename,null,row);
                    File jpg = new File(f.layer.getPath(),ID+"/"+PHOTO);
                    assertTrue(jpg.getParentFile().mkdirs());
                    Files.write(jpg.toPath(), LocalChangesUploadTest.testJpeg(0));
                    for (int i=0;i<2;i++) {
                        SyncResult result = new SyncResult();
                        new com.nextgis.maplib.datasource.ngw.SyncAdapter(app(),true).onPerformSync(
                                f.account,new Bundle(),app().getAuthority(),null,result);
                        assertEquals(14,f.layer.getSyncType());
                        assertTrue(result.hasError());
                        assertEquals(0,endpoint.featureWrites.get());
                        assertEquals(1,android.database.DatabaseUtils.queryNumEntries(db,f.layerBasename));
                        assertArrayEquals(LocalChangesUploadTest.testJpeg(0),Files.readAllBytes(jpg.toPath()));
                        assertTrue(com.nextgis.maplibui.service.LayerFillService.hasPendingReplacementChanges(f.layer));
                    }
                }
            }
            return;
        }
        if("seed".equals(phase)){
            for (int slot=0;slot<=DISABLED;slot++) seedLayer(slot,true);
            return;
        }
        try (ProjectOperationCoordinator.Lease lease = ProjectOperationCoordinator.tryBegin(
                app(), ProjectOperationCoordinator.Kind.DATA_SYNC)) {
            assertNotNull("First pass must have exclusive ownership like ProjectSyncRunner",lease);
            boolean upgrade = "upgrade".equals(phase);
            for (int slot=0;slot<(upgrade ? DISABLED+1 : 2);slot++) {
                if (!upgrade) seedLayer(slot,false);
                checkFirstSync(slot,upgrade);
            }
        }
    }

    private static void checkFirstSync(int slot,boolean old) throws Exception {
        boolean manual = slot % 2 != 0;
        GISApplication app=app();
        SharedPreferences state=app.getSharedPreferences(STATE,0);
        String name=state.getString("table"+slot,null);
        assertNotNull(name);
        MapContentProviderHelper map=(MapContentProviderHelper)app.getMap();
        Account account=app.getAccount(state.getString("account"+slot,null));
        assertNotNull(account);
        NGWVectorLayerUI layer=(NGWVectorLayerUI)map.getLayerByPathName(name);
        assertNotNull(layer);
        int initialType = old && slot < DISABLED ? 1 : 14;
        assertEquals(initialType,layer.getSyncType());
        assertEquals(!manual,layer.getLayerOriginMetadata().isManagedByProject());
        SQLiteDatabase db=DatabaseContext.getDatabaseForLayer(layer,false);
        assertEquals(5,android.database.DatabaseUtils.queryNumEntries(db,name));
        assertEquals(old?0:2,FeatureChanges.getChangeCount(db,layer.getChangeTableName()));
        try(LocalChangesUploadTest.Endpoint endpoint=new LocalChangesUploadTest.Endpoint()) {
            endpoint.pointServer();
            JSONObject metadata=LocalChangesUploadTest.lisaResourceMetadata(true);
            metadata.getJSONObject("postgis_layer").put("table","field_points").put("geometry_type","POINT");
            metadata.getJSONObject("resource").put("description",state.getString("raw"+slot,null));
            endpoint.resourceMetadata=metadata.toString();
            for(int i=1;i<=4;i++)endpoint.remoteFeatures.put(i,new JSONObject().put("id",i)
                    .put("geom","POINT ("+i+" "+i+")").put("fields",new JSONObject().put("name","server-"+i)).toString());
            AccountManager.get(app).setUserData(account,"url",endpoint.url());
            for(int pass=1;pass<=3;pass++){
                if (pass == 3) {
                    layer.fromJSON(layer.toJSON().put("sync_type",Constants.SYNC_NONE));
                    assertTrue(layer.save());
                    assertEquals(Constants.SYNC_NONE,layer.getSyncType());
                }
                SyncResult result=new SyncResult();
                new com.nextgis.maplib.datasource.ngw.SyncAdapter(app,true).onPerformSync(
                        account,new Bundle(),app.getAuthority(),null,result);
                String summary="319 slot="+slot+" initial="+initialType+" manual="+manual+" pass="+pass+" type="+layer.getSyncType()
                        +" local="+android.database.DatabaseUtils.queryNumEntries(db,name)
                        +" remote="+endpoint.remoteFeatures.size()+" posts="+endpoint.plainFeaturePosts
                        +" photos="+endpoint.photos.size()+" meta="+endpoint.resourceReads+" result="+result;
                android.util.Log.i("Repair319",summary);
                assertNull(summary,endpoint.error);
                assertEquals(summary,14,layer.getSyncType());
                assertEquals(summary,5,endpoint.remoteFeatures.size());
                assertEquals(5,android.database.DatabaseUtils.queryNumEntries(db,name));
                assertEquals(1,endpoint.plainFeaturePosts.get());
                assertEquals(1,endpoint.associations);
                assertArrayEquals(LocalChangesUploadTest.testJpeg(0),endpoint.photos.get(42));
                assertArrayEquals(LocalChangesUploadTest.testJpeg(0),
                        Files.readAllBytes(new File(layer.getPath(),"42/142").toPath()));
                JSONObject saved=new JSONObject(endpoint.remoteFeatures.get(42));
                assertEquals("pending",saved.getJSONObject("fields").getString("name"));
                assertEquals("POINT (10.0 20.0)",saved.getString("geom"));
                assertEquals(0,FeatureChanges.getChangeCount(db,layer.getChangeTableName()));
                assertFalse(summary,result.hasError());
                assertTrue(layer.load());
                layer.setSyncType(Constants.SYNC_NONE);
                assertEquals(14,layer.getSyncType());
            }
        } finally {
            assertTrue(layer.delete(false));map.save();
            assertTrue(AccountManager.get(app).removeAccountExplicitly(account));
        }
    }
}
