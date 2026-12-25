package com.nextgis.mobile.reliability;

import android.content.ContentValues;
import android.content.SharedPreferences;
import com.nextgis.maplib.map.MapContentProviderHelper;
import com.nextgis.maplib.map.NGWVectorLayer;
import com.nextgis.maplib.util.UploadOperationJournal;
import com.nextgis.maplib.util.UploadTransactionJournal;
import com.nextgis.maplibui.GISApplication;
import com.nextgis.maplibui.mapui.LocalChangesWorker;
import androidx.work.WorkManager;
import java.util.concurrent.TimeUnit;
import android.content.SyncResult;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.nextgis.maplib.datasource.GeoPoint;
import com.nextgis.maplib.datasource.Field;
import com.nextgis.maplib.datasource.ngw.Connection;
import com.nextgis.maplib.util.AttachItem;
import com.nextgis.maplib.util.DatabaseContext;
import com.nextgis.maplib.util.Constants;
import com.nextgis.maplib.util.FeatureChanges;
import com.nextgis.maplib.util.GeoConstants;
import com.nextgis.maplib.util.SyncWorkspaceSession;
import java.io.BufferedReader;
import java.io.File;
import java.nio.file.Files;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** SYNC-06. Only the host adapter knows the private stand account. Never use installed user projects. */
@RunWith(AndroidJUnit4.class)
public class IsolatedSyncStandTest {
    private static final String HOST = "http://127.0.0.1:18541";

    private static JSONObject control(String route) throws Exception {
        HttpURLConnection connection = (HttpURLConnection)new URL(HOST + "/stand/" + route).openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setReadTimeout(75000);
        connection.setConnectTimeout(4000);
        if (route.startsWith("office/")) connection.setRequestMethod("POST");
        try {
            assertEquals(200,connection.getResponseCode());
            try (BufferedReader input = new BufferedReader(new InputStreamReader(
                    connection.getInputStream(),StandardCharsets.UTF_8))) {
                return new JSONObject(input.readLine());
            }
        } finally { connection.disconnect(); }
    }

    private static boolean withPhoto(JSONObject manifest, String role) throws Exception {
        JSONArray roles = manifest.optJSONArray("photo_layers");
        if (roles == null) return false;
        for (int i = 0; i < roles.length(); i++) {
            if (role.equals(roles.getString(i))) return true;
        }
        return false;
    }

    private static void savePhoto(NGWVectorLayer layer, SQLiteDatabase db, String run) throws Exception {
        byte[] bytes = LocalChangesUploadTest.testJpeg(0);
        File folder = new File(layer.getPath(), "10000001");
        assertTrue(folder.mkdirs());
        Files.write(new File(folder, "10000050").toPath(), bytes);
        AttachItem photo = new AttachItem("10000050", "field-" + run + ".jpg", "image/jpeg", "field", bytes.length);
        Files.write(new File(folder, "meta.json").toPath(),
                new JSONArray().put(photo.toJSON()).toString().getBytes(StandardCharsets.UTF_8));
        FeatureChanges.add(db, layer.getChangeTableName(), 10000001L, 10000050L, Constants.CHANGE_OPERATION_NEW);
    }

    private static final String BOUNDARY = "sync-06-boundary";

    @Test public void commitOrdinaryWithoutResult() throws Exception { seed("ordinary"); }
    @Test public void verifyOrdinaryAfterRestart() throws Exception { resume("ordinary"); }
    @Test public void commitLinkedWithoutResult() throws Exception { seed("linked"); }
    @Test public void verifyLinkedAfterRestart() throws Exception { resume("linked"); }

    private void seed(String role) throws Exception {
        String run = InstrumentationRegistry.getArguments().getString("standRun","");
        assertTrue("Missing isolated SYNC-06 adapter",run.matches("[a-f0-9]{16}"));
        JSONObject options = control("manifest");
        assertEquals(run,options.getString("run"));
        assertNotEquals(options.getInt("ordinary"),options.getInt("linked"));
        try (EmulatorNetworkFixture network = new EmulatorNetworkFixture(
                InstrumentationRegistry.getInstrumentation().getTargetContext())) {
            network.connected(true);
            int rid = options.getInt(role);
            assertTrue(rid > 0);
            try (LocalChangesUploadTest.Endpoint endpoint = new LocalChangesUploadTest.Endpoint() {
                @Override String url() { return HOST; }
                @Override java.util.List<Field> ordinaryFields() {
                    return java.util.Arrays.asList(
                            new Field(GeoConstants.FTString,"name","Label"),
                            new Field(GeoConstants.FTInteger,"business_integer","Number"));
                }
            }) {
                endpoint.points = true;
                LocalChangesUploadTest.Fixture f = new LocalChangesUploadTest.Fixture(endpoint);
                boolean saved = false;
                try {
                    f.layer.setRemoteId(rid);
                    f.layer.setSyncType(Constants.SYNC_ALL);
                    f.layer.setSyncDirection(3);
                    int type = "linked".equals(role) ? Connection.NGWResourceTypePostgisLayer
                            : Connection.NGWResourceTypeVectorLayer;
                    f.layer.fromJSON(f.layer.toJSON().put("ngw_layer_type",type)
                            .put("ngw_version_major",5).put("ngw_version_minor",7)
                            .put(GeoConstants.GEOJSON_CRS,GeoConstants.CRS_WEB_MERCATOR));
                    SQLiteDatabase db = DatabaseContext.getDatabaseForLayer(f.layer,false);
                    ContentValues row = new ContentValues();
                    row.put(Constants.FIELD_ID,10000001L);
                    row.put("name","field_" + run);
                    row.put("business_integer",17);
                    row.put(Constants.FIELD_GEOM,new GeoPoint(101,202).toBlob());
                    boolean photo = withPhoto(options, role);
                    if (photo) network.connected(false);
                    db.insertOrThrow(f.layerBasename,null,row);
                    FeatureChanges.add(db,f.layer.getChangeTableName(),10000001L,Constants.CHANGE_OPERATION_NEW);
                    if (photo) savePhoto(f.layer, db, run);
                    assertTrue(f.layer.save());
                    assertTrue(f.map.save());
                    if (photo) {
                        assertFalse(f.send());
                        assertEquals(2, f.pending(f.layer));
                        assertEquals(0, control("evidence").getJSONObject("checks").getJSONObject(role).getInt("commits"));
                        network.connected(true);
                    }
                    assertFalse("The test gateway denies the first result read",f.send());
                    assertEquals(photo ? 2 : 1,f.pending(f.layer));
                    f.cancelJobs();
                    UploadOperationJournal.Entry receipt = f.creationReceipt();
                    UploadTransactionJournal.Entry transaction = UploadTransactionJournal.find(db, f.layerBasename, receipt.id);
                    assertNotNull(transaction);
                    assertTrue(transaction.commitStarted);
                    assertEquals(UploadTransactionJournal.COMMIT_STARTED, transaction.phase);
                    assertTrue(transaction.remoteId < 0 && receipt.remoteId < 0);
                    assertNotNull(f.layer.getFeature(10000001L));
                    JSONObject seen = control("evidence").getJSONObject("checks").getJSONObject(role);
                    assertTrue(seen.getBoolean("committed") && seen.getBoolean("denied"));
                    assertFalse(seen.optBoolean("read_after_loss"));
                    assertEquals(transaction.transactionId, seen.getLong("tid"));
                    assertTrue(f.app.getSharedPreferences(BOUNDARY, 0).edit()
                            .putString("run", run).putString("role", role)
                            .putBoolean("photo", photo)
                            .putString("operation", receipt.id).putString("layer", f.layerBasename)
                            .putString("account", f.account.name).putInt("pid", android.os.Process.myPid())
                            .putLong("transaction", transaction.transactionId).commit());
                    // Leave this exact durable project to the next process. It must finish itself.
                    saved = true;
                } finally {
                    if (!saved) f.close();
                }
            }
        }
    }

    private void resume(String role) throws Exception {
        GISApplication app = (GISApplication)InstrumentationRegistry.getInstrumentation()
                .getTargetContext().getApplicationContext();
        SharedPreferences proof = app.getSharedPreferences(BOUNDARY, 0);
        String run = InstrumentationRegistry.getArguments().getString("standRun", "");
        assertEquals(run, proof.getString("run", null));
        assertEquals(role, proof.getString("role", null));
        assertTrue(proof.getInt("pid", -1) > 0);
        assertNotEquals("Process did not change", proof.getInt("pid", -1), android.os.Process.myPid());
        JSONObject options = control("manifest");
        assertEquals(run, options.getString("run"));
        assertEquals(proof.getBoolean("photo", false), withPhoto(options, role));
        String table = proof.getString("layer", null);
        String id = proof.getString("operation", null);
        assertNotNull(table);
        assertNotNull(id);
        MapContentProviderHelper map = (MapContentProviderHelper)app.getMap();
        NGWVectorLayer layer = (NGWVectorLayer)map.getLayerByPathName(table);
        assertNotNull(layer);
        assertEquals(options.getInt(role), layer.getRemoteId());
        assertEquals(proof.getString("account", null), layer.getAccountName());
        SQLiteDatabase db = map.getDatabase(false);
        // No call to send, schedule, reconcile, change direction, or open an Activity.
        // MainApplication and the normal worker own recovery after process death.
        long limit = android.os.SystemClock.elapsedRealtime() + 90000;
        while (FeatureChanges.getChangeCount(db, layer.getChangeTableName()) != 0
                && android.os.SystemClock.elapsedRealtime() < limit) Thread.sleep(200);
        assertEquals("Background startup did not drain the saved queue", 0,
                FeatureChanges.getChangeCount(db, layer.getChangeTableName()));
        UploadOperationJournal.Entry receipt = UploadOperationJournal.find(db, table, id);
        assertNotNull(receipt);
        assertEquals(UploadOperationJournal.CONFIRMED, receipt.state);
        UploadTransactionJournal.Entry transaction = UploadTransactionJournal.find(db, table, id);
        assertNotNull(transaction);
        assertEquals(proof.getLong("transaction", -1), transaction.transactionId);
        assertEquals(UploadTransactionJournal.COMMITTED, transaction.phase);
        assertEquals(receipt.remoteId, transaction.remoteId);
        assertNull(layer.getFeature(10000001L));
        assertNotNull(layer.getFeature(receipt.remoteId));
        // Only exercise repeated delivery after the automatic confirmation above.
        for (int pass = 0; pass < 2; pass++) {
            long deadline = android.os.SystemClock.elapsedRealtime() + 15000;
            while (!LocalChangesWorker.uploadProject(app, map.getPath().getCanonicalPath())) {
                assertTrue("Upload worker remained busy", android.os.SystemClock.elapsedRealtime() < deadline);
                Thread.sleep(200);
            }
        }
        JSONObject observed = control("office/" + role);
        long fid = observed.getLong("fid");
        assertEquals(run, observed.getString("run"));
        assertEquals(receipt.remoteId, fid);
        try (SyncWorkspaceSession session = new SyncWorkspaceSession(map);
             SyncWorkspaceSession.Scope ignored = session.enter()) {
            boolean ok = layer.getChangesFromServer(app.getAuthority(), new SyncResult());
            long deadline = android.os.SystemClock.elapsedRealtime() + 90000;
            while (!session.isQuiet() && android.os.SystemClock.elapsedRealtime() < deadline) {
                session.expireUndelivered();
                session.waitForProgress();
            }
            assertTrue("Independent pull on " + role, ok && session.isQuiet() && !session.hasFailed());
        }
        try (Cursor c = db.query(table, new String[]{"name"}, Constants.FIELD_ID + "=?",
                new String[]{Long.toString(fid)}, null, null, null)) {
            assertTrue(c.moveToFirst());
            assertEquals("office_" + run, c.getString(0));
            assertFalse(c.moveToNext());
        }
        assertEquals(0, FeatureChanges.getChangeCount(db, layer.getChangeTableName()));
        if (withPhoto(options, role)) {
            JSONObject evidence = control("evidence").getJSONObject("checks").getJSONObject(role);
            assertEquals(1, evidence.getInt("attachment_posts"));
            assertTrue(evidence.getBoolean("withheld_attachment_ack"));
            assertTrue(evidence.getBoolean("after_photo_stop"));
            assertTrue(evidence.getBoolean("phone_photo_download"));
            assertTrue(evidence.getBoolean("photo_preserved_after_office"));
            File parent = new File(layer.getPath(), Long.toString(fid));
            File photo = new File(parent, Long.toString(evidence.getLong("attachment_id")));
            assertArrayEquals(LocalChangesUploadTest.testJpeg(0), Files.readAllBytes(photo.toPath()));
        }
        WorkManager.getInstance(app).cancelAllWorkByTag("local-changes-upload").getResult().get(10, TimeUnit.SECONDS);
        android.accounts.Account account = app.getAccount(layer.getAccountName());
        assertNotNull(account);
        assertTrue(layer.delete(false));
        assertTrue(map.save());
        assertTrue(android.accounts.AccountManager.get(app).removeAccountExplicitly(account));
        assertTrue(proof.edit().clear().commit());
    }
}
