package com.nextgis.mobile.util;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Map;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPInputStream;

import io.sentry.Sentry;
import io.sentry.SentryEvent;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(application = android.app.Application.class, sdk = 34)
public class SyncAttemptDiagnosticsTest {
    @Test public void immediateUploadKeepsBothConfirmationsAndFirstLayerFailure() throws Exception {
        JSONObject record = new JSONObject();
        SyncAttemptDiagnostics.countConfirmation(record,"feature_confirmed");
        SyncAttemptDiagnostics.countConfirmation(record,"upload_incomplete");
        SyncAttemptDiagnostics.countConfirmation(record,"attachment_confirmed");
        SyncAttemptDiagnostics.countConfirmation(record,"feature_confirmed");
        assertEquals(2, record.getLong("features_confirmed"));
        assertEquals(1, record.getLong("attachments_confirmed"));
        android.content.SyncResult total = new android.content.SyncResult();
        android.content.SyncResult first = new android.content.SyncResult();
        first.stats.numAuthExceptions = 1;
        ProjectSyncRunner.aggregate(total,first);
        android.content.SyncResult next = new android.content.SyncResult();
        next.stats.numInserts = 1;
        ProjectSyncRunner.aggregate(total,next);
        assertEquals(1,total.stats.numAuthExceptions);
        assertEquals(1,total.stats.numInserts);
        assertEquals("partial",SyncAttemptDiagnostics.outcome(false,total.hasError(),total.stats.numInserts > 0));
    }

    @Test public void compactCausesSurviveLargeProjectSnapshotsInOriginalOrder() throws Exception {
        JSONObject record = new JSONObject().put("attempt_id", java.util.UUID.randomUUID().toString())
                .put("outcome", "failed").put("current_pair", new JSONObject().put("data", "x".repeat(24000)));
        for (int code : new int[]{503,403,422}) SyncAttemptDiagnostics.addWarning(record,
                new JSONObject().put("phase","exchange").put("http_status",code).put("request_id","req-" + code));
        SentryEvent result = AppDiagnostics.sanitize(SyncAttemptDiagnostics.event(record, "failed"));
        Map<?, ?> attempt = (Map<?, ?>) result.getContexts().get("sync_attempt");
        assertEquals(3, attempt.get("warnings"));
        java.util.List<?> causes = (java.util.List<?>) attempt.get("warning_causes");
        assertEquals(3, causes.size());
        int index = 0;
        for (int code : new int[]{503,403,422}) {
            Map<?, ?> cause = (Map<?, ?>) causes.get(index++);
            assertEquals(code, cause.get("http_status"));
            assertEquals("req-" + code, cause.get("request_id"));
        }
        assertEquals(503, ((Map<?, ?>) attempt.get("first_warning")).get("http_status"));
        assertEquals(422, ((Map<?, ?>) attempt.get("last_warning")).get("http_status"));
    }

    @Test public void resultSeparatesNoWorkPartialFailureAndInterruption() {
        assertEquals("success", SyncAttemptDiagnostics.outcome(false, false, false));
        assertEquals("failed", SyncAttemptDiagnostics.outcome(false, true, false));
        assertEquals("partial", SyncAttemptDiagnostics.outcome(false, true, true));
        assertEquals("interrupted", SyncAttemptDiagnostics.outcome(true, false, true));
    }

    @Test public void baseServerKeepsTenantPathAndDropsCredentialsQueryAndFragment() {
        assertEquals("https://ngw.example:8443/tenant", SyncAttemptDiagnostics.serverAddress(
                "https://user:secret@ngw.example:8443/tenant?token=secret#fragment"));
        assertNull(SyncAttemptDiagnostics.serverAddress("invalid address"));
        assertNull(SyncAttemptDiagnostics.serverAddress("file:///sdcard/foo"));
    }

    @Test public void cachedReplayRetainsOriginalAccountServerBuildAndStableEventId() throws Exception {
        String id = "745d8452-47d9-4fdb-9eab-d11a7935512a";
        JSONObject record = new JSONObject()
                .put("attempt_id", id).put("process_instance", "private")
                .put("package", "com.nextgis.mobile").put("build", 231).put("version", "3.1.2.99")
                .put("revision", "original_revision").put("ended_ms", 12000)
                .put("fill_failure", new JSONObject().put("phase", "fill_failed")
                        .put("http_status", 503).put("attempt", 3))
                .put("accounts", new JSONArray()
                        .put(new JSONObject().put("ngw_login", "same").put("ngw_server", "https://one.example"))
                        .put(new JSONObject().put("ngw_login", "same").put("ngw_server", "https://two.example")))
                .put("last_failure", new JSONObject().put("resource_id", 41)
                        .put("account", new JSONObject().put("ngw_login", "same").put("ngw_server", "https://two.example")));
        SentryEvent event = SyncAttemptDiagnostics.event(record, "partial");
        SentryEvent replay = AppDiagnostics.prepareCachedForSend(SyncAttemptDiagnostics.event(
                new JSONObject(record.toString()), "partial"));
        assertEquals(event.getEventId(), replay.getEventId());
        assertEquals(event.getEventId(), SyncAttemptDiagnostics.event(record, "stalled").getEventId());
        assertFalse(SyncAttemptDiagnostics.reportable(new JSONObject(), "success"));
        assertTrue(SyncAttemptDiagnostics.reportable(new JSONObject().put("warnings",1), "success"));
        assertTrue(SyncAttemptDiagnostics.reportable(new JSONObject().put("stall_observed",true), "success"));
        assertEquals(io.sentry.SentryLevel.WARNING,SyncAttemptDiagnostics.event(record, "success").getLevel());
        assertEquals(event.getEventId(),SyncAttemptDiagnostics.event(record, "success").getEventId());
        assertEquals("com.nextgis.mobile@3.1.2.99+231", replay.getRelease());
        assertEquals("original_revision", replay.getTag("source_revision"));
        Map<?, ?> context = (Map<?, ?>) replay.getContexts().get("sync_attempt");
        assertEquals(id, context.get("attempt_id"));
        assertEquals("partial", context.get("outcome"));
        assertEquals(Map.of("phase", "fill_failed", "http_status", 503, "attempt", 3), context.get("fill_failure"));
        assertEquals(java.util.List.of(Map.of("ngw_login", "same", "ngw_server", "https://one.example"),
                Map.of("ngw_login", "same", "ngw_server", "https://two.example")), context.get("accounts"));
        assertEquals(41, ((Map<?, ?>) context.get("last_failure")).get("resource_id"));
        assertFalse(context.containsKey("process_instance"));
    }

    @Test public void interruptedAttemptUsesExistingTransportAndOriginalAccountSnapshot() throws Exception {
        android.content.Context app = RuntimeEnvironment.getApplication();
        String id = "d7be9fcf-263d-48ef-983e-455af899f976";
        java.io.File dir = new java.io.File(app.getFilesDir(), "sync-diagnostic-attempts");
        assertTrue(dir.isDirectory() || dir.mkdirs());
        java.io.File file = new java.io.File(dir, id + ".json");
        JSONObject previous = new JSONObject().put("attempt_id", id)
                .put("process_instance", "previous-process").put("checkpoint_ms", 20000)
                .put("package", "com.nextgis.mobile").put("build", 231).put("version", "3.1.2.99")
                .put("stage", "download").put("pairs_completed", 1)
                .put("current_pair", new JSONObject().put("project_uid", "synthetic-project")
                        .put("account", new JSONObject().put("ngw_login", "second-account")
                                .put("ngw_server", "https://second.example")));
        Files.write(file.toPath(), previous.toString().getBytes(StandardCharsets.UTF_8));

        SyncAttemptDiagnostics.recoverPriorProcesses(app);
        JSONObject recovered = new JSONObject(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
        assertEquals("interrupted", recovered.getString("outcome"));
        assertFalse(recovered.getBoolean("end_time_known"));

        try (ServerSocket receiver = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
            receiver.setSoTimeout(10_000);
            FutureTask<String> received = new FutureTask<>(() -> acceptEnvelope(receiver));
            Thread thread = new Thread(received, "test-diagnostic-endpoint");
            thread.setDaemon(true);
            thread.start();
            Sentry.init(options -> {
                options.setDsn("http://synthetic@127.0.0.1:" + receiver.getLocalPort() + "/1");
                options.setEnableExternalConfiguration(false);
                options.setEnableUncaughtExceptionHandler(false);
                options.setCacheDirPath(new java.io.File(app.getFilesDir(), "test-envelopes").getAbsolutePath());
                options.setTransportFactory(DiagnosticsTransport::new);
                options.setBeforeSend((event, hint) -> AppDiagnostics.sanitize(event));
            });
            SyncAttemptDiagnostics.replay(app);
            String envelope = received.get(12, TimeUnit.SECONDS);
            assertTrue(envelope.contains(id.replace("-", "")));
            assertTrue(envelope.contains("process_ended_without_result"));
            assertTrue(envelope.contains("second-account"));
            assertTrue(envelope.contains("https://second.example"));
            Sentry.flush(5000);
            assertFalse(file.exists());
        } finally {
            Sentry.close();
        }
    }

    private static String acceptEnvelope(ServerSocket receiver) throws IOException {
        try (Socket client = receiver.accept()) {
            client.setSoTimeout(10_000);
            BufferedInputStream input = new BufferedInputStream(client.getInputStream());
            assertEquals("POST /api/1/envelope/ HTTP/1.1", asciiLine(input));
            int length = 0;
            for (String header = asciiLine(input); !header.isEmpty(); header = asciiLine(input)) {
                if (header.toLowerCase(java.util.Locale.ROOT).startsWith("content-length:"))
                    length = Integer.parseInt(header.substring(header.indexOf(':') + 1).trim());
            }
            assertTrue(length > 0);
            byte[] compressed = new byte[length];
            new java.io.DataInputStream(input).readFully(compressed);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(compressed))) {
                byte[] buffer = new byte[4096];
                for (int count; (count = gzip.read(buffer)) != -1;) output.write(buffer, 0, count);
            }
            client.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Length: 0\r\n"
                    + "Connection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static String asciiLine(BufferedInputStream input) throws IOException {
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        for (int value; (value = input.read()) != -1;) {
            if (value == '\n') return line.toString("US-ASCII").trim();
            line.write(value);
        }
        throw new IOException("Request header ended prematurely");
    }
}
