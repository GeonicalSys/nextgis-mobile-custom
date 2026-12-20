package com.nextgis.mobile.util;

import android.content.Context;
import android.util.AtomicFile;
import android.util.Log;

import com.nextgis.mobile.BuildConfig;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * Private, bounded restart evidence. The process reporter and the sync replay worker can
 * run in either order. A link is created only after the interrupted attempt is durable.
 * All accesses are serialized here. No journal, network or transport calls under this lock.
 */
final class DiagnosticsExitStats {
    private static final int MAX_BUILDS = 8, MAX_LINKS = 128, MAX_SEEN = 32;
    private static final String TAG = "ExitStats";

    private static AtomicFile file(Context context) {
        return new AtomicFile(new File(context.getFilesDir(), "diagnostic-exit-stats.json"));
    }

    private static JSONObject read(Context context) throws Exception {
        AtomicFile input = file(context);
        if (!input.getBaseFile().exists()) return new JSONObject();
        if (input.getBaseFile().length() > 131072) throw new java.io.IOException("Oversize exit statistics");
        return new JSONObject(new String(input.readFully(), StandardCharsets.UTF_8));
    }

    private static void write(Context context, JSONObject state) throws Exception {
        AtomicFile output = file(context);
        FileOutputStream stream = output.startWrite();
        try {
            stream.write(state.toString().getBytes(StandardCharsets.UTF_8));
            output.finishWrite(stream);
        } catch (Exception error) {
            output.failWrite(stream);
            throw error;
        }
    }

    private static JSONArray array(JSONObject state, String name) throws Exception {
        if (!state.has(name)) state.put(name, new JSONArray());
        return state.getJSONArray(name);
    }

    private static JSONObject counters(JSONObject state, int build) throws Exception {
        JSONArray versions = array(state, "versions");
        for (int i = 0; i < versions.length(); i++) {
            JSONObject item = versions.getJSONObject(i);
            if (item.getInt("build") == build) return item;
        }
        if (versions.length() >= MAX_BUILDS) versions.remove(0);
        JSONObject item = new JSONObject().put("build", build);
        versions.put(item);
        return item;
    }

    private static void increment(JSONObject counts, String name) throws Exception {
        counts.put(name, counts.optLong(name) + 1);
    }

    private static void unavailable() {
        Log.w(TAG, "Local process exit statistics unavailable");
    }

    static synchronized void started(Context context) {
        try {
            JSONObject state = read(context);
            increment(counters(state, BuildConfig.VERSION_CODE), "sync_starts");
            write(context, state);
        } catch (Exception ignored) { unavailable(); }
    }

    static synchronized void interrupted(Context context, JSONObject record) {
        int reason = record.optInt("exit_reason", -1);
        if (!DiagnosticsExitPolicy.candidate(reason) || !record.optBoolean("end_time_known")
                || !"process_ended_without_result".equals(record.optString("interruption"))
                || !context.getPackageName().equals(record.optString("package"))) return;
        try {
            int build = record.getInt("build");
            JSONObject state = read(context);
            JSONArray links = array(state, "links");
            String id = record.getString("attempt_id");
            for (int i = 0; i < links.length(); i++)
                if (id.equals(links.getJSONObject(i).getString("id"))) return;
            JSONObject item = new JSONObject().put("id", id).put("build", build)
                    .put("pid", record.getInt("process_pid")).put("reason", reason)
                    .put("status", record.getInt("exit_status")).put("time", record.getLong("ended_ms"));
            JSONObject counts = counters(state, build);
            increment(counts, "interrupted");
            JSONObject pair = record.optJSONObject("current_pair");
            if (pair != null && !pair.optString("pair_id").isEmpty()
                    && "pending_at_read".equals(record.optString("current_pair_in_recovery"))) {
                item.put("pair", pair.getString("pair_id"));
                increment(counts, "pending_at_read");
            }
            if (links.length() >= MAX_LINKS) {
                JSONObject old = (JSONObject) links.remove(0);
                if (old.has("pair")) increment(counters(state, old.getInt("build")), "expired_unknown");
            }
            links.put(item);
            write(context, state);
        } catch (Exception ignored) { unavailable(); }
    }

    static synchronized boolean linked(Context context, int build, int pid, long time,
                                       int reason, int status) throws Exception {
        JSONArray links = array(read(context), "links");
        for (int i = 0; i < links.length(); i++) {
            JSONObject item = links.getJSONObject(i);
            if (build > 0 && item.getInt("build") == build && item.getInt("pid") == pid
                    && item.getLong("time") == time && item.getInt("reason") == reason
                    && item.getInt("status") == status) return true;
        }
        return false;
    }

    // A later, fully committed project pass is evidence of recovery for this pair only.
    static synchronized void recovered(Context context, Set<String> completedPairs) {
        try {
            JSONObject state = read(context);
            JSONArray links = array(state, "links");
            boolean changed = false;
            for (int i = 0; i < links.length(); i++) {
                JSONObject item = links.getJSONObject(i);
                if (item.has("pair") && completedPairs.contains(item.getString("pair"))) {
                    item.remove("pair");
                    increment(counters(state, item.getInt("build")), "later_full_pass");
                    changed = true;
                }
            }
            if (changed) write(context, state);
        } catch (Exception ignored) { unavailable(); }
    }

    static synchronized void counted(Context context, int build, String eventId, int reason,
                                     String category) throws Exception {
        JSONObject state = read(context);
        JSONArray seen = array(state, "seen");
        for (int i = 0; i < seen.length(); i++) if (eventId.equals(seen.getString(i))) return;
        if (seen.length() >= MAX_SEEN) seen.remove(0);
        seen.put(eventId);
        JSONObject counts = counters(state, build);
        increment(counts, reason == DiagnosticsExitPolicy.OTHER ? "cached_other" : "cached_low_memory");
        increment(counts, "category_" + category);
        write(context, state);
    }

    /** Explicit log export only. Never export correlation keys, pair hashes or attempt IDs. */
    static synchronized JSONArray summary(Context context) {
        try {
            JSONObject state = read(context);
            JSONArray versions = array(state, "versions");
            JSONArray links = array(state, "links");
            for (int i = 0; i < links.length(); i++) {
                JSONObject link = links.getJSONObject(i);
                if (link.has("pair")) increment(counters(state, link.getInt("build")), "awaiting_full_pass");
            }
            for (int i = 0; i < versions.length(); i++) {
                JSONObject counts = versions.getJSONObject(i);
                long starts = counts.optLong("sync_starts");
                if (starts > 0) counts.put("awaiting_per_1000_starts",
                        1000.0 * counts.optLong("awaiting_full_pass") / starts);
            }
            return versions;
        } catch (Exception ignored) { unavailable(); return new JSONArray(); }
    }

    private DiagnosticsExitStats() {}
}
