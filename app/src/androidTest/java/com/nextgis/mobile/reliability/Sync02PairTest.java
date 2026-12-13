package com.nextgis.mobile.reliability;

import android.content.ContentValues;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.nextgis.maplib.datasource.*;
import com.nextgis.maplib.map.MapContentProviderHelper;
import com.nextgis.maplib.util.*;
import com.nextgis.maplibui.GISApplication;
import com.nextgis.maplibui.mapui.NGWVectorLayerUI;
import org.junit.*;
import org.junit.runner.RunWith;
import java.io.File;
import java.io.InterruptedIOException;
import java.nio.file.Files;
import java.util.*;
import static com.nextgis.mobile.reliability.Sync02Receiver.*;
import static com.nextgis.mobile.reliability.Sync02Source.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class Sync02PairTest {
    private GISApplication app;
    private MapContentProviderHelper map;
    private SQLiteDatabase db;
    private NGWVectorLayerUI cuts, points;
    private Sync02Source source;
    private Sync02Receiver reader;
    private String suffix;

    @Before public void isolate() {
        app = (GISApplication)InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();
        assertEquals("com.nextgis.mobile.verification.debug", app.getPackageName());
        assertTrue(Arrays.asList("ranchu", "goldfish").contains(android.os.Build.HARDWARE));
        map = (MapContentProviderHelper)app.getMap();
        suffix = UUID.randomUUID().toString().replace("-", "");
    }

    private NGWVectorLayerUI create(int id, boolean reopen) throws Exception {
        String name = (id == CUT ? "sync02_cut_" : "sync02_vertex_") + suffix;
        File file = new File(map.getPath(), name);
        NGWVectorLayerUI v = (NGWVectorLayerUI)map.getLayerByPathName(name);
        if (reopen && v != null) return v;
        assertNull(v);
        v = new NGWVectorLayerUI(app, file);
        if (reopen) {
            assertTrue(v.load());
            map.addLayer(v);
            return v;
        }
        map.addLayer(v);
        v.setName(name);
        List<Field> fields = new ArrayList<>();
        for (int i = 0; i < width(id); i++)
            fields.add(new Field(i == 2 ? GeoConstants.FTReal : GeoConstants.FTString, field(i), field(i)));
        v.beginBulkImport();
        v.create(id == CUT ? GeoConstants.GTPolygon : GeoConstants.GTPoint, fields);
        v.endBulkImport();
        v.setRemoteId(id);
        v.setAccountName(ACCOUNT);
        v.setSyncType(Constants.SYNC_DATA);
        v.setSyncDirection(2);
        v.setCollectorEditable(false);
        v.setVisible(true);
        assertTrue(v.save());
        return v;
    }

    private void setup(String district, boolean reopen) throws Exception {
        source = new Sync02Source(district);
        cuts = create(CUT, reopen);
        points = create(POINT, reopen);
        db = DatabaseContext.getDatabaseForLayer(cuts, false);
        assertTrue(map.save());
        bind();
        if (!reopen) {
            assertEquals(Result.BOOTSTRAP, reader.run());
            assertEquals(2, reader.controlGets);
            assertEquals(0, reader.selectiveGets);
        }
        source.confirm();
    }

    private void bind() throws Exception {
        reader = new Sync02Receiver(app, cuts, points, source, source.scope(), source.district);
    }

    @After public void cleanup() throws Exception {
        if (source == null) return;
        source.close();
        if (cuts != null) assertTrue(cuts.delete(false));
        if (points != null) assertTrue(points.delete(false));
        assertTrue(map.save());
    }

    private String value(NGWVectorLayerUI v, long id, String column) {
        return DatabaseUtils.stringForQuery(db, "SELECT " + column + " FROM " + v.getPath().getName()
                + " WHERE " + Constants.FIELD_ID + "=?", new String[]{String.valueOf(id)});
    }

    private void next(int expected, long... repeated) throws Exception {
        source.prepare(reader.state().position, repeated);
        assertEquals(Result.MATCH, reader.run());
        assertEquals(source.high, reader.state().position);
        assertEquals(expected, reader.received);
        assertEquals(2, reader.controlGets);
        assertFalse(reader.state().dirty);
        source.confirm();
    }

    private void reject(Result expected) throws Exception {
        State before = reader.state();
        assertEquals(source.fault, expected, reader.run());
        assertEquals(before.position, reader.state().position);
        assertEquals(before.seal, reader.state().seal);
    }

    private void metric(String kind) {
        Bundle b = new Bundle();
        b.putString("sync02", kind + "," + reader.received + "," + reader.selectiveGets + ","
                + reader.selectiveBytes + "," + reader.selectiveNs + "," + reader.controlGets + ","
                + reader.controlBytes + "," + reader.controlNs + "," + reader.maxIds + "," + reader.maxBytes);
        android.util.Log.i("Sync02Sample", b.getString("sync02"));
    }

    @Test public void oneObjectAndMapMoveThenJoinChanges() throws Exception {
        setup(A, false);
        assertEquals(2, points.query(null).size());
        source.details.get("vertex-" + ONE).length = 99.125;
        next(1, ONE, ONE);
        assertEquals(1, reader.selectiveGets);
        assertEquals("99.125", value(points, ONE, "measure"));
        metric("length");
        assertTrue(points.query(new GeoEnvelope(9, 11, 9, 11)).contains(ONE));
        source.vertices.get(ONE).x = 45;
        next(1);
        assertFalse(points.query(new GeoEnvelope(9, 11, 9, 11)).contains(ONE));
        assertTrue(points.queryForNativeRender(new GeoEnvelope(44, 46, 9, 11)).contains(ONE));
        assertEquals(45, ((GeoPoint)points.getGeometryForId(ONE, db)).getX(), 0);
        source.vertices.get(ONE).parent = "parent-2";
        next(1);
        assertEquals("parent-2", value(points, ONE, "id_"));
        source.vertices.get(ONE).vertex = "vertex-" + TWO;
        source.vertices.get(TWO).vertex = "vertex-" + ONE;
        next(2);
        assertEquals("99.125", value(points, TWO, "measure"));
        source.details.get("vertex-" + ONE).part = "строка";
        next(0);
        assertFalse(points.query(null).contains(TWO));
        source.details.get("vertex-" + ONE).part = "полигон";
        next(1);
        source.cuts.get(12L).parent = "new-parent";
        source.vertices.get(ONE).parent = "new-parent";
        source.vertices.get(TWO).parent = "new-parent";
        next(3);
        assertEquals("new-parent", value(points, ONE, "id_"));
        Cut old = source.cuts.remove(12L);
        next(0);
        assertTrue(points.query(null).isEmpty());
        source.cuts.put(12L, old);
        next(3);
    }

    @Test public void sameCountSharedMembershipAndForeignOnly() throws Exception {
        setup(A, false);
        source.cuts.get(11L).district = A + "_other";
        source.cuts.get(13L).district = A;
        next(2);
        assertEquals(2, points.query(null).size());
        assertFalse(points.query(null).contains(ONE));
        assertTrue(points.query(null).contains(TWO + 1));
        source.cuts.get(12L).district = B;
        next(0);
        assertFalse(points.query(null).contains(TWO));
        long low = reader.state().position;
        source.vertices.get(TWO).x = 70;
        next(0);
        assertEquals(0, reader.selectiveGets);
        assertTrue(reader.state().position > low);
        metric("foreign");
        source.cuts.get(13L).district = null;
        next(0);
        assertTrue(cuts.query(null).isEmpty());
        source.cuts.get(13L).district = "";
        next(0);
        assertTrue(cuts.query(null).isEmpty());
    }

    @Test public void sharedObjectRemainsInOtherProject() throws Exception {
        setup(B, false);
        source.cuts.get(12L).district = B;
        next(2);
        assertTrue(points.query(null).contains(TWO));
        assertEquals(B, value(points, TWO, "district"));
    }

    @Test public void pagesEndSealReplayAndRollback() throws Exception {
        setup(A, false);
        long low = reader.state().position;
        source.cuts.get(11L).district = B;
        source.vertices.get(TWO).x = 81;
        source.pageSize = 1;
        source.prepare(low);
        List<Page> good = new ArrayList<>(source.pages);
        assertEquals(4, good.size());
        for (int i = 0; i < good.size(); i++) {
            source.pages = new ArrayList<>(good);
            source.pages.remove(i);
            reject(Result.REJECT);
        }
        source.pages = new ArrayList<>(good);
        source.pages.add(1, good.get(0));
        reject(Result.REJECT);
        source.pages = new ArrayList<>(good);
        Collections.swap(source.pages, 0, 1);
        reject(Result.REJECT);
        source.pages = good;
        source.fault = "page";
        reject(Result.REJECT);
        source.fault = "";
        Page end = good.get(3);
        end.count++;
        reject(Result.REJECT);
        end.count--;
        end.seal = "wrong";
        reject(Result.REJECT);
        source.prepare(low);
        for (String stop : Arrays.asList("page", "between", "before")) {
            reader.checkpoint = stage -> { if (stage.equals(stop)) throw new InterruptedIOException(); };
            reject(Result.REJECT);
            assertEquals(A, value(cuts, 11L, "district"));
            assertEquals(2, points.query(null).size());
        }
        reader.checkpoint = stage -> {};
        assertEquals(Result.MATCH, reader.run());
        assertFalse(points.query(null).contains(ONE));
        reject(Result.REJECT);
        source.confirm();
        source.prepare(reader.state().position);
        source.pages.clear();
        reject(Result.REJECT);
    }

    @Test public void wrongWindowKeysOrScopeCannotAcknowledge() throws Exception {
        setup(A, false);
        long low = reader.state().position;
        source.vertices.get(ONE).x = 31;
        source.prepare(low);
        Window w = source.header;
        for (int i = 0; i < 4; i++) {
            source.header = new Window(i == 0 ? 2 : VERSION, i == 1 ? "offset" : ORDER,
                    i == 2 ? "another-project" : w.scope, i == 3 ? low - 1 : low,
                    w.high, w.floor, true, w.projection);
            reject(Result.REJECT);
            assertEquals(0, reader.selectiveGets);
        }
        source.header = w;
        // Seal even the invalid example correctly, so only the semantic checks reject it.
        for (Event e : Arrays.asList(new Event(low, 1, 1886, ONE, null),
                new Event(w.high, 1, POINT, ONE, null), new Event(low, 1, POINT, 44, null))) {
            Page page = new Page(w.token(), "");
            page.events.add(e);
            Page end = new Page(w.token(), e.position());
            end.count = 1;
            end.seal = hash(w.token() + "\n" + e.encode());
            source.pages = Arrays.asList(page, end);
            reject(Result.REJECT);
        }
        assertEquals(10, ((GeoPoint)points.getGeometryForId(ONE, db)).getX(), 0);
    }

    @Test public void badHttpAndUnstableProjection() throws Exception {
        setup("", false);
        source.vertices.get(ONE).x = 70;
        source.vertices.get(TWO).x = 80;
        source.prepare(reader.state().position);
        for (String failure : Arrays.asList("ignored", "duplicate", "missing", "field", "absent",
                "geometry", "206", "disconnect", "shortControl")) {
            source.fault = failure;
            reject(Result.REJECT);
        }
        source.fault = "";
        reader.checkpoint = phase -> { if ("control".equals(phase)) source.high += 2; };
        reject(Result.REJECT);
        reader.checkpoint = phase -> {};
        next(2);
        source.cuts.get(11L).stamp = "only-sync-at";
        source.fault = "missedStamp";
        source.prepare(reader.state().position);
        assertEquals(Result.FULL, reader.run());
        assertEquals("only-sync-at", value(cuts, 11L, "attribute_stamp"));
        assertEquals(2, reader.controlGets);
    }

    @Test public void unknownHistoryOrNewScopeNeverUsesOldPosition() throws Exception {
        setup("", false);
        source.floor = reader.state().position + 1;
        source.prepare(reader.state().position);
        assertEquals(Result.FULL, reader.run());
        source.covered = false;
        source.prepare(reader.state().position);
        assertEquals(Result.FULL, reader.run());
        source.covered = true;
        for (int i = 0; i < 4; i++) {
            if (i == 0) source.generation = "restore-same-oid";
            if (i == 1) source.rights = "changed-policy";
            if (i == 2) source.year++;
            if (i == 3) source.schema = "reverified";
            source.prepare(0);
            reject(Result.REJECT);
            bind();
            assertEquals(Result.FULL, reader.run());
            assertEquals(0, reader.selectiveGets);
            assertEquals(2, reader.controlGets);
        }
        points.setSyncType(Constants.SYNC_NONE);
        reject(Result.INELIGIBLE);
        points.setSyncType(Constants.SYNC_DATA);
        points.setSyncDirection(3);
        reject(Result.INELIGIBLE);
        points.setSyncDirection(2);
        points.setRemoteId(1886);
        reject(Result.INELIGIBLE);
        points.setRemoteId(POINT);
        points.setAccountName("other");
        reject(Result.INELIGIBLE);
    }

    @Test public void deniedAccessHidesBothWithoutDeleting() throws Exception {
        setup(A, false);
        source.cuts.get(11L).district = B;
        source.vertices.get(TWO).x = 38;
        source.prepare(reader.state().position);
        for (String status : Arrays.asList("401", "403")) {
            cuts.setVisible(true);
            points.setVisible(true);
            source.fault = status;
            reject(Result.DENIED);
            assertFalse(points.isVisible());
            assertFalse(cuts.isVisible());
            assertEquals("parent-1", value(points, ONE, "id_"));
        }
        source.fault = "";
        reader.checkpoint = phase -> { if (phase.equals("before")) source.access = false; };
        reject(Result.DENIED);
        assertEquals(A, value(cuts, 11L, "district"));
    }

    @Test public void concurrentOutboxDraftAndLocalFileArePreserved() throws Exception {
        setup(A, false);
        source.cuts.get(11L).district = B;
        source.prepare(reader.state().position);
        reader.checkpoint = phase -> {
            if ("control".equals(phase)) {
                ContentValues row = new ContentValues();
                row.put(Constants.FIELD_FEATURE_ID, ONE);
                row.put(Constants.FIELD_OPERATION, Constants.CHANGE_OPERATION_CHANGED);
                row.put(Constants.FIELD_ATTACH_ID, -1);
                row.put(Constants.FIELD_ATTACH_OPERATION, 0);
                db.insertOrThrow(points.getChangeTableName(), null, row);
                db.execSQL("UPDATE " + points.getPath().getName() + " SET measure=7.875 WHERE "
                        + Constants.FIELD_ID + "=" + ONE);
            }
        };
        reject(Result.CONFLICT);
        assertEquals(1, DatabaseUtils.queryNumEntries(db, points.getChangeTableName()));
        assertEquals("7.875", value(points, ONE, "measure"));
        assertEquals(A, value(cuts, 11L, "district"));
        source.access = false;
        reject(Result.DENIED);
        assertFalse(points.isVisible());
        assertEquals("7.875", value(points, ONE, "measure"));
    }

    @Test public void aLocalFileWithoutAnOutboxEntryStopsThePair() throws Exception {
        setup(A, false);
        source.cuts.get(11L).district = B;
        source.prepare(reader.state().position);
        assertEquals(0, DatabaseUtils.queryNumEntries(db, points.getChangeTableName()));
        File dir = new File(points.getPath(), String.valueOf(ONE));
        assertTrue(dir.mkdirs());
        File file = new File(dir, "draft.bin");
        Files.write(file.toPath(), new byte[]{1, 2, 3});
        reject(Result.CONFLICT);
        assertArrayEquals(new byte[]{1, 2, 3}, Files.readAllBytes(file.toPath()));
    }

    @Test public void measureGroupsAgainstIndependentFullReads() throws Exception {
        setup("", false);
        for (int i = 0; i < 1000; i++) source.add(1000000000L + i, "parent-1", i + 100);
        next(1000);
        for (int count : new int[]{0, 1, 10, 100, 150, 151, 300, 1000}) {
            for (int i = 0; i < count; i++) source.vertices.get(1000000000L + i).x++;
            next(count);
            assertTrue(reader.maxBytes <= 2000 && reader.maxIds <= 150);
            if (count == 1000) assertTrue(reader.selectiveGets > 6);
            metric("sample");
        }
        source.padding = 1200;
        for (int i = 0; i < 100; i++) source.vertices.get(1000000000L + i).x++;
        next(100);
        assertTrue(reader.selectiveGets >= 2 && reader.maxIds < 150 && reader.maxBytes <= 2000);
        metric("padded");
    }

    @Test public void commitBoundaryAndReopen() throws Exception {
        String mode = InstrumentationRegistry.getArguments().getString("sync02Phase", "normal");
        suffix = "restart";
        boolean reopen = mode.startsWith("verify");
        setup(A, reopen);
        long low = source.high;
        source.cuts.get(11L).stamp = "new";
        source.vertices.get(ONE).x = 47;
        source.prepare(low);
        if (reopen) {
            boolean committed = mode.equals("verify-after");
            assertEquals(committed ? source.high : low, reader.state().position);
            assertEquals(committed ? "new" : "initial", value(cuts, 11L, "attribute_stamp"));
            assertEquals(committed ? 47 : 10, ((GeoPoint)points.getGeometryForId(ONE, db)).getX(), 0);
            assertEquals(committed, reader.state().dirty);
            if (committed) rejectReplayAfterRefresh();
            else assertEquals(Result.MATCH, reader.run());
        } else if (mode.equals("normal")) {
            reader.checkpoint = stage -> { if ("after".equals(stage)) throw new InterruptedIOException(); };
            assertEquals(Result.REFRESH_PENDING, reader.run());
            assertEquals(source.high, reader.state().position);
            assertTrue(reader.state().dirty);
            bind();
            rejectReplayAfterRefresh();
        } else {
            reader.checkpoint = stage -> {
                if (mode.equals("stop-" + stage) && ("before".equals(stage) || "after".equals(stage))) {
                    Bundle b = new Bundle();
                    b.putString("sync02Boundary", stage);
                    InstrumentationRegistry.getInstrumentation().sendStatus(2, b);
                    android.os.Process.killProcess(android.os.Process.myPid());
                    throw new AssertionError("Process survived");
                }
            };
            reader.run();
            fail("Missing stop checkpoint");
        }
        assertFalse(reader.state().dirty);
        assertTrue(points.queryForNativeRender(new GeoEnvelope(46, 48, 9, 11)).contains(ONE));
    }

    private void rejectReplayAfterRefresh() throws Exception {
        long pos = reader.state().position;
        assertEquals(Result.REJECT, reader.run());
        assertEquals(pos, reader.state().position);
    }
}
