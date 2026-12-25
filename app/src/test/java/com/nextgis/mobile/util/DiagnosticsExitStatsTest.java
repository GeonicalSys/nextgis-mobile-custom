package com.nextgis.mobile.util;

import android.app.ApplicationExitInfo;
import android.content.Context;
import com.nextgis.mobile.BuildConfig;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.nio.file.Files;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, manifest = Config.NONE, application = android.app.Application.class)
public class DiagnosticsExitStatsTest {
    private final Context context = RuntimeEnvironment.getApplication();
    private static final int BUILD = BuildConfig.VERSION_CODE;

    private JSONObject record(String id) throws Exception {
        return new JSONObject().put("attempt_id", id).put("package", context.getPackageName())
                .put("outcome", "interrupted").put("process_pid", 42).put("build", BUILD)
                .put("exit_reason", 13).put("exit_status", 0).put("end_time_known", true)
                .put("ended_ms", 2000).put("interruption", "process_ended_without_result")
                .put("current_pair_in_recovery", "pending_at_read")
                .put("current_pair", new JSONObject().put("pair_id", "private-pair"));
    }

    @Test public void requireExactPersistedAttemptAndOriginalProcessIdentity() throws Exception {
        String id = UUID.randomUUID().toString();
        DiagnosticsExitStats.interrupted(context, record(id).put("end_time_known", false));
        DiagnosticsExitStats.interrupted(context, record(id).put("package", "other"));
        DiagnosticsExitStats.interrupted(context, record(id).put("interruption", "cancel_requested"));
        assertFalse(DiagnosticsExitStats.linked(context, BUILD,42,2000,13,0));
        DiagnosticsExitStats.interrupted(context, record(id));
        assertTrue(DiagnosticsExitStats.linked(context, BUILD,42,2000,13,0));
        assertFalse(DiagnosticsExitStats.linked(context, BUILD,43,2000,13,0));
        assertFalse(DiagnosticsExitStats.linked(context, BUILD,42,2001,13,0));
        assertFalse(DiagnosticsExitStats.linked(context, BUILD,42,2000,3,0));
        assertFalse(DiagnosticsExitStats.linked(context, BUILD,42,2000,13,9));
        assertFalse(DiagnosticsExitStats.linked(context, BUILD - 1,42,2000,13,0));
    }

    @Test public void recoveryIsCountedOnceForSamePairAndExportDoesNotRevealKeys() throws Exception {
        String id = UUID.randomUUID().toString();
        DiagnosticsExitStats.started(context);
        DiagnosticsExitStats.started(context);
        DiagnosticsExitStats.interrupted(context, record(id));
        DiagnosticsExitStats.interrupted(context, record(id));
        DiagnosticsExitStats.recovered(context, Set.of("other-pair"));
        JSONObject row = DiagnosticsExitStats.summary(context).getJSONObject(0);
        assertEquals(1, row.getInt("interrupted"));
        assertEquals(1, row.getInt("awaiting_full_pass"));
        assertEquals(500.0, row.getDouble("awaiting_per_1000_starts"), 0);
        assertFalse(row.has("later_full_pass"));
        assertFalse(row.toString().contains("private-pair"));
        assertFalse(row.toString().contains(id));
        DiagnosticsExitStats.recovered(context, Set.of("private-pair"));
        DiagnosticsExitStats.interrupted(context, record(id));
        DiagnosticsExitStats.recovered(context, Set.of("private-pair"));
        row = DiagnosticsExitStats.summary(context).getJSONObject(0);
        assertEquals(1, row.getInt("later_full_pass"));
        assertEquals(0, row.optInt("awaiting_full_pass"));
        assertEquals(0.0, row.getDouble("awaiting_per_1000_starts"), 0);
        assertTrue(DiagnosticsExitStats.linked(context, BUILD,42,2000,13,0));
    }

    @Test public void noKnownPendingPairIsNotAClaimOfRecovery() throws Exception {
        DiagnosticsExitStats.interrupted(context, record("old").put("current_pair_in_recovery","unavailable"));
        DiagnosticsExitStats.recovered(context, Set.of("private-pair"));
        JSONObject row = DiagnosticsExitStats.summary(context).getJSONObject(0);
        assertFalse(row.has("later_full_pass"));
        assertFalse(row.has("awaiting_per_1000_starts"));
    }

    @Test public void cachedEventsAreCountedIdempotentlyAndVersionsAreBounded() throws Exception {
        for (int i=0; i<2; i++) DiagnosticsExitStats.counted(context, 230, "token", 3, "memory");
        DiagnosticsExitStats.counted(context,230,"second",13,"idle");
        JSONObject row = DiagnosticsExitStats.summary(context).getJSONObject(0);
        assertEquals(1, row.getInt("cached_low_memory"));
        assertEquals(1, row.getInt("cached_other"));
        assertFalse(row.toString().contains("token"));
        for (int i=0; i<10; i++) DiagnosticsExitStats.counted(context,240+i,"build"+i,13,"other");
        assertEquals(8, DiagnosticsExitStats.summary(context).length());
    }

    private ApplicationExitInfo exit(int reason) throws Exception {
        ApplicationExitInfo info = ApplicationExitInfo.class.getDeclaredConstructor().newInstance();
        for (Map.Entry<String, Object> value : Map.<String,Object>of("setPid",42, "setTimestamp",2000L,
                "setReason",reason, "setImportance",400, "setProcessName",context.getPackageName(),
                "setDescription","cached #42 synthetic-secret").entrySet()) {
            Object v = value.getValue();
            var method = ApplicationExitInfo.class.getDeclaredMethod(value.getKey(),
                    v instanceof String ? String.class : v instanceof Long ? long.class : int.class);
            method.setAccessible(true);
            method.invoke(info, v);
        }
        return info;
    }

    @Test public void failedStatisticsStorageFallsBackToReportInsteadOfSilencingIt() throws Exception {
        JSONObject owner = new JSONObject().put("build",229).put("started_at_ms",1000);
        var info = exit(3);
        var event = DiagnosticsProcessExitReporter.event(context.getPackageName(), owner, info, Map.of());
        assertTrue(DiagnosticsProcessExitReporter.handledLocally(context,owner,info,event));
        assertFalse(event.getContexts().get("process_exit").toString().contains("synthetic-secret"));
        Files.write(new File(context.getFilesDir(),"diagnostic-exit-stats.json").toPath(), new byte[]{123});
        assertFalse(DiagnosticsProcessExitReporter.handledLocally(context,owner,info,event));
    }

    @Test public void reporterSuppressesOnlyAnExactSyncDuplicate() throws Exception {
        JSONObject owner = new JSONObject().put("build",BUILD).put("started_at_ms",1000)
                .put("witness_expected", true);
        var info = exit(13);
        var event = DiagnosticsProcessExitReporter.event(context.getPackageName(), owner, info, Map.of());
        assertFalse(DiagnosticsProcessExitReporter.handledLocally(context,owner,info,event));
        DiagnosticsExitStats.interrupted(context,record(UUID.randomUUID().toString()));
        assertTrue(DiagnosticsProcessExitReporter.handledLocally(context,owner,info,event));
    }

    @Test public void realRecoveryCreatesTheSyncReportBeforeSuppressingTheFallback() throws Exception {
        var info = exit(3);
        var manager = context.getSystemService(android.app.ActivityManager.class);
        org.robolectric.Shadows.shadowOf(manager).addApplicationExitInfo(info);
        assertEquals(1, manager.getHistoricalProcessExitReasons(context.getPackageName(),42,4).size());
        // Simulate a new app process even when Robolectric reuses the sandbox.
        var scanned = SyncAttemptDiagnostics.class.getDeclaredField("priorProcessesScanned");
        scanned.setAccessible(true);
        boolean previousScan = scanned.getBoolean(null);
        String id = UUID.randomUUID().toString();
        File directory = new File(context.getFilesDir(), "sync-diagnostic-attempts");
        assertTrue(directory.isDirectory() || directory.mkdirs());
        File file = new File(directory, id + ".json");
        JSONObject saved = new JSONObject().put("process_instance", "previous")
                .put("process_pid",42).put("started_ms",1200).put("checkpoint_ms",1800)
                .put("attempt_id",id).put("package",context.getPackageName())
                .put("version","test").put("build",BUILD).put("stage","download");
        Files.write(file.toPath(), saved.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        JSONObject owner = new JSONObject().put("build",BUILD).put("started_at_ms",1000)
                .put("witness_expected",true);
        var event = DiagnosticsProcessExitReporter.event(context.getPackageName(),owner,info,Map.of());
        boolean linked;
        try {
            scanned.setBoolean(null, false);
            linked = DiagnosticsProcessExitReporter.handledLocally(context,owner,info,event);
        } finally {
            scanned.setBoolean(null, previousScan);
        }
        JSONObject durable = new JSONObject(new String(Files.readAllBytes(file.toPath()),
                java.nio.charset.StandardCharsets.UTF_8));
        assertEquals("process_ended_without_result", durable.getString("interruption"));
        assertTrue(durable.getBoolean("end_time_known"));
        assertTrue(linked);
        var attempt = AppDiagnostics.prepareCachedForSend(SyncAttemptDiagnostics.event(durable,"interrupted"));
        Map<?,?> evidence = (Map<?,?>) attempt.getContexts().get("sync_attempt");
        assertEquals("cached", evidence.get("exit_category"));
        assertEquals(3, ((Number)evidence.get("exit_reason")).intValue());
        assertEquals(400, ((Number)evidence.get("exit_importance")).intValue());
        assertEquals(2000L, ((Number)evidence.get("ended_ms")).longValue());
        assertFalse(evidence.toString().contains("synthetic-secret"));
        assertEquals(id.replace("-",""),attempt.getEventId().toString());
    }
}
