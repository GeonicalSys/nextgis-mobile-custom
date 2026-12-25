package com.nextgis.mobile.reliability;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.nextgis.maplib.datasource.*;
import com.nextgis.maplib.map.VectorLayerRenderCache;
import com.nextgis.maplib.util.*;
import com.nextgis.maplibui.GISApplication;
import com.nextgis.maplibui.mapui.NGWVectorLayerUI;
import com.nextgis.mobile.util.FieldConflictPolicy;
import com.nextgis.mobile.util.FieldConflictSync;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.*;

import static org.junit.Assert.*;

/** Authorized resource simulation, independent from the working table. Never contacts a tenant. */
final class Sync02EditableSource implements FieldConflictSync.Port {
    static final String[] FIELDS = {"district","typeobj","classobj","descript","label","checkattach"};
    final Map<Long,String> live = new TreeMap<>();
    final Map<String,FieldConflictSync.Receipt> tickets = new HashMap<>();
    final Map<String,byte[]> uploaded = new HashMap<>();
    final List<FieldConflictPolicy.Kind> actions = new ArrayList<>();
    final GISApplication app;
    final NGWVectorLayerUI layer;
    final SQLiteDatabase db;
    final String table;
    boolean access = true, loseReply, interruptWrite, interruptRefresh, stale;
    final Set<Long> deletions = new HashSet<>();
    long verifiedUpper = -1;
    long revision;
    long failedId = -1;
    long next = 101;
    int controls;
    Runnable onPublish, onRefresh, onSend;
    String generation = "generation-A";

    Sync02EditableSource(GISApplication app, NGWVectorLayerUI layer) {
        this.app = app;
        this.layer = layer;
        db = DatabaseContext.getDatabaseForLayer(layer, false);
        table = layer.getPath().getName();
        db.execSQL("CREATE TABLE IF NOT EXISTS sync02_test_files(layer TEXT,fid INTEGER,files TEXT,PRIMARY KEY(layer,fid))");
    }

    @Override public String scope() {
        return generation + "/" + layer.getAccountName() + "/" + layer.getRemoteId() + "/project/A/" + table;
    }

    @Override public boolean allowed() {
        if (!access) layer.setVisible(false);
        return access;
    }

    void delete(long id) {
        assertNotNull(live.remove(id));
        deletions.add(id);
    }

    @Override public boolean deleted(long id, long upper) {
        return upper == verifiedUpper && deletions.contains(id) && !live.containsKey(id);
    }

    static String digest(byte[] bytes) throws Exception {
        StringBuilder hex = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes))
            hex.append(String.format(Locale.ROOT, "%02x", b & 255));
        return hex.toString();
    }

    File file(String hash) { return new File(layer.getPath(), "pinned-" + hash); }

    String pin(byte[] bytes) throws Exception {
        String hash = digest(bytes);
        Files.write(file(hash).toPath(), bytes);
        return hash;
    }

    @Override public boolean valid(String body) throws Exception {
        JSONObject row = new JSONObject(body), f = row.getJSONObject("fields");
        if (f.length() != FIELDS.length || !"A".equals(f.get("district"))) return false;
        for (String name : FIELDS) if (!f.has(name)) return false;
        if (!f.getString("typeobj").startsWith(f.getString("classobj") + "-")) return false;
        if ("restricted".equals(f.optString("label")) && "incompatible".equals(f.optString("descript")))
            return false;
        GeoGeometry g = GeoGeometryFactory.fromWKT(row.getString("geom"), GeoConstants.CRS_WEB_MERCATOR);
        if (!NgwFeatureGeometryValidator.isValid(g) || g.getType() != layer.getGeometryType()) return false;
        JSONObject files = row.getJSONObject("files");
        for (Iterator<String> it = files.keys(); it.hasNext();) {
            String hash = files.getString(it.next());
            if (!hash.matches("[a-f0-9]{64}") || !file(hash).isFile()
                    || !hash.equals(digest(Files.readAllBytes(file(hash).toPath())))) return false;
        }
        return true;
    }

    @Override public void publish(long id, String body) throws Exception {
        assertTrue(db.inTransaction());
        String[] args = {Long.toString(id)};
        db.delete(table, "_id=?", args);
        db.delete("sync02_test_files","layer=? AND fid=?",new String[]{table,args[0]});
        if (body != null) {
            assertTrue(valid(body));
            JSONObject row = new JSONObject(body), f = row.getJSONObject("fields");
            ContentValues values = new ContentValues();
            values.put("_id",id);
            for (String name : FIELDS) {
                if (f.isNull(name)) values.putNull(name);
                else values.put(name, f.getString(name));
            }
            values.put(Constants.FIELD_GEOM, GeoGeometryFactory.fromWKT(row.getString("geom"),
                    GeoConstants.CRS_WEB_MERCATOR).toBlob());
            db.insertOrThrow(table,null,values);
            db.execSQL("INSERT INTO sync02_test_files VALUES(?,?,?)",
                    new Object[]{table,id,row.getJSONObject("files").toString()});
        }
        if (onPublish != null) onPublish.run();
        if (interruptWrite) throw new IOException("synthetic disk failure");
    }

    @Override public void refresh() throws Exception {
        assertFalse(db.inTransaction());
        if (onRefresh != null) onRefresh.run();
        if (interruptRefresh) throw new IOException("synthetic interruption after commit");
        layer.rebuildCache(null);
        VectorLayerRenderCache.invalidateOnDataChange(layer);
        app.reloadLayerByID(layer.getId());
    }

    @Override public FieldConflictSync.Receipt submit(String owner, String ticket, long position, long id,
            FieldConflictPolicy.Kind kind, String expected, String body) throws Exception {
        assertFalse(db.inTransaction());
        assertTrue(access);
        assertEquals(scope(),owner);
        if (tickets.containsKey(ticket)) return tickets.get(ticket);
        if (failedId == id) throw new IOException("offline");
        if (onSend != null) onSend.run();
        if (stale || !Objects.equals(expected,live.get(id))) return null;
        long target = id;
        switch (kind) {
            case RESTORE: case CREATE: case COPY:
                while (live.containsKey(next)) next++;
                target = next++;
                break;
            case UPDATE: case DELETE: assertTrue(live.containsKey(id)); break;
            default: throw new AssertionError(kind);
        }
        if (body == null) delete(target);
        else {
            assertTrue(valid(body));
            JSONObject files = new JSONObject(body).getJSONObject("files");
            for (Iterator<String> it = files.keys(); it.hasNext();) {
                String key = it.next();
                uploaded.put(target + "/" + key, Files.readAllBytes(file(files.getString(key)).toPath()));
            }
            live.put(target,body);
        }
        actions.add(kind);
        revision = Math.max(revision, position) + 1;
        FieldConflictSync.Receipt receipt = new FieldConflictSync.Receipt(owner,ticket,target,body,revision);
        tickets.put(ticket,receipt);
        if (loseReply) {
            loseReply = false;
            throw new IOException("committed before connection loss");
        }
        return receipt;
    }

    Map<Long,String> full() {
        controls++;
        return new TreeMap<>(live);
    }

    void pull(FieldConflictSync sync, Long... changed) throws Exception {
        Map<Long,String> delta = new TreeMap<>();
        for (long id : changed) delta.put(id,live.get(id));
        long low = sync.position();
        verifiedUpper = low < 0 ? 10 : Math.max(revision,low) + 1;
        sync.apply(scope(), low, verifiedUpper, delta, full());
    }

    void verify(FieldConflictSync sync) throws Exception {
        Map<Long,String> control = full();
        assertEquals(control,sync.confirmed());
        Set<Long> ids = new TreeSet<>();
        try (Cursor c = db.query(table,null,null,null,null,null,null)) {
            while (c.moveToNext()) {
                long id = c.getLong(c.getColumnIndexOrThrow("_id"));
                assertTrue(ids.add(id));
                JSONObject row = new JSONObject(control.get(id));
                for (String name : FIELDS)
                    assertEquals(row.getJSONObject("fields").isNull(name) ? null : row.getJSONObject("fields").getString(name),
                            c.getString(c.getColumnIndexOrThrow(name)));
                GeoGeometry actual = GeoGeometryFactory.fromBlob(c.getBlob(c.getColumnIndexOrThrow(Constants.FIELD_GEOM)));
                assertTrue(NgwFeatureData.sameSubmittedData(new JSONObject().put("geom", row.getString("geom")),
                        new JSONObject().put("geom", actual.toWKT(true))));
                try (Cursor files = db.rawQuery("SELECT files FROM sync02_test_files WHERE layer=? AND fid=?",
                        new String[]{table,Long.toString(id)})) {
                    assertTrue(files.moveToFirst());
                    assertEquals(row.getJSONObject("files").toString(), files.getString(0));
                }
            }
        }
        assertEquals(control.keySet(),ids);
        assertEquals(0,FeatureChanges.getEntriesCount(db,layer.getChangeTableName()));
    }
}
