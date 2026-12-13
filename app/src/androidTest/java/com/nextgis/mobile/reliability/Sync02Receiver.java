package com.nextgis.mobile.reliability;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import com.nextgis.maplib.datasource.GeoGeometryFactory;
import com.nextgis.maplib.util.DatabaseContext;
import com.nextgis.maplib.map.NGWVectorLayer;
import com.nextgis.maplib.map.VectorLayerRenderCache;
import com.nextgis.maplib.util.Constants;
import com.nextgis.maplib.util.DistrictFilterUtil;
import com.nextgis.maplib.util.GeoConstants;
import com.nextgis.maplibui.GISApplication;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Comparison only. Never linked into the app. Both sides use a synthetic typed projection. */
final class Sync02Receiver {
    static final int CUT = 1833, POINT = 1838;
    static final String TABLE = "sync02_verification_pair";
    static final String ORDER = "tx,event_id";
    static final int VERSION = 1;
    static final int[] LAYERS = {CUT, POINT};
    static final int ID_LIMIT = 150, URL_LIMIT = 2000;
    static final String ACCOUNT = "sync02-synthetic";

    static void require(boolean ok) throws IOException {
        if (!ok) throw new IOException("Unconfirmed SYNC-02 data");
    }

    static String hash(String text) throws Exception {
        return android.util.Base64.encodeToString(MessageDigest.getInstance("SHA-256")
                .digest(text.getBytes(UTF_8)), android.util.Base64.NO_WRAP);
    }

    // The two public IDs are distinct namespaces. An event number is never a feature ID.
    static long key(int layer, long id) throws IOException {
        require((layer == CUT || layer == POINT) && id > 0 && id <= Integer.MAX_VALUE);
        return ((long) layer << 32) | id;
    }

    static final class Window {
        final String scope, projection;
        final int version;
        final String order;
        final long low, high, floor;
        final boolean covered;
        Window(int version, String order, String scope, long low, long high, long floor,
               boolean covered, String projection) {
            this.version = version;
            this.order = order;
            this.scope = scope;
            this.low = low;
            this.high = high;
            this.floor = floor;
            this.covered = covered;
            this.projection = projection;
        }
        String token() throws Exception {
            return hash(new JSONArray().put(version).put(order).put(scope).put(low).put(high)
                    .put(floor).put(covered).put(projection).toString());
        }
    }

    static final class Event {
        final long tx, serial, id;
        final int layer;
        final String fingerprint; // null only for an explicit, previously authorised exit
        Event(long tx, long serial, int layer, long id, String fingerprint) {
            this.tx = tx;
            this.serial = serial;
            this.layer = layer;
            this.id = id;
            this.fingerprint = fingerprint;
        }
        String position() { return tx + "/" + serial; }
        String encode() {
            return new JSONArray().put(tx).put(serial).put(layer).put(id)
                    .put(fingerprint == null ? "leave" : "read").put(fingerprint).toString();
        }
    }

    static final class Page {
        final String token, after;
        final List<Event> events = new ArrayList<>();
        int count = -1;
        String seal;
        Page(String token, String after) { this.token = token; this.after = after; }
    }

    // Bound by the trusted fixture, separate from the untrusted object HTTP response.
    interface Feed {
        Window open(long confirmed) throws Exception;
        Page next(String token, String after) throws Exception;
        boolean current(String token) throws Exception;
        String base(int layer, String district) throws Exception;
    }

    static final class Denied extends IOException {}
    enum Result { BOOTSTRAP, FULL, MATCH, CONFLICT, REJECT, DENIED, INELIGIBLE, REFRESH_PENDING }
    interface Checkpoint { void run(String stage) throws Exception; }
    Checkpoint checkpoint = stage -> {};
    long controlNs, selectiveNs, controlBytes, selectiveBytes;
    int controlGets, selectiveGets, received, maxBytes, maxIds;

    static int width(int layer) { return layer == CUT ? 66 : 13; }
    static String field(int index) {
        switch (index) {
            case 0: return "district";
            case 1: return "id_";
            case 2: return "measure";
            case 3: return "attribute_stamp";
            default: return "attr_" + index;
        }
    }

    static final class Row {
        final int layer;
        final long id;
        final byte[] geom;
        final Object[] fields;
        Row(int layer, long id, byte[] geom, Object[] fields) {
            this.layer = layer;
            this.id = id;
            this.geom = geom;
            this.fields = fields;
        }
        String fingerprint() throws Exception {
            JSONArray a = new JSONArray().put(layer).put(id)
                    .put(android.util.Base64.encodeToString(geom, android.util.Base64.NO_WRAP));
            for (Object v : fields) a.put(v == null ? JSONObject.NULL : v);
            return hash(a.toString());
        }
        static Row decode(int layer, JSONObject feature, String district) throws Exception {
            Object physical = feature.get("id");
            require(physical instanceof Integer || physical instanceof Long);
            long id = ((Number)physical).longValue();
            key(layer, id);
            JSONObject values = feature.getJSONObject("fields");
            Object[] fields = new Object[width(layer)];
            require(values.length() == fields.length);
            for (int i = 0; i < fields.length; i++) {
                Object v = values.get(field(i));
                if (i == 2) {
                    require(v instanceof Number && Double.isFinite(((Number)v).doubleValue()));
                    fields[i] = ((Number)v).doubleValue();
                } else {
                    require(v == JSONObject.NULL || v instanceof String);
                    fields[i] = v == JSONObject.NULL ? null : v;
                }
            }
            require(district.isEmpty() || DistrictFilterUtil.containsDistrict(fields[0], district));
            Object wkt = feature.get("geom");
            require(wkt instanceof String);
            com.nextgis.maplib.datasource.GeoGeometry geometry =
                    GeoGeometryFactory.fromWKT((String)wkt, GeoConstants.CRS_WEB_MERCATOR);
            require(geometry != null && geometry.getType() ==
                    (layer == CUT ? GeoConstants.GTPolygon : GeoConstants.GTPoint));
            return new Row(layer, id, geometry.toBlob(), fields);
        }
    }

    static String digest(SortedMap<Long,Row> rows) throws Exception {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<Long,Row> r : rows.entrySet())
            b.append(r.getKey()).append('=').append(r.getValue().fingerprint()).append('\n');
        return hash(b.toString());
    }

    private final SQLiteDatabase db;
    private final NGWVectorLayer cuts, points;
    private final Feed feed;
    private final String scope, district;
    private final GISApplication app;
    private final String pair;

    Sync02Receiver(GISApplication app, NGWVectorLayer cuts, NGWVectorLayer points,
                   Feed feed, String scope, String district) throws Exception {
        this.app = app;
        this.cuts = cuts;
        this.points = points;
        this.feed = feed;
        this.scope = scope;
        this.district = district;
        db = DatabaseContext.getDatabaseForLayer(cuts, false);
        pair = hash(cuts.getPath().getCanonicalPath() + "\n" + points.getPath().getCanonicalPath());
        require("com.nextgis.mobile.verification.debug".equals(app.getPackageName())
                && cuts.getPath().getName().matches("sync02_cut_[a-z0-9]+")
                && points.getPath().getName().matches("sync02_vertex_[a-z0-9]+"));
    }

    private NGWVectorLayer layer(int l) { return l == CUT ? cuts : points; }
    private String name(int l) { return layer(l).getPath().getName(); }

    private boolean eligible() {
        for (int l : LAYERS) {
            NGWVectorLayer v = layer(l);
            if (v.getRemoteId() != l || v.getSyncDirection() != 2 || v.isRemoteSendAllowed()
                    || v.isCollectorEditable() || v.isEditingAllowed()
                    || !ACCOUNT.equals(v.getAccountName())
                    || (v.getSyncType() & Constants.SYNC_NONE) != 0
                    || (v.getSyncType() & Constants.SYNC_DATA) != Constants.SYNC_DATA
                    || DatabaseContext.getDatabaseForLayer(v, false) != db
                    || DatabaseContext.getMapForLayer(v) != app.getMap()) return false;
        }
        return true;
    }

    private boolean pending() {
        for (int l : LAYERS) {
            NGWVectorLayer v = layer(l);
            for (String table : new String[]{v.getChangeTableName(), v.getAttachmentsTableName()})
                if (DatabaseUtils.longForQuery(db, "SELECT EXISTS(SELECT 1 FROM " + table + ")", null) != 0)
                    return true;
            File[] dirs = v.getPath().listFiles(f -> f.isDirectory() && f.getName().matches("-?[0-9]+"));
            if (dirs == null || dirs.length != 0) return true;
        }
        return false;
    }

    private SortedMap<Long,Row> local() throws Exception {
        SortedMap<Long,Row> result = new TreeMap<>();
        for (int l : LAYERS) {
            String[] cols = new String[width(l) + 2];
            cols[0] = Constants.FIELD_ID;
            cols[1] = Constants.FIELD_GEOM;
            for (int i = 2; i < cols.length; i++) cols[i] = field(i - 2);
            try (Cursor c = db.query(name(l), cols, null, null, null, null, null)) {
                while (c.moveToNext()) {
                    Object[] values = new Object[width(l)];
                    for (int i = 0; i < values.length; i++) {
                        if (i == 2) {
                            require(c.getType(i + 2) == Cursor.FIELD_TYPE_FLOAT);
                            values[i] = c.getDouble(i + 2);
                        } else {
                            require(c.isNull(i + 2) || c.getType(i + 2) == Cursor.FIELD_TYPE_STRING);
                            if (!c.isNull(i + 2)) values[i] = c.getString(i + 2);
                        }
                    }
                    long id = c.getLong(0);
                    require(!c.isNull(1) && result.put(key(l, id), new Row(l, id, c.getBlob(1), values)) == null);
                }
            }
        }
        return result;
    }

    static final class State {
        String owner, proof, seal;
        long position;
        boolean dirty;
        String seal(String pair) throws Exception {
            return hash(new JSONArray().put(pair).put(owner).put(proof).put(position).put(dirty).toString());
        }
    }

    State state() {
        State s = new State();
        try (Cursor c = db.rawQuery("SELECT scope,proof,pos,dirty,seal FROM " + TABLE
                + " WHERE pair=?", new String[]{pair})) {
            if (c.moveToFirst()) {
                s.owner = c.getString(0);
                s.proof = c.getString(1);
                s.position = c.getLong(2);
                s.dirty = c.getInt(3) != 0;
                s.seal = c.getString(4);
            }
        }
        return s;
    }

    private void save(State s) throws Exception {
        require(db.inTransaction());
        db.execSQL("INSERT OR REPLACE INTO " + TABLE + " VALUES(?,?,?,?,?,?)",
                new Object[]{pair, s.owner, s.proof, s.position, s.dirty ? 1 : 0, s.seal(pair)});
    }

    private void write(Row row) {
        ContentValues v = new ContentValues();
        v.put(Constants.FIELD_ID, row.id);
        v.put(Constants.FIELD_GEOM, row.geom);
        for (int i = 0; i < row.fields.length; i++) {
            if (i == 2) v.put(field(i), (Double)row.fields[i]);
            else v.put(field(i), (String)row.fields[i]);
        }
        db.insertOrThrow(name(row.layer), null, v);
    }

    private SortedMap<Long,Event> events(Window window) throws Exception {
        SortedMap<Long,Event> changes = new TreeMap<>();
        String token = window.token(), after = "";
        StringBuilder body = new StringBuilder();
        long tx = 0, serial = 0;
        int total = 0;
        while (true) {
            Page p = feed.next(token, after);
            require(p != null && token.equals(p.token) && after.equals(p.after));
            if (p.seal != null) {
                require(p.events.isEmpty() && total == p.count && hash(token + body).equals(p.seal));
                return changes;
            }
            require(!p.events.isEmpty() && p.count == -1);
            for (Event event : p.events) {
                require(++total <= 50000 && event.tx >= window.low && event.tx < window.high
                        && event.serial > 0 && (event.tx > tx || (event.tx == tx && event.serial > serial)));
                tx = event.tx;
                serial = event.serial;
                after = event.position();
                body.append('\n').append(event.encode());
                changes.put(key(event.layer, event.id), event);
            }
            checkpoint.run("page");
        }
    }

    private void fetch(int l, String url, Map<Long,String> requested,
                       SortedMap<Long,Row> target) throws Exception {
        boolean full = requested == null;
        int size = url.getBytes(UTF_8).length;
        require(size <= URL_LIMIT && url.startsWith("http://127.0.0.1:"));
        if (full) controlGets++;
        else {
            selectiveGets++;
            maxBytes = Math.max(maxBytes, size);
            maxIds = Math.max(maxIds, requested.size());
            require(!requested.isEmpty() && requested.size() <= ID_LIMIT);
        }
        HttpURLConnection http = (HttpURLConnection)new URL(url).openConnection(Proxy.NO_PROXY);
        http.setConnectTimeout(5000);
        http.setReadTimeout(10000);
        http.setInstanceFollowRedirects(false);
        http.setUseCaches(false);
        http.setRequestProperty("Accept-Encoding", "identity");
        byte[] body;
        try {
            int code = http.getResponseCode();
            if (code == 401 || code == 403) throw new Denied();
            require(code == 200);
            int length = http.getContentLength();
            require(length >= 2 && length <= 16 * 1024 * 1024);
            body = new byte[length];
            try (DataInputStream in = new DataInputStream(http.getInputStream())) {
                in.readFully(body);
                require(in.read() < 0);
            }
        } finally {
            http.disconnect();
        }
        if (full) controlBytes += body.length;
        else selectiveBytes += body.length;
        org.json.JSONTokener input = new org.json.JSONTokener(new String(body, UTF_8));
        Object parsed = input.nextValue();
        require(parsed instanceof JSONArray && input.nextClean() == 0);
        JSONArray rows = (JSONArray)parsed;
        if (!full) require(rows.length() == requested.size());
        Set<Long> seen = new HashSet<>();
        for (int i = 0; i < rows.length(); i++) {
            Row row = Row.decode(l, rows.getJSONObject(i), district);
            require(seen.add(row.id));
            if (!full) {
                require(row.fingerprint().equals(requested.get(row.id)));
                received++;
            }
            target.put(key(l, row.id), row);
        }
    }

    private void applyReads(SortedMap<Long,Event> changes, SortedMap<Long,Row> candidate) throws Exception {
        for (int l : LAYERS) {
            String prefix = feed.base(l, district) + "&fld_id__in=";
            StringBuilder url = new StringBuilder(prefix);
            Map<Long,String> batch = new LinkedHashMap<>();
            for (Event event : changes.values()) {
                if (event.layer != l) continue;
                if (event.fingerprint == null) {
                    require(candidate.remove(key(l, event.id)) != null);
                    continue;
                }
                String id = Long.toString(event.id);
                if (!batch.isEmpty() && (batch.size() == ID_LIMIT
                        || (url.toString() + "%2C" + id).getBytes(UTF_8).length > URL_LIMIT)) {
                    fetch(l, url.toString(), batch, candidate);
                    url = new StringBuilder(prefix);
                    batch.clear();
                }
                if (!batch.isEmpty()) url.append("%2C");
                url.append(id);
                batch.put(event.id, event.fingerprint);
            }
            if (!batch.isEmpty()) fetch(l, url.toString(), batch, candidate);
        }
    }

    private void refresh(State saved) throws Exception {
        if (!saved.dirty) return;
        for (int l : LAYERS) {
            NGWVectorLayer v = layer(l);
            v.rebuildCache(null);
            VectorLayerRenderCache.invalidateOnDataChange(v);
            app.reloadLayerByID(v.getId());
        }
        db.beginTransaction();
        try {
            if (saved.seal(pair).equals(state().seal)) {
                saved.dirty = false;
                save(saved);
            }
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    Result run() throws Exception {
        controlNs = selectiveNs = controlBytes = selectiveBytes = 0;
        controlGets = selectiveGets = received = maxBytes = maxIds = 0;
        if (!eligible()) return Result.INELIGIBLE;
        try {
            return sync();
        } catch (Denied denied) {
            for (int l : LAYERS) {
                layer(l).setVisible(false);
                layer(l).save();
                VectorLayerRenderCache.invalidateOnDataChange(layer(l));
                app.reloadLayerByID(layer(l).getId());
            }
            return Result.DENIED;
        } catch (IOException | org.json.JSONException | IllegalArgumentException rejected) {
            return Result.REJECT;
        }
    }

    private Result sync() throws Exception {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE + "(pair TEXT PRIMARY KEY,"
                + "scope TEXT NOT NULL,proof TEXT NOT NULL,pos INTEGER NOT NULL,"
                + "dirty INTEGER NOT NULL,seal TEXT NOT NULL)");
        State before = state();
        if (pending()) {
            // A pending edit cannot keep a revoked projection visible.
            feed.open(0);
            return Result.CONFLICT;
        }
        SortedMap<Long,Row> prior = local();
        String priorHash = digest(prior);
        if (before.seal == null && !prior.isEmpty()) return Result.CONFLICT;
        if (before.seal != null && !priorHash.equals(before.proof)) return Result.CONFLICT;
        boolean valid = before.seal != null && before.position > 0
                && before.seal.equals(before.seal(pair)) && scope.equals(before.owner);
        Window w = feed.open(valid ? before.position : 0);
        require(w != null && scope.equals(w.scope) && w.version == VERSION && ORDER.equals(w.order)
                && w.high > 0 && w.floor > 0 && w.floor <= w.high);
        boolean partial = valid && w.covered && w.floor <= before.position && w.high >= before.position;
        if (valid && before.dirty && feed.current(w.token())) {
            refresh(before);
            before = state();
        }
        require(w.low == (valid ? before.position : 0));
        long started = System.nanoTime();
        SortedMap<Long,Row> candidate = new TreeMap<>(prior);
        SortedMap<Long,Event> changes = new TreeMap<>();
        boolean matched = false;
        if (partial) {
            changes = events(w);
            applyReads(changes, candidate);
            matched = digest(candidate).equals(w.projection);
        }
        selectiveNs = System.nanoTime() - started;
        // The oracle never receives the requested IDs or uses the previous local state.
        started = System.nanoTime();
        SortedMap<Long,Row> control = new TreeMap<>();
        for (int l : LAYERS) fetch(l, feed.base(l, district), null, control);
        require(digest(control).equals(w.projection));
        controlNs = System.nanoTime() - started;
        // An unobserved attribute change requires a fresh full bootstrap. A missing
        // exit is never inferred from the absence of an object in a selective reply.
        if (partial && !matched) require(candidate.keySet().equals(control.keySet()));
        checkpoint.run("control");
        require(feed.current(w.token()));
        State next = new State();
        next.owner = scope;
        next.proof = w.projection;
        next.position = w.high;
        next.dirty = !matched || !changes.isEmpty();
        db.beginTransaction();
        try {
            State now = state();
            if (!eligible() || pending() || !Objects.equals(before.seal, now.seal)
                    || !before.seal(pair).equals(now.seal(pair))
                    || !priorHash.equals(digest(local()))) return Result.CONFLICT;
            for (int l : LAYERS) {
                if (matched) {
                    for (Event ev : changes.values()) {
                        if (ev.layer != l) continue;
                        int deleted = db.delete(name(l), Constants.FIELD_ID + "=?",
                                new String[]{Long.toString(ev.id)});
                        long k = key(l, ev.id);
                        require(deleted == (prior.containsKey(k) ? 1 : 0));
                        if (ev.fingerprint != null) write(candidate.get(k));
                    }
                } else {
                    db.delete(name(l), null, null);
                    for (Row r : control.values()) if (r.layer == l) write(r);
                }
                if (l == CUT) checkpoint.run("between");
            }
            require(digest(local()).equals(next.proof));
            save(next);
            checkpoint.run("before");
            require(!Thread.currentThread().isInterrupted() && eligible() && !pending()
                    && feed.current(w.token()));
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
        try {
            checkpoint.run("after");
            refresh(next);
        } catch (InterruptedIOException interrupted) {
            return Result.REFRESH_PENDING;
        }
        return matched ? Result.MATCH : (before.seal == null ? Result.BOOTSTRAP : Result.FULL);
    }
}
