package com.nextgis.mobile.util;

import android.content.Context;
import android.preference.PreferenceManager;

import com.nextgis.maplib.util.NgwFeatureData;
import org.json.JSONObject;

import java.util.Iterator;
import java.util.Set;
import java.util.TreeSet;

/** Three-way comparison of complete business projections, without audit fields or server IDs.
 * A null remote value means a verified deletion, never a missing GET or an access change.
 * File keys are stable attachment identities, their values bind metadata and immutable content.
 */
public final class FieldConflictPolicy {
    public enum Kind { KEEP_SERVER, UPDATE, DELETE, CREATE, COPY, RESTORE, WAIT }

    public static final class Decision {
        public final Kind kind;
        public final String body;

        private Decision(Kind kind, String body) {
            this.kind = kind;
            this.body = body;
        }

    }

    private FieldConflictPolicy() {}

    public static boolean automatic(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(AppSettingsConstants.KEY_PREF_SYNC_AUTO_CONFLICTS, true);
    }

    private static Set<String> keys(JSONObject object) {
        Set<String> set = new TreeSet<>();
        for (Iterator<String> it = object.keys(); it.hasNext();) set.add(it.next());
        return set;
    }

    static boolean same(String left, String right) throws Exception {
        if (left == null || right == null) return left == right;
        JSONObject a = new JSONObject(left), b = new JSONObject(right);
        return NgwFeatureData.sameSubmittedData(a, b) && NgwFeatureData.sameSubmittedData(b, a);
    }

    private static boolean geometryEquals(String a, String b) throws Exception {
        return NgwFeatureData.sameSubmittedData(new JSONObject().put("geom", a), new JSONObject().put("geom", b));
    }

    private static boolean equal(Object a, Object b) throws Exception {
        // Preserve the distinction between an absent file and a present JSON null.
        if (a == null || b == null) return a == b;
        JSONObject x = new JSONObject().put("v", a), y = new JSONObject().put("v", b);
        return NgwFeatureData.sameSubmittedData(x, y) && NgwFeatureData.sameSubmittedData(y, x);
    }

    private static boolean touched(JSONObject a, JSONObject b, String key) throws Exception {
        return !equal(a.opt(key), b.opt(key));
    }

    private static JSONObject merge(JSONObject base, JSONObject local, JSONObject remote,
                                    boolean attributes) throws Exception {
        Set<String> names = keys(base);
        if (attributes) {
            if (!names.equals(keys(local)) || !names.equals(keys(remote)))
                throw new IllegalArgumentException("Field schema changed");
            // Class and type are the two levels of a single form control.
            if ((touched(base, local, "classobj") || touched(base, local, "typeobj"))
                    && (touched(base, remote, "classobj") || touched(base, remote, "typeobj"))
                    && (touched(local, remote, "classobj") || touched(local, remote, "typeobj")))
                return null;
        } else {
            names.addAll(keys(local));
            names.addAll(keys(remote));
        }
        JSONObject out = new JSONObject();
        for (String name : names) {
            boolean mine = touched(base, local, name);
            if (mine && touched(base, remote, name) && touched(local, remote, name)) return null;
            out.put(name, (mine ? local : remote).opt(name));
        }
        return out;
    }

    /** The caller validates the current form, area, permissions and all file references. */
    public static Decision resolve(String base, String local, String remote, boolean enabled)
            throws Exception {
        if (base == null) {
            if (remote != null || local == null) throw new IllegalArgumentException("Unbound creation");
            return new Decision(Kind.CREATE, local);
        }
        if (same(local, remote) || same(local, base)) return new Decision(Kind.KEEP_SERVER, remote);
        if (same(remote, base)) return new Decision(local == null ? Kind.DELETE : Kind.UPDATE, local);
        if (!enabled) return new Decision(Kind.WAIT, null);
        if (remote == null) return new Decision(Kind.RESTORE, local);
        if (local == null) return new Decision(Kind.KEEP_SERVER, remote);

        JSONObject b = new JSONObject(base), l = new JSONObject(local), r = new JSONObject(remote);
        JSONObject fields = merge(b.getJSONObject("fields"), l.getJSONObject("fields"),
                r.getJSONObject("fields"), true);
        JSONObject files = merge(b.getJSONObject("files"), l.getJSONObject("files"),
                r.getJSONObject("files"), false);
        String old = b.getString("geom"), mine = l.getString("geom"), theirs = r.getString("geom");
        boolean moved = !geometryEquals(old, mine);
        if (fields == null || files == null || (moved && !geometryEquals(old, theirs)
                && !geometryEquals(mine, theirs))) return new Decision(Kind.COPY, local);

        String merged = new JSONObject().put("fields", fields).put("geom", moved ? mine : theirs)
                .put("files", files).toString();
        return same(merged, remote) ? new Decision(Kind.KEEP_SERVER, remote)
                : new Decision(Kind.UPDATE, merged);
    }
}
