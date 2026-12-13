package com.nextgis.mobile.reliability;

import android.content.SharedPreferences;
import android.database.DatabaseUtils;
import android.os.Bundle;
import android.preference.PreferenceManager;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.nextgis.maplib.datasource.*;
import com.nextgis.maplib.datasource.ngw.Connection;
import com.nextgis.maplib.map.MapContentProviderHelper;
import com.nextgis.maplib.util.*;
import com.nextgis.maplibui.GISApplication;
import com.nextgis.maplibui.mapui.NGWVectorLayerUI;
import com.nextgis.mobile.util.*;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.*;

import static com.nextgis.mobile.util.FieldConflictPolicy.Kind.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class Sync02EditableTest {
    private static final String KEY = AppSettingsConstants.KEY_PREF_SYNC_AUTO_CONFLICTS;
    private static final String POINT = "POINT (10 20)";
    private static final String LINE = "LINESTRING (1 2, 4 5, 8 9)";
    private static final String POLY = "MULTIPOLYGON (((0 0, 0 20, 20 20, 20 0, 0 0)," +
            "(2 2, 5 2, 5 5, 2 5, 2 2)),((30 30, 30 40, 40 40, 40 30, 30 30)))";
    private GISApplication app;
    private MapContentProviderHelper map;
    private NGWVectorLayerUI layer;
    private SharedPreferences prefs;
    private Sync02EditableSource src;
    private FieldConflictSync sync;
    private boolean previous, existed;
    private String original;

    @Before public void isolate() {
        app = (GISApplication) InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
        assertEquals("com.nextgis.mobile.verification.debug",app.getPackageName());
        assertTrue(Arrays.asList("ranchu","goldfish").contains(android.os.Build.HARDWARE));
        map = (MapContentProviderHelper) app.getMap();
        prefs = PreferenceManager.getDefaultSharedPreferences(app);
        existed = prefs.contains(KEY);
        previous = prefs.getBoolean(KEY,true);
        assertTrue(prefs.edit().remove(KEY).commit());
        assertTrue(FieldConflictPolicy.automatic(app));
    }

    @After public void close() throws Exception {
        if (prefs != null) assertTrue((existed ? prefs.edit().putBoolean(KEY,previous) : prefs.edit().remove(KEY)).commit());
        if (layer != null) {
            assertTrue(layer.delete(false));
            assertTrue(map.save());
        }
    }

    private void setup() throws Exception { setup(POINT, GeoConstants.GTPoint, false, false); }

    private void setup(String wkt, int type, boolean restart, boolean reopen) throws Exception {
        String name = "sync02_edit_" + (restart ? "reopen" : UUID.randomUUID().toString().replace("-",""));
        layer = (NGWVectorLayerUI)map.getLayerByPathName(name);
        if (layer == null) {
            layer = new NGWVectorLayerUI(app,new File(map.getPath(),name));
            if (reopen) assertTrue(layer.load());
            map.addLayer(layer);
        }
        if (!reopen) {
            List<Field> fields = new ArrayList<>();
            for (String field : Sync02EditableSource.FIELDS) fields.add(new Field(GeoConstants.FTString,field,field));
            layer.setName(name);
            layer.beginBulkImport();
            layer.create(type, fields);
            layer.endBulkImport();
            layer.setAccountName("synthetic-sync02");
            layer.setRemoteId(type == GeoConstants.GTPoint ? 1834 : type == GeoConstants.GTLineString ? 1842 : 1843);
            layer.fromJSON(layer.toJSON().put("ngw_layer_type", Connection.NGWResourceTypePostgisLayer));
            layer.setSyncType(Constants.SYNC_ALL);
            layer.setSyncDirection(3);
            layer.setCollectorEditable(true);
            layer.setVisible(true);
            assertTrue(layer.save());
            assertTrue(map.save());
        }
        src = new Sync02EditableSource(app,layer);
        sync = new FieldConflictSync(app,layer,src);
        original = new JSONObject().put("geom",wkt).put("files",new JSONObject())
                .put("fields",new JSONObject().put("classobj","pine").put("typeobj","pine-A")
                        .put("label","old").put("descript","old").put("checkattach","off")
                        .put("district","A")).toString();
        src.live.put(1L,original);
        src.live.put(2L,original);
        if (!reopen) src.pull(sync,1L,2L);
    }

    private static String field(String body, String key, Object value) throws Exception {
        JSONObject j = new JSONObject(body);
        j.getJSONObject("fields").put(key,value);
        return j.toString();
    }
    private static String label(String body) throws Exception { return new JSONObject(body).getJSONObject("fields").getString("label"); }
    private String photo(String body, String name, byte[] bytes) throws Exception {
        JSONObject row = new JSONObject(body);
        row.getJSONObject("files").put(name,src.pin(bytes));
        return row.toString();
    }
    private long count() { return FeatureChanges.getEntriesCount(src.db,layer.getChangeTableName()); }
    private void stable() throws Exception {
        src.pull(sync);
        src.verify(sync);
        int writes = src.actions.size();
        assertEquals(0,sync.send());
        assertEquals(writes,src.actions.size());
    }

    @Test public void generalSettingsControlIsCheckedAndPersists() {
        String general = com.nextgis.maplibui.util.SettingsConstantsUI.ACTION_PREFS_GENERAL;
        for (boolean expected : new boolean[]{true,false}) {
            try (androidx.test.core.app.ActivityScenario<com.nextgis.mobile.activity.SettingsActivity> scenario =
                         androidx.test.core.app.ActivityScenario.launch(com.nextgis.mobile.activity.SettingsActivity.class)) {
                scenario.onActivity(activity -> {
                    Bundle args = new Bundle();
                    args.putString(androidx.preference.PreferenceFragmentCompat.ARG_PREFERENCE_ROOT,general);
                    activity.replaceSettingsFragment(args);
                    activity.getSupportFragmentManager().executePendingTransactions();
                    com.nextgis.mobile.fragment.SettingsFragment fragment = (com.nextgis.mobile.fragment.SettingsFragment)
                            activity.getSupportFragmentManager().findFragmentByTag(general);
                    assertNotNull(fragment);
                    androidx.preference.CheckBoxPreference control = fragment.findPreference(KEY);
                    assertNotNull(control);
                    assertEquals(activity.getString(com.nextgis.mobile.R.string.sync_auto_conflicts_title), control.getTitle());
                    assertEquals(expected,control.isChecked());
                    control.performClick();
                    assertEquals(!expected,FieldConflictPolicy.automatic(app));
                });
            }
        }
    }

    @Test public void separateAttachmentsMergeAndMissingBytesNeverConfirm() throws Exception {
        setup();
        byte[] a = {4,5,6}, b = {0,1,2};
        sync.save(1,photo(original,"a",a),false);
        src.live.put(1L,photo(original,"b",b));
        src.pull(sync,1L);
        Files.write(src.file(Sync02EditableSource.digest(a)).toPath(),b);
        assertEquals(1,sync.send());
        assertTrue(src.actions.isEmpty());
        src.pin(a);
        assertEquals(0,sync.send());
        assertEquals(Collections.singletonList(UPDATE),src.actions);
        assertArrayEquals(a,src.uploaded.get("1/a"));
        assertArrayEquals(b,src.uploaded.get("1/b"));
        stable();
    }

    @Test public void lostUpdateReplyAfterNewServerEditDoesNotRestoreOldReceipt() throws Exception {
        setup();
        sync.save(1,field(original,"label","mine"),false);
        src.loseReply = true;
        assertEquals(1,sync.send());
        src.live.put(1L,field(original,"label","later"));
        src.pull(sync,1L);
        assertEquals(0,sync.send());
        assertEquals(Collections.singletonList(UPDATE),src.actions);
        assertEquals("later",label(sync.confirmed().get(1L)));
        stable();
    }

    @Test public void delayedReplyCannotUndoReturnToOriginalValue() throws Exception {
        setup();
        sync.save(1,field(original,"label","mine"),false);
        src.loseReply = true;
        assertEquals(1,sync.send());
        src.live.put(1L,original);
        src.pull(sync,1L);
        assertEquals(0,sync.send());
        assertEquals(original,sync.confirmed().get(1L));
        stable();
    }

    @Test public void delayedCopiesRespectLaterEditAndDeletionOfAssignedIds() throws Exception {
        setup();
        for (long id : new long[]{1,2}) {
            sync.save(id,field(original,"label","mine"),false);
            src.live.put(id,field(original,"label","office"));
            src.pull(sync,id);
            src.loseReply = true;
            assertEquals(1,sync.send());
            if (id == 1) src.live.put(101L,field(original,"label","later"));
            else src.delete(102L);
            src.pull(sync,100L+id);
            assertEquals(0,sync.send());
        }
        assertEquals(Arrays.asList(COPY,COPY),src.actions);
        assertEquals("later",label(sync.confirmed().get(101L)));
        assertFalse(sync.confirmed().containsKey(102L));
        stable();
    }

    @Test public void cancelledCreationAfterRejectionDoesNotBlockOtherEdits() throws Exception {
        setup();
        long id = 10000005;
        sync.save(id,original,true);
        src.onSend = () -> {
            try { sync.save(id,null,false); }
            catch (Exception ex) { throw new AssertionError(ex); }
        };
        src.stale = true;
        assertEquals(0,sync.send());
        src.onSend = null;
        src.stale = false;
        sync.save(2,field(original,"label","other"),false);
        assertEquals(0,sync.send());
        assertEquals(Collections.singletonList(UPDATE),src.actions);
        stable();
    }

    @Test public void mergesIndependentFieldsAndKeepsNull() throws Exception {
        setup();
        sync.save(1,field(original,"label","mine"),false);
        src.live.put(1L,field(original,"descript",JSONObject.NULL));
        src.pull(sync,1L);
        assertEquals(0,sync.send());
        assertEquals(Collections.singletonList(UPDATE),src.actions);
        assertEquals("mine",label(src.live.get(1L)));
        assertTrue(new JSONObject(src.live.get(1L)).getJSONObject("fields").isNull("descript"));
        stable();
    }

    @Test public void conflictingEditsKeepOriginalAndOneCopyAfterLostReply() throws Exception {
        setup();
        String draft = field(original,"label","mobile");
        sync.save(1,draft,false);
        src.live.put(1L,field(original,"label","office"));
        src.pull(sync,1L);
        src.loseReply = true;
        assertEquals(1,sync.send());
        assertEquals(1,count());
        assertEquals(0,FeatureChanges.getChangeCount(src.db,layer.getChangeTableName()));
        sync = new FieldConflictSync(app,layer,src);
        src.pull(sync,101L);
        assertEquals(0,sync.send());
        assertEquals(Collections.singletonList(COPY),src.actions);
        assertEquals("office",label(src.live.get(1L)));
        assertEquals(draft,src.live.get(101L));
        stable();
    }

    @Test public void cascadeAndInvalidMergedFormBecomeCopies() throws Exception {
        setup();
        sync.save(1,field(original,"typeobj","pine-B"),false);
        src.live.put(1L,field(field(original,"classobj","fir"),"typeobj","fir-A"));
        sync.save(2,field(original,"label","restricted"),false);
        src.live.put(2L,field(original,"descript","incompatible"));
        src.pull(sync,1L,2L);
        assertEquals(0,sync.send());
        assertEquals(Arrays.asList(COPY,COPY),src.actions);
        assertEquals(4,src.live.size());
        stable();
    }

    @Test public void deleteAgainstEditBothOrdersAndBothDeleted() throws Exception {
        setup();
        String draft = field(original,"label","survives");
        sync.save(1,draft,false);
        sync.save(2,null,false);
        src.delete(1L);
        src.live.put(2L,draft);
        src.pull(sync,1L,2L);
        assertEquals(0,sync.send());
        assertEquals(Collections.singletonList(RESTORE),src.actions);
        assertFalse(src.live.containsKey(1L));
        assertEquals(draft,src.live.get(101L));
        assertEquals(draft,src.live.get(2L));
        sync.save(2,null,false);
        src.delete(2L);
        src.pull(sync,2L);
        assertEquals(0,sync.send());
        assertEquals(1,src.actions.size());
        sync.save(101,null,false);
        assertEquals(0,sync.send());
        assertEquals(DELETE,src.actions.get(1));
        assertTrue(src.live.isEmpty());
        stable();
    }

    @Test public void disabledDefersOnlyConflictsAndReenableIsAutomatic() throws Exception {
        setup();
        assertTrue(prefs.edit().putBoolean(KEY,false).commit());
        sync.save(1,field(original,"label","edit"),false);
        sync.save(2,field(original,"descript","independent"),false);
        src.live.put(1L,field(original,"label","other"));
        src.pull(sync,1L);
        assertEquals(11,sync.position());
        assertEquals(1,sync.send());
        assertEquals(Collections.singletonList(UPDATE),src.actions);
        assertTrue(prefs.edit().putBoolean(KEY,true).commit());
        assertEquals(0,sync.send());
        assertEquals(COPY,src.actions.get(1));
        stable();
    }

    @Test public void photoConflictAndRestoreRetainExactBytes() throws Exception {
        setup();
        byte[] mine = {1,0,3,4}, theirs = {1,0,3,5};
        String local = photo(original,"photo.jpg",mine);
        sync.save(1,local,false);
        sync.save(2,local,false);
        src.live.put(1L,photo(original,"photo.jpg",theirs));
        src.delete(2L);
        src.pull(sync,1L,2L);
        assertEquals(0,sync.send());
        assertEquals(Arrays.asList(COPY,RESTORE),src.actions);
        assertArrayEquals(mine,src.uploaded.get("101/photo.jpg"));
        assertArrayEquals(mine,src.uploaded.get("102/photo.jpg"));
        assertArrayEquals(theirs,Files.readAllBytes(src.file(Sync02EditableSource.digest(theirs)).toPath()));
        stable();
    }

    @Test public void creationLostReplyAndLaterEditFollowNewId() throws Exception {
        setup();
        long localId = 10000005;
        sync.save(localId,original,true);
        src.loseReply = true;
        assertEquals(1,sync.send());
        sync.save(localId,field(original,"label","newer"),false);
        assertEquals(1,sync.send());
        assertEquals(0,sync.send());
        assertEquals(Arrays.asList(CREATE,UPDATE),src.actions);
        assertEquals("newer",label(src.live.get(101L)));
        assertFalse(src.live.containsKey(localId));
        stable();
    }

    private void competingMovement(String start,int type,String mine,String theirs) throws Exception {
        setup(start,type,false,false);
        String local = new JSONObject(original).put("geom",mine).toString();
        sync.save(1,local,false);
        src.live.put(1L,new JSONObject(original).put("geom",theirs).toString());
        src.pull(sync,1L);
        assertEquals(0,sync.send());
        assertEquals(Collections.singletonList(COPY),src.actions);
        assertEquals(local,src.live.get(101L));
        stable();
    }

    @Test public void pointMovesAndIndex() throws Exception {
        competingMovement(POINT,GeoConstants.GTPoint,"POINT (41 20)","POINT (12 20)");
        assertTrue(layer.queryForNativeRender(new GeoEnvelope(40,42,19,21)).contains(101L));
        assertTrue(layer.queryForNativeRender(new GeoEnvelope(11,13,19,21)).contains(1L));
    }
    @Test public void lineMoves() throws Exception {
        competingMovement(LINE,GeoConstants.GTLineString,LINE.replace("4 5","4 6"),LINE.replace("4 5","4 7"));
    }
    @Test public void multipartPolygonKeepsHoleAndOtherIsland() throws Exception {
        competingMovement(POLY,GeoConstants.GTMultiPolygon,POLY.replace("40 40","41 40"),POLY.replace("2 5","2 6"));
    }

    @Test public void sameMovementDifferentWktAndOwnEchoDoNotCreateCopy() throws Exception {
        setup();
        sync.save(1,new JSONObject(original).put("geom","POINT (11 20)").toString(),false);
        src.live.put(1L,new JSONObject(original).put("geom","POINT (11.0 20.0)").toString());
        src.pull(sync,1L);
        assertEquals(0,sync.send());
        assertTrue(src.actions.isEmpty());
        stable();
    }

    @Test public void staleWriteIsReplannedAndUnavailableObjectDoesNotBlockOthers() throws Exception {
        setup();
        sync.save(1,field(original,"label","mine"),false);
        src.stale = true;
        assertEquals(1,sync.send());
        src.stale = false;
        src.live.put(1L,field(original,"label","changed again"));
        src.pull(sync,1L);
        sync.save(2,field(original,"label","independent"),false);
        src.failedId = 1;
        assertEquals(1,sync.send());
        assertEquals("independent",label(src.live.get(2L)));
        src.failedId = -1;
        assertEquals(0,sync.send());
        assertEquals(Arrays.asList(UPDATE,COPY),src.actions);
        stable();
    }

    private interface Checked { void run() throws Exception; }
    private static void rejected(Checked action) throws Exception {
        try { action.run(); fail("Expected rejection"); }
        catch (IOException expected) { /* rollback required */ }
    }

    @Test public void incompleteWindowAndRevocationCannotRestore() throws Exception {
        setup();
        sync.save(1,field(original,"label","pending"),false);
        src.live.remove(1L);
        rejected(() -> src.pull(sync));
        rejected(() -> src.pull(sync,1L));
        assertEquals(10,sync.position());
        src.generation = "changed";
        rejected(() -> sync.send());
        src.generation = "generation-A";
        src.access = false;
        rejected(() -> sync.send());
        rejected(() -> sync.confirmed());
        assertFalse(layer.isVisible());
        assertEquals(1,count());
        assertTrue(src.actions.isEmpty());
    }

    @Test public void interruptedWriteAndRefreshResumeAtCommit() throws Exception {
        setup();
        src.live.put(1L,field(original,"label","new"));
        src.interruptWrite = true;
        rejected(() -> src.pull(sync,1L));
        assertEquals(10,sync.position());
        assertEquals("old",label(sync.confirmed().get(1L)));
        src.interruptWrite = false;
        src.interruptRefresh = true;
        rejected(() -> src.pull(sync,1L));
        assertEquals(11,sync.position());
        src.interruptRefresh = false;
        sync = new FieldConflictSync(app,layer,src);
        sync.refresh();
        stable();
    }

    private static void stop(String edge) {
        Bundle marker = new Bundle();
        marker.putString("sync02Boundary",edge);
        InstrumentationRegistry.getInstrumentation().sendStatus(2,marker);
        android.os.Process.killProcess(android.os.Process.myPid());
        throw new AssertionError("Process survived");
    }

    @Test public void restartWithPendingPhoto() throws Exception {
        String phase = InstrumentationRegistry.getArguments().getString("sync02Phase","normal");
        boolean reopen = phase.startsWith("verify-");
        setup(POINT,GeoConstants.GTPoint,true,reopen);
        byte[] photo = {77,23,51,1};
        if (!reopen) sync.save(1,photo(field(original,"label","draft"),"local.jpg",photo),false);
        src.live.put(1L,field(original,"label","office"));
        src.live.put(2L,field(original,"label","second"));
        if ("stop-before".equals(phase)) src.onPublish = () -> stop("before");
        if ("stop-after".equals(phase)) src.onRefresh = () -> stop("after");
        if (reopen) {
            boolean committed = phase.equals("verify-after");
            assertEquals(committed ? 11 : 10,sync.position());
            assertEquals(committed ? "second" : "old",DatabaseUtils.stringForQuery(src.db,
                    "SELECT label FROM " + src.table + " WHERE _id=2",null));
            assertEquals(1,count());
            sync.refresh();
        }
        if (sync.position() == 10) src.pull(sync,1L,2L);
        assertEquals(0,sync.send());
        assertEquals(Collections.singletonList(COPY),src.actions);
        assertArrayEquals(photo,src.uploaded.get("101/local.jpg"));
        stable();
    }
}
