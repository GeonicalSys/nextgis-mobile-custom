package com.nextgis.mobile.util;

import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;

import com.nextgis.maplib.map.NGWVectorLayer;
import com.nextgis.maplib.util.Constants;
import com.nextgis.maplib.util.DatabaseContext;
import com.nextgis.maplib.util.FeatureChanges;
import com.nextgis.maplib.util.FeatureSaveJournal;
import com.nextgis.maplib.util.NgwSyncIo;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import static com.nextgis.mobile.util.FieldConflictPolicy.*;

/**
 * Editable SYNC-02 receiver. Requires a verified versioned source, never a legacy feature GET.
 * Only the verification adapter currently supplies these guarantees. No server URL or credentials
 * are part of this API. The owning workspace serializes passes; edits can arrive during HTTP.
 */
public final class FieldConflictSync {
    public interface Port {
        /** Account, project, source generation, access, district, schema, layer and owning map. */
        String scope();
        /** Fresh authorization. Denial must also revoke map, gallery and card visibility. */
        boolean allowed();
        /** Local evidence for this exact window, not an inference from an absent feature. */
        boolean deleted(long id, long upper);
        /** Complete current schema, area, geometry, form rules and durable immutable files. */
        boolean valid(String body) throws Exception;
        /** Within the owning SQLite transaction. Null means remove the working row only. */
        void publish(long id, String body) throws Exception;
        /** Rebuild from committed storage. Must be safe to repeat after a process restart. */
        void refresh() throws Exception;
        /**
         * Must deduplicate by ticket before checking the precondition, compare the authoritative
         * source version atomically, and return a durable, verified readback including files.
         * Null ONLY on authoritative rejection without a write (stale version).
         * An unknown outcome throws IOException; the identical ticket will be replayed.
         */
        Receipt submit(String scope, String ticket, long position, long id, Kind kind,
                       String expected, String body) throws Exception;
    }

    public static final class Receipt {
        public final String ticket, scope, body;
        public final long id;
        /** Durable write position in the same ordering as the incoming windows. */
        public final long appliedAt;
        public Receipt(String scope, String ticket, long id, String body, long appliedAt) {
            this.scope = scope;
            this.ticket = ticket;
            this.id = id;
            this.body = body;
            this.appliedAt = appliedAt;
        }
    }

    private static final String STATE = "lisa_field_position_v1";
    private static final String ROWS = "lisa_field_server_v1";
    private static final String EDITS = "lisa_field_edits_v1";
    private final NGWVectorLayer layer;
    private final SQLiteDatabase db;
    private final String scope, name, changes;
    private final Port port;
    private final Context context;

    public FieldConflictSync(Context context, NGWVectorLayer layer, Port port) throws IOException {
        this.context = context;
        this.layer = layer;
        this.port = port;
        scope = port.scope();
        db = DatabaseContext.getDatabaseForLayer(layer, false);
        name = layer.getPath().getName();
        changes = layer.getChangeTableName();
        check();
        db.execSQL("CREATE TABLE IF NOT EXISTS " + STATE +
                "(layer TEXT PRIMARY KEY,scope TEXT NOT NULL UNIQUE,pos INTEGER NOT NULL,dirty INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS " + ROWS +
                "(scope TEXT,fid INTEGER,body TEXT NOT NULL,PRIMARY KEY(scope,fid))");
        db.execSQL("CREATE TABLE IF NOT EXISTS " + EDITS +
                "(scope TEXT,fid INTEGER,base TEXT,draft TEXT,queued INTEGER NOT NULL,op TEXT NOT NULL," +
                "ticket TEXT,kind TEXT,expected TEXT,payload TEXT,at_pos INTEGER,newer INTEGER DEFAULT 0,latest TEXT,PRIMARY KEY(scope,fid))");
    }

    private void check() throws IOException {
        NgwSyncIo.checkInterrupted();
        if (scope == null || scope.isEmpty() || !scope.equals(port.scope()) || !port.allowed()
                || layer.getSyncDirection() != 3 || !layer.isCollectorEditable() || layer.isRemoteReadOnly()
                || (layer.getSyncType() & Constants.SYNC_NONE) != 0
                || (layer.getSyncType() & Constants.SYNC_DATA) != Constants.SYNC_DATA
                || db != DatabaseContext.getDatabaseForLayer(layer, false))
            throw new IOException("Unverified editable layer");
    }

    private static void require(boolean value) throws IOException {
        if (!value) throw new IOException("Incomplete or changed editable snapshot");
    }

    private String[] key(long id) { return new String[]{scope, Long.toString(id)}; }

    public long position() throws IOException {
        check();
        try (Cursor c = db.rawQuery("SELECT scope,pos FROM " + STATE + " WHERE layer=?", new String[]{name})) {
            if (!c.moveToFirst()) return -1;
            require(scope.equals(c.getString(0)));
            return c.getLong(1);
        }
    }

    public Map<Long,String> confirmed() throws IOException {
        check();
        Map<Long,String> result = new TreeMap<>();
        try (Cursor c = db.rawQuery("SELECT fid,body FROM " + ROWS + " WHERE scope=?", new String[]{scope})) {
            while (c.moveToNext()) result.put(c.getLong(0), c.getString(1));
        }
        return result;
    }

    private String server(long id) {
        try (Cursor c = db.rawQuery("SELECT body FROM " + ROWS + " WHERE scope=? AND fid=?", key(id))) {
            return c.moveToFirst() ? c.getString(0) : null;
        }
    }

    private void server(long id, String body) {
        if (body == null) db.delete(ROWS, "scope=? AND fid=?", key(id));
        else db.execSQL("INSERT OR REPLACE INTO " + ROWS + " VALUES(?,?,?)", new Object[]{scope,id,body});
    }

    private static final class Edit {
        final long id, record, position;
        final boolean newer;
        final String latest;
        final String base, draft, op, ticket, expected, payload;
        final Kind kind;

        Edit(Cursor c) {
            id = c.getLong(0);
            base = c.getString(1);
            draft = c.getString(2);
            record = c.getLong(3);
            op = c.getString(4);
            ticket = c.getString(5);
            kind = c.isNull(6) ? null : Kind.valueOf(c.getString(6));
            expected = c.getString(7);
            payload = c.getString(8);
            position = c.getLong(9);
            newer = c.getInt(10) != 0;
            latest = c.getString(11);
        }
    }

    private Edit edit(long id) {
        try (Cursor c = db.rawQuery("SELECT fid,base,draft,queued,op,ticket,kind,expected,payload,at_pos,newer,latest FROM "
                + EDITS + " WHERE scope=? AND fid=?", key(id))) {
            return c.moveToFirst() ? new Edit(c) : null;
        }
    }

    private long queued(long id) {
        return DatabaseUtils.longForQuery(db, "SELECT COUNT(*) FROM \"" + changes.replace("\"", "\"\"")
                + "\" WHERE " + Constants.FIELD_FEATURE_ID + "=?", new String[]{Long.toString(id)});
    }

    private void dirty() {
        db.execSQL("UPDATE " + STATE + " SET dirty=1 WHERE scope=?", new Object[]{scope});
    }

    public void refresh() throws Exception {
        check();
        if (DatabaseUtils.longForQuery(db, "SELECT COUNT(*) FROM " + STATE +
                " WHERE scope=? AND dirty=1", new String[]{scope}) == 0) return;
        port.refresh();
        check();
        db.execSQL("UPDATE " + STATE + " SET dirty=0 WHERE scope=?", new Object[]{scope});
    }

    /**
     * Save through the managed layer's transaction. A frozen request is never overwritten.
     * Local file bodies must already be pinned, referenced by digest in the draft.
     */
    public void save(long id, String draft, boolean creation) throws Exception {
        db.beginTransaction();
        try {
            require(position() >= 0 && id > 0 && (draft == null || port.valid(draft)));
            Edit previous = edit(id);
            if (previous != null) {
                require(!creation && owns(previous));
                if (previous.ticket != null) {
                    db.execSQL("UPDATE " + EDITS + " SET newer=1,latest=? WHERE scope=? AND fid=?",
                            new Object[]{draft,scope,id});
                } else if (previous.base == null && draft == null) {
                    retire(previous);
                } else {
                    db.execSQL("UPDATE " + EDITS + " SET draft=? WHERE scope=? AND fid=?",
                            new Object[]{draft,scope,id});
                }
            } else {
                String base = server(id);
                require(queued(id) == 0 && creation == (base == null) && (!creation || draft != null));
                require(!FeatureSaveJournal.isUploadHeld(db, name, id));
                int type = creation ? Constants.CHANGE_OPERATION_NEW : draft == null
                        ? Constants.CHANGE_OPERATION_DELETE : Constants.CHANGE_OPERATION_CHANGED;
                // The ordinary sender must never race a version-checked write.
                long row = FeatureChanges.add(db, changes, id, type | Constants.CHANGE_OPERATION_NOT_SYNC);
                String op = FeatureChanges.operationId(db, changes, row);
                db.execSQL("INSERT INTO " + EDITS + "(scope,fid,base,draft,queued,op) VALUES(?,?,?,?,?,?)",
                        new Object[]{scope,id,base,draft,row,op});
            }
            port.publish(id, draft);
            dirty();
            check();
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
        refresh();
    }

    private boolean owns(Edit e) {
        return queued(e.id) == 1 && FeatureChanges.matchesOperation(db, changes, e.record, e.op)
                && !FeatureSaveJournal.isUploadHeld(db, name, e.id);
    }

    private void retire(Edit e) throws Exception {
        require(owns(e) && FeatureChanges.acknowledgeRecord(db, changes, e.record, e.op) == 1);
        require(db.delete(EDITS, "scope=? AND fid=?", key(e.id)) == 1);
    }

    /** Apply a complete, already authenticated window. Null values in delta require explicit
     * deletion evidence. A denied or incomplete response must never enter this method. */
    public void apply(String owner, long low, long high, Map<Long,String> delta,
                      Map<Long,String> control) throws Exception {
        check();
        require(scope.equals(owner) && low >= -1 && high > low && !db.inTransaction());
        db.beginTransaction();
        try {
            require(position() == low);
            for (Map.Entry<Long,String> row : delta.entrySet()) {
                long id = row.getKey();
                String body = row.getValue();
                require(id > 0 && (body == null ? low >= 0 && port.deleted(id,high) : port.valid(body)));
                Edit local = edit(id);
                if (local == null) {
                    require(queued(id) == 0 && !FeatureSaveJournal.isUploadHeld(db, name, id));
                    port.publish(id, body);
                } else {
                    require(owns(local) && local.base != null);
                }
                server(id, body);
            }
            Map<Long,String> current = confirmed();
            require(current.keySet().equals(control.keySet()));
            for (long id : current.keySet()) require(same(current.get(id), control.get(id)));
            if (low < 0) db.execSQL("INSERT INTO " + STATE + " VALUES(?,?,?,1)", new Object[]{name,scope,high});
            else db.execSQL("UPDATE " + STATE + " SET pos=?,dirty=1 WHERE scope=?", new Object[]{high,scope});
            check();
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
        refresh();
    }

    private Edit prepare(long id) throws Exception {
        db.beginTransaction();
        try {
            long pos = position();
            Edit e = edit(id);
            if (e == null || !owns(e)) return null;
            if (e.ticket != null) return e;
            String actual = server(id);
            boolean enabled = automatic(context);
            Decision d = resolve(e.base, e.draft, actual, enabled);
            if (d.kind == Kind.WAIT) return null;
            if (d.kind == Kind.KEEP_SERVER) {
                port.publish(id, actual);
                retire(e);
                dirty();
            } else {
                Kind kind = d.kind;
                String body = d.body;
                if (body != null && !port.valid(body)) {
                    // A combination may violate a rule even if both forms were individually valid.
                    if (!enabled || kind != Kind.UPDATE || same(actual, e.base) || !port.valid(e.draft))
                        return null;
                    kind = Kind.COPY;
                    body = e.draft;
                }
                db.execSQL("UPDATE " + EDITS +
                                " SET ticket=?,kind=?,expected=?,payload=?,at_pos=? WHERE scope=? AND fid=?",
                        new Object[]{UUID.randomUUID().toString(),kind.name(),actual,body,pos,scope,id});
            }
            check();
            Edit frozen = edit(id);
            db.setTransactionSuccessful();
            return frozen;
        } finally { db.endTransaction(); }
    }

    private void finish(Edit sent, Receipt result) throws Exception {
        db.beginTransaction();
        try {
            long position = position();
            Edit e = edit(sent.id);
            require(e != null && sent.ticket.equals(e.ticket) && sent.op.equals(e.op) && owns(e));
            if (result == null) {
                // The version check failed before mutation. Recompute only after a new window.
                if (e.base == null && e.newer && e.latest == null) {
                    // Local creation was cancelled while its first attempt was in flight.
                    retire(e);
                } else db.execSQL("UPDATE " + EDITS + " SET ticket=NULL,kind=NULL,expected=NULL,payload=NULL," +
                                "draft=CASE WHEN newer=1 THEN latest ELSE draft END,newer=0,latest=NULL " +
                                "WHERE scope=? AND fid=?", new Object[]{scope,e.id});
            } else {
                require(scope.equals(result.scope) && e.ticket.equals(result.ticket)
                        && result.appliedAt > e.position && result.id > 0 && same(e.payload, result.body));
                boolean assigned = e.kind == Kind.CREATE || e.kind == Kind.COPY || e.kind == Kind.RESTORE;
                long target = result.id;
                // The latest window may already include this write AND a later edit, deletion
                // or return to the previous content. Comparing bodies cannot order these events.
                boolean covered = position >= result.appliedAt;
                if (assigned) {
                    require(target != e.id && queued(target) == 0 && edit(target) == null
                            && !FeatureSaveJournal.isUploadHeld(db, name, target));
                    require(covered || server(target) == null);
                    if (e.kind != Kind.CREATE) port.publish(e.id, server(e.id));
                    else port.publish(e.id, null);
                    FeatureSaveJournal.changeFeatureId(db, name, e.id, target);
                } else require(target == e.id);
                if (!covered) server(target, result.body);
                retire(e);
                if (e.newer && !same(e.latest, result.body)) {
                    // Rebase the next edit on what the user had actually seen, including a
                    // changed local ID. The previous acknowledgement cannot consume it.
                    long row = FeatureChanges.add(db, changes, target, Constants.CHANGE_OPERATION_NOT_SYNC
                            | (e.latest == null ? Constants.CHANGE_OPERATION_DELETE : Constants.CHANGE_OPERATION_CHANGED));
                    db.execSQL("INSERT INTO " + EDITS + "(scope,fid,base,draft,queued,op) VALUES(?,?,?,?,?,?)",
                            new Object[]{scope,target,e.draft,e.latest,row,FeatureChanges.operationId(db, changes, row)});
                    port.publish(target, e.latest);
                } else port.publish(target, server(target));
                dirty();
            }
            check();
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    /** One attempt per object. A transport failure never blocks other objects or retires a draft.
     * The return value counts outstanding operations, not successful project synchronizations. */
    public int send() throws Exception {
        check();
        require(!db.inTransaction());
        List<Long> ids = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT fid FROM " + EDITS + " WHERE scope=? ORDER BY fid",
                new String[]{scope})) {
            while (c.moveToNext()) ids.add(c.getLong(0));
        }
        for (long id : ids) {
            Edit e = prepare(id);
            if (e == null) continue;
            check();
            Receipt result;
            try {
                result = port.submit(scope, e.ticket, e.position, id, e.kind, e.expected, e.payload);
            } catch (IOException failed) {
                if (failed instanceof java.io.InterruptedIOException) throw failed;
                check();
                continue;
            }
            finish(e, result);
        }
        refresh();
        return (int) DatabaseUtils.longForQuery(db, "SELECT COUNT(*) FROM " + EDITS + " WHERE scope=?",
                new String[]{scope});
    }
}
