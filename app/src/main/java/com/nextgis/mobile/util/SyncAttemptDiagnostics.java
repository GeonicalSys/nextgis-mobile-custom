package com.nextgis.mobile.util;

import android.accounts.Account;
import android.content.Context;
import android.content.SyncResult;
import android.os.Build;
import android.os.Process;
import android.os.SystemClock;
import android.util.AtomicFile;
import android.util.Log;

import com.hypertrack.hyperlog.HyperLog;
import com.nextgis.maplib.api.IGISApplication;
import com.nextgis.maplib.api.ILayer;
import com.nextgis.maplib.api.INGWLayer;
import com.nextgis.maplib.map.MapContentProviderHelper;
import com.nextgis.maplib.map.NGWVectorLayer;
import com.nextgis.maplib.util.Constants;
import com.nextgis.maplib.util.DatabaseContext;
import com.nextgis.maplib.util.FeatureChanges;
import com.nextgis.maplib.util.NetworkUtil;
import com.nextgis.maplib.util.NgwSyncProgress;
import com.nextgis.maplib.util.UploadOperationJournal;
import com.nextgis.mobile.BuildConfig;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import io.sentry.Sentry;
import io.sentry.SentryEvent;
import io.sentry.SentryLevel;
import io.sentry.hints.DiskFlushNotification;
import io.sentry.protocol.Message;
import io.sentry.protocol.SentryId;
import io.sentry.util.HintUtils;

/** Records the runner's observed result independently of the queue that owns user edits. */
public final class SyncAttemptDiagnostics {
    private static final String TAG = "SyncAttemptDiagnostics";
    private static final int EXAMPLES = 5;
    private static final java.util.Map<String,Long> submitting = new java.util.HashMap<>();
    private static final long STALL_MS = TimeUnit.MINUTES.toMillis(15);
    private static final ScheduledThreadPoolExecutor IO = new ScheduledThreadPoolExecutor(1, task -> {
        Thread thread = new Thread(task, "sync-diagnostics");
        thread.setDaemon(true);
        return thread;
    });
    private static final Object FILE_LOCK = new Object();
    private static final String PROCESS = UUID.randomUUID().toString();
    private static boolean priorProcessesScanned;

    static { IO.setRemoveOnCancelPolicy(true); }

    private final Context context;
    private final long started = SystemClock.elapsedRealtime();
    private final UUID id = UUID.randomUUID();
    private final AtomicFile file;
    private final JSONObject record = new JSONObject();
    private final Map<String, JSONObject> accounts = new HashMap<>();
    private final Map<String, Long> initialQueues = new HashMap<>();
    private final Map<String, Long> initialBoundaries = new HashMap<>();
    private final ScheduledFuture<?> watchdog;
    private long progressed = started;
    private int lastProgress;
    private boolean stalled;
    private boolean finished;
    private int completed;
    private int failed;
    private int planned;
    private int failureExamples;
    private int featuresConfirmed;
    private int attachmentsConfirmed;
    private int retryObservations;
    private boolean exchanged;

    private SyncAttemptDiagnostics(Context context, List<Account> selected, String source, String scope) {
        this.context = context.getApplicationContext();
        File dir = directory(context);
        this.file = new AtomicFile(new File(dir, id + ".json"));
        put(record, "attempt_id", id.toString());
        put(record, "process_instance", PROCESS);
        put(record, "process_pid", Process.myPid());
        put(record, "started_ms", System.currentTimeMillis());
        put(record, "source", source);
        put(record, "scope", scope);
        put(record, "version", BuildConfig.VERSION_NAME);
        put(record, "build", BuildConfig.VERSION_CODE);
        put(record, "package", context.getPackageName());
        put(record, "revision", BuildConfig.SOURCE_REVISION);
        put(record, "brand", BuildConfig.FLAVOR);
        put(record, "model", Build.MODEL);
        put(record, "android_sdk", Build.VERSION.SDK_INT);
        put(record, "accounts_selected", selected.size());
        put(record, "preceding_attempt_id", context.getSharedPreferences(TAG, Context.MODE_PRIVATE)
                .getString("last_attempt", null));
        JSONArray examples = new JSONArray();
        IGISApplication app = (IGISApplication) this.context;
        for (Account account : selected) {
            JSONObject identity = accountIdentity(app, account);
            accounts.put(account.name, identity);
            if (examples.length() < EXAMPLES) examples.put(identity);
        }
        put(record, "accounts", examples);
        put(record, "account_examples_omitted", selected.size() - examples.length());
        stage("prepare_queue");
        DiagnosticsExitStats.started(context);
        watchdog = IO.scheduleWithFixedDelay(this::watch, 30, 30, TimeUnit.SECONDS);
    }

    public static com.nextgis.maplibui.mapui.LocalChangesWorker.UploadTally immediateUpload(Context context) {
        SyncAttemptDiagnostics diagnostic = start(context, java.util.Collections.emptyList(),
                "pending_changes", "project_upload");
        return new com.nextgis.maplibui.mapui.LocalChangesWorker.UploadTally() {
            @Override public synchronized void observe(ILayer layer, String phase, int status, String request,
                    int attempt, Throwable error) {
                super.observe(layer, phase, status, request, attempt, error);
                if (diagnostic != null) diagnostic.observeLayer(layer,phase,status,request,attempt,error);
            }

            @Override public void recovery(com.nextgis.maplib.util.SyncWorkspaceSession.Recovery step) {
                if (diagnostic != null) diagnostic.recovery(step);
            }

            private final SyncResult total = new SyncResult();
            @Override public synchronized void layerResult(SyncResult part) {
                ProjectSyncRunner.aggregate(total,part);
            }

            @Override public synchronized void finishUpload(boolean complete, boolean interrupted) {
                if (diagnostic != null) diagnostic.finish(total, !complete || total.hasError(), interrupted);
            }
        };
    }

    static SyncAttemptDiagnostics start(Context context, List<Account> accounts, String source, String scope) {
        try {
            recoverPriorProcesses(context);
            return new SyncAttemptDiagnostics(context, accounts, source, scope);
        } catch (RuntimeException error) {
            Log.w(TAG, "Cannot open sync diagnostic record", error);
            return null;
        }
    }

    static JSONObject accountIdentity(IGISApplication app, Account account) {
        JSONObject identity = new JSONObject();
        put(identity, "account", clip(account.name));
        try {
            String login = app.getAccountLogin(account);
            if (login == null) put(identity, "login_state", "unavailable");
            else put(identity, "ngw_login", clip(login));
            String server = serverAddress(app.getAccountUrl(account));
            if (server == null) put(identity, "server_state", "missing_or_invalid");
            else put(identity, "ngw_server", clip(server));
        } catch (RuntimeException error) {
            put(identity, "lookup_error", error.getClass().getSimpleName());
        }
        return identity;
    }

    static String serverAddress(String value) {
        if (value == null) return null;
        try {
            URI uri = new URI(value);
            if (uri.getHost() == null || !("http".equalsIgnoreCase(uri.getScheme())
                    || "https".equalsIgnoreCase(uri.getScheme()))) return null;
            return new URI(uri.getScheme(), null, uri.getHost(), uri.getPort(),
                    uri.getPath(), null, null).toString();
        } catch (java.net.URISyntaxException error) {
            return null;
        }
    }

    synchronized void plan(List<ProjectSyncRunner.Target> projects, int accountCount) {
        com.nextgis.maplib.util.FieldTrace.event("sync.plan","op",System.identityHashCode(this),"projects",projects.size(),"accounts",accountCount);
        planned = projects.size() * accountCount;
        put(record, "projects_selected", projects.size());
        JSONArray examples = new JSONArray();
        for (int i = 0; i < Math.min(EXAMPLES, projects.size()); i++)
            examples.put(projectIdentity(projects.get(i)));
        put(record, "projects", examples);
        put(record, "project_examples_omitted", projects.size() - examples.length());
        put(record, "pairs_planned", planned);
        put(record, "pairs_without_result", planned);
        stage("persist_queue");
    }

    synchronized void queued() {
        stage("queue_persisted");
    }

    synchronized void completingProject() {
        stage("persist_project_completion");
    }

    void projectCompleted(ProjectSyncRunner.Target target, java.util.Set<String> requiredAccounts) {
        try {
            java.util.Set<String> pairs = new java.util.HashSet<>();
            for (String account : requiredAccounts) pairs.add(pairId(target.key(), account).toString());
            DiagnosticsExitStats.recovered(context, pairs);
        } catch (RuntimeException unavailable) {
            Log.w(TAG, "Cannot record recovery statistics");
        }
    }

    synchronized void project(ProjectSyncRunner.Target project) {
        record.remove("current_pair");
        record.remove("current_layer");
        put(record, "current_project", projectIdentity(project));
        stage("prepare_project");
    }

    synchronized void account(ProjectSyncRunner.Target project, Account account,
                              MapContentProviderHelper map, String layerPath) {
        JSONObject pair = projectIdentity(project);
        featuresConfirmed = 0;
        attachmentsConfirmed = 0;
        retryObservations = 0;
        put(pair, "account", accounts.get(account.name));
        put(pair, "pair_id", pairId(project.key(), account.name).toString());
        put(record, "current_pair", pair);
        put(pair, "before", safelyReadLayers(map, account, layerPath, true));
        stage("exchange");
    }

    static boolean reportable(JSONObject record, String outcome) {
        return !"success".equals(outcome) || record.optBoolean("stall_observed")
                || record.optInt("warnings") > 0 || record.has("fill_failure") || record.has("exception_type");
    }

    private void warning(JSONObject observation) {
        addWarning(record, observation);
    }

    static void addWarning(JSONObject record, JSONObject observation) {
        int count = record.optInt("warnings") + 1;
        put(record, "warnings", count);
        if (count == 1) put(record, "first_warning", observation);
        put(record, "last_warning", observation);
        // The large per-project snapshots can exhaust the envelope budget. Keep a
        // compact ordered history of causes before them, including intermediate refusals.
        JSONArray causes = record.optJSONArray("warning_causes");
        if (causes == null) {
            causes = new JSONArray();
            put(record, "warning_causes", causes);
        }
        if (causes.length() < 8) {
            JSONObject reason = new JSONObject();
            for (String key : new String[]{"phase", "http_status", "transport_code", "resource_id",
                    "request_id", "request_attempt", "exception_type", "decision", "operation_id"}) {
                if (observation.has(key)) put(reason, key, observation.opt(key));
            }
            causes.put(reason);
        } else {
            put(record, "warnings_omitted", count - causes.length());
        }
    }

    synchronized void recovery(com.nextgis.maplib.util.SyncWorkspaceSession.Recovery step) {
        if (finished) return;
        JSONObject data = new JSONObject();
        put(data,"operation_id",step.operationId);
        put(data,"operation",step.operation);
        put(data,"resource_id",step.resource);
        put(data,"feature_id",step.feature);
        if (step.file >= 0) put(data,"attachment_id",step.file);
        put(data,"decision",step.decision);
        if (step.remote >= 0) put(data,"server_id",step.remote);
        if (step.fields >= 0) put(data,"equal_fields",step.fields);
        if (step.files >= 0) put(data,"equal_files",step.files);
        JSONArray decisions = record.optJSONArray("recovery_decisions");
        if (decisions == null) {
            decisions = new JSONArray();
            put(record,"recovery_decisions", decisions);
        }
        decisions.put(data);
        warning(data);
        save();
    }

    static void countConfirmation(JSONObject record, String phase) {
        String key;
        if ("feature_confirmed".equals(phase)) key = "features_confirmed";
        else if ("attachment_confirmed".equals(phase)) key = "attachments_confirmed";
        else return;
        put(record, key, record.optLong(key) + 1);
    }

    synchronized void observeLayer(ILayer layer, String phase, int status, String requestId,
                                   int attempt, Throwable error) {
        if (finished) return;
        JSONObject pair = record.optJSONObject("current_pair");
        if (com.nextgis.maplib.util.FieldTrace.active() && !"layer_progress".equals(phase)) com.nextgis.maplib.util.FieldTrace.event("sample.sync_layer","op",System.identityHashCode(this),
                "phase",phase,"status",status,"attempt",attempt,"failed",error!=null);
        if ("layer_progress".equals(phase)) {
            progressed = SystemClock.elapsedRealtime();
            return;
        }
        if ("feature_confirmed".equals(phase) || "attachment_confirmed".equals(phase)) {
            if ("feature_confirmed".equals(phase)) featuresConfirmed++;
            else attachmentsConfirmed++;
            countConfirmation(record, phase);
            if (pair != null) setConfirmed(pair);
            exchanged = true;
            progressed = SystemClock.elapsedRealtime();
            if (System.currentTimeMillis() - record.optLong("checkpoint_ms") >= 10_000) save();
            return;
        }
        JSONObject observation = new JSONObject();
        put(observation, "phase", phase);
        if (layer != null) put(observation, "layer", clip(layer.getName()));
        if (layer instanceof INGWLayer) {
            put(observation, "resource_id", ((INGWLayer) layer).getRemoteId());
            put(observation, "layer_account", clip(((INGWLayer) layer).getAccountName()));
        }
        if (layer instanceof NGWVectorLayer)
            put(observation, "sync_direction", ((NGWVectorLayer) layer).getSyncDirection());
        if (status >= 100) put(observation, "http_status", status);
        else if (status >= 0) put(observation, "transport_code", status);
        if (requestId != null && requestId.matches("[a-zA-Z0-9._:-]{1,128}"))
            put(observation, "request_id", requestId);
        if (attempt > 0) put(observation, "request_attempt", attempt);
        if (error != null) {
            put(observation, "exception_type", error.getClass().getName());
            put(observation, "stack", stack(error));
        }
        boolean problem = error != null || status >= 400 || status >= 0 && status < 100
                || status == 206 || attempt > 1 || "deferred_retry".equals(phase)
                || "upload_incomplete".equals(phase) || "review_required".equals(phase)
                || "policy_repaired".equals(phase) || phase != null && phase.startsWith("fill_");
        if (problem) warning(observation);
        put(record, "current_layer", observation);
        // A later layer or a generic "unfinished import" must not erase the refusal's origin.
        if (phase != null && phase.startsWith("fill_")) {
            JSONObject fill = new JSONObject();
            put(fill, "phase", phase);
            if (status >= 100 && status <= 599) put(fill, "http_status", status);
            if (attempt > 0) put(fill, "attempt", attempt);
            if (error != null) put(fill, "exception_type", error.getClass().getName());
            put(record, "fill_failure", fill);
        }
        if (pair != null && (status >= 0 || error != null)) {
            put(pair, "last_network_failure", observation);
            put(pair, "network_at_failure", networkAvailable(context));
        }
        if (attempt > 1 || "deferred_retry".equals(phase)) retryObservations++;
        if ("download_applied".equals(phase)) exchanged = true;
        if (pair != null) put(pair, "retry_observations", retryObservations);
        long now = SystemClock.elapsedRealtime();
        progressed = now;
        put(record, "stage", phase);
        put(record, "elapsed_ms", now - started);
        if (problem || status >= 0 || System.currentTimeMillis() - record.optLong("checkpoint_ms") >= 2000)
            save();
    }

    private void setConfirmed(JSONObject pair) {
        put(pair, "features_confirmed", featuresConfirmed);
        put(pair, "attachments_confirmed", attachmentsConfirmed);
    }

    synchronized void accountResult(Account account, MapContentProviderHelper map, String layerPath,
                                    SyncResult result, int reasons, boolean complete, boolean pendingOnly) {
        JSONObject pair = record.optJSONObject("current_pair");
        if (pair == null) return;
        setConfirmed(pair);
        JSONObject after = safelyReadLayers(map, account, layerPath, false);
        put(pair, "after", after);
        if (pendingOnly && after.optBoolean("ready_remainder_outside_initial_scope")) complete = true;
        put(pair, "result", complete ? "completed" : "incomplete");
        com.nextgis.maplib.util.FieldTrace.event(complete?"sync.account_complete":"warning.sync_incomplete","op",System.identityHashCode(this),
                "flags",reasons,"features",featuresConfirmed,"attachments",attachmentsConfirmed);
        put(pair, "failure_flags", complete ? 0 : reasons);
        put(pair, "sync_stats", stats(result));
        if (complete) {
            completed++;
            addExample("completed_pairs", pair, completed);
        } else {
            failed++;
            addExample("failed_pairs", pair, ++failureExamples);
            put(record, "last_failure", pair);
        }
        put(record, "pairs_completed", completed);
        put(record, "pairs_failed", failed);
        put(record, "pairs_without_result", Math.max(0, planned - completed - failed));
        stage("pair_finished");
    }

    synchronized void error(Throwable error) {
        put(record, "exception_type", error.getClass().getName());
        put(record, "stack", stack(error));
        if (error instanceof SyncRecoveryJournal.PersistenceFailure)
            put(record, "sync_journal", new JSONObject(((SyncRecoveryJournal.PersistenceFailure) error).diagnostics));
        save();
    }

    private static JSONArray stack(Throwable error) {
        StackTraceElement[] frames = error.getStackTrace();
        JSONArray stack = new JSONArray();
        for (int i = 0; i < Math.min(12, frames.length); i++) stack.put(clip(frames[i].toString()));
        return stack;
    }

    synchronized void stage(String stage) {
        com.nextgis.maplib.util.FieldTrace.event("sync.stage","op",System.identityHashCode(this),"phase",stage);
        put(record, "stage", stage);
        progressed = SystemClock.elapsedRealtime();
        put(record, "elapsed_ms", progressed - started);
        save();
        HyperLog.i(Constants.TAG, "NGW sync attempt=" + id + " stage=" + stage);
    }

    synchronized void finish(SyncResult result, boolean failure, boolean interrupted) {
        if (finished) return;
        finished = true;
        watchdog.cancel(false);
        String outcome = outcome(interrupted, failure || failed > 0 || completed < planned,
                exchanged
                        || result.stats.numInserts + result.stats.numUpdates + result.stats.numDeletes > 0);
        put(record, "outcome", outcome);
        com.nextgis.maplib.util.FieldTrace.event("sync.result","op",System.identityHashCode(this),"result",outcome,
                "planned",planned,"completed",completed,"failed",failed,"features",featuresConfirmed,"attachments",attachmentsConfirmed);
        if (interrupted) put(record, "interruption", "cancel_requested");
        put(record, "ended_ms", System.currentTimeMillis());
        put(record, "elapsed_ms", SystemClock.elapsedRealtime() - started);
        put(record, "stats", stats(result));
        put(record, "network_available_at_end", networkAvailable(context));
        rememberPrevious(context, record);
        HyperLog.i(Constants.TAG, "NGW sync attempt=" + id + " outcome=" + outcome);
        if (!reportable(record, outcome)) {
            save(); // A crash before deleting a successful record must not create an incident.
            synchronized (FILE_LOCK) { file.delete(); }
            return;
        }
        if (save()) IO.execute(() -> replay(context));
        else IO.execute(() -> capture(record, outcome, file::delete, false));
    }

    synchronized void abandon() {
        // A fatal exception leaves its last durable state for recovery on next startup.
        finished = true;
        watchdog.cancel(false);
    }

    static String outcome(boolean interrupted, boolean failed, boolean madeProgress) {
        if (interrupted) return "interrupted";
        if (!failed) return "success";
        return madeProgress ? "partial" : "failed";
    }

    private synchronized void watch() {
        if (finished) return;
        try {
            int now = NgwSyncProgress.snapshot().done;
            if (now != lastProgress) {
                lastProgress = now;
                progressed = SystemClock.elapsedRealtime();
                put(record, "last_progress", now);
                put(record, "elapsed_ms", progressed - started);
                save();
            } else if (!stalled && SystemClock.elapsedRealtime() - progressed >= STALL_MS) {
                stalled = true;
                put(record, "stall_observed", true);
                save();
                // Keep the stall in this attempt. Finish or process recovery submits the sole event.
            }
        } catch (RuntimeException error) {
            Log.w(TAG, "Cannot checkpoint sync progress", error);
        }
    }

    static void replayAsync(Context context) {
        if (context != null) IO.execute(() -> replay(context.getApplicationContext()));
    }

    static void replay(Context context) {
        if (!Sentry.isEnabled()) return;
        recoverPriorProcesses(context);
        synchronized (FILE_LOCK) {
            try {
                File[] files = directory(context).listFiles((dir, name) -> name.endsWith(".json"));
                if (files == null) return;
                for (File path : files) replayRecord(new AtomicFile(path));
            } catch (RuntimeException error) {
                Log.w(TAG, "Cannot replay sync diagnostics", error);
            }
        }
    }

    private static void replayRecord(AtomicFile file) {
        try {
            JSONObject previous = read(file);
            String outcome = previous.optString("outcome");
            if (!reportable(previous, outcome)) {
                file.delete();
            } else if (!outcome.isEmpty()) {
                capture(previous, outcome, file::delete, true);
            }
        } catch (Exception error) {
            Log.w(TAG, "Cannot replay a sync diagnostic record", error);
        }
    }

    static void recoverPriorProcesses(Context context) {
        synchronized (FILE_LOCK) {
            if (priorProcessesScanned) return;
            File[] paths = directory(context).listFiles((dir, name) -> name.endsWith(".json"));
            if (paths != null) for (File path : paths) {
                AtomicFile file = new AtomicFile(path);
                try {
                    JSONObject previous = read(file);
                    if (PROCESS.equals(previous.optString("process_instance"))) continue;
                    if (!previous.optString("outcome").isEmpty()) {
                        // Repair a crash between writing an interruption and linking its OS record.
                        DiagnosticsExitStats.interrupted(context, previous);
                        continue;
                    }
                    put(previous, "outcome", "interrupted");
                    put(previous, "interruption", "process_ended_without_result");
                    put(previous, "end_time_known", false);
                    recordExit(context, previous);
                    JSONObject pair = previous.optJSONObject("current_pair");
                    if (pair != null) put(previous, "current_pair_in_recovery",
                            journalContains(context, pair.optString("pair_id")));
                    write(file, previous);
                    DiagnosticsExitStats.interrupted(context, previous);
                    rememberPrevious(context, previous);
                } catch (Exception error) {
                    Log.w(TAG, "Cannot recover interrupted sync diagnostic record", error);
                }
            }
            priorProcessesScanned = true;
        }
    }

    private static void recordExit(Context context, JSONObject previous) {
        if (Build.VERSION.SDK_INT < 30) return;
        try {
            android.app.ActivityManager manager = context.getSystemService(android.app.ActivityManager.class);
            int pid = previous.optInt("process_pid");
            if (manager == null || pid <= 0) return;
            for (android.app.ApplicationExitInfo info : manager.getHistoricalProcessExitReasons(
                    context.getPackageName(), pid, 4)) {
                if (info.getPid() == pid && info.getTimestamp() >= previous.optLong("checkpoint_ms")
                        && context.getPackageName().equals(info.getProcessName())) {
                    put(previous, "exit_reason", info.getReason());
                    put(previous, "exit_status", info.getStatus());
                    put(previous, "ended_ms", info.getTimestamp());
                    put(previous, "end_time_known", true);
                    if (DiagnosticsExitPolicy.candidate(info.getReason())) {
                        put(previous, "exit_importance", info.getImportance());
                        put(previous, "exit_category", DiagnosticsProcessExitReporter.category(info));
                        put(previous, "exit_pss_kib", info.getPss());
                        put(previous, "exit_rss_kib", info.getRss());
                    }
                    break;
                }
            }
        } catch (RuntimeException ignored) {
            // The last checkpoint still identifies where the attempt stopped.
        }
    }

    private static void rememberPrevious(Context context, JSONObject attempt) {
        try {
            android.content.SharedPreferences prefs = context.getSharedPreferences(TAG, Context.MODE_PRIVATE);
            long startedAt = attempt.optLong("started_ms");
            if (startedAt >= prefs.getLong("last_started", 0)) prefs.edit()
                    .putLong("last_started", startedAt).putString("last_attempt", attempt.optString("attempt_id"))
                    .apply();
        } catch (RuntimeException ignored) {
            // A missing link cannot affect synchronisation or event delivery.
        }
    }

    private static String journalContains(Context context, String id) {
        try {
            JSONArray journal = SyncRecoveryJournal.load(context);
            for (int i = 0; i < journal.length(); i++) {
                JSONObject entry = journal.getJSONObject(i);
                if (id.equals(pairId(entry.getString("target"), entry.getString("account")).toString()))
                    return "pending_at_read";
            }
            return "not_pending_at_read";
        } catch (Exception error) {
            return "unavailable";
        }
    }

    private static void capture(JSONObject record, String outcome, Runnable ack, boolean journaled) {
        try {
            SentryEvent event = event(record, outcome);
            String key = event.getEventId().toString();
            long now = SystemClock.elapsedRealtime();
            synchronized (FILE_LOCK) {
                submitting.entrySet().removeIf(item -> now - item.getValue() >= 60000);
                if (submitting.containsKey(key)) return;
                submitting.put(key, now);
            }
            Runnable persisted = () -> {
                synchronized (FILE_LOCK) {
                    ack.run();
                    submitting.remove(key);
                }
            };
            // A saved attempt has exactly one durable retry owner. If its last
            // checkpoint failed, fall back to ordinary SDK envelope persistence.
            Object delivery = journaled ? new PendingAttempt(event.getEventId(), persisted)
                    : new Persisted(event.getEventId(), persisted);
            Sentry.captureEvent(event, HintUtils.createWithTypeCheckHint(delivery));
        } catch (RuntimeException error) {
            Log.w(TAG, "Cannot submit sync diagnostic event", error);
        }
    }

    static SentryEvent event(JSONObject record, String outcome) {
        SentryEvent event = new SentryEvent();
        String attempt = record.optString("attempt_id");
        UUID eventId = UUID.fromString(attempt);
        event.setEventId(new SentryId(eventId));
        event.setTimestamp(new Date(record.optLong("ended_ms", record.optLong("checkpoint_ms"))));
        event.setLevel("stalled".equals(outcome) || "success".equals(outcome) ? SentryLevel.WARNING : SentryLevel.ERROR);
        event.setTag("operation", "SYNC");
        event.setTag("failure_kind", "sync_attempt");
        event.setTag("sync_outcome", outcome);
        event.setTag("brand", record.optString("brand"));
        event.setTag("source_revision", record.optString("revision"));
        event.setRelease(record.optString("package") + "@" + record.optString("version") + "+" + record.optInt("build"));
        event.setFingerprints(java.util.Arrays.asList("ngw-sync-attempt", outcome));
        Message message = new Message();
        message.setFormatted("NGW synchronization " + outcome);
        event.setMessage(message);
        Map<String, Object> context = new LinkedHashMap<>();
        for (String key : new String[]{"attempt_id", "source", "scope", "stage", "interruption",
                "outcome", "warnings", "warnings_omitted", "warning_causes", "first_warning", "last_warning",
                "exit_reason", "exit_status", "ended_ms", "end_time_known", "exit_importance",
                "exit_category", "exit_pss_kib", "exit_rss_kib",
                "elapsed_ms", "started_ms", "pairs_planned", "pairs_completed", "pairs_failed", "pairs_without_result",
                "network_available_at_end", "current_pair_in_recovery", "exception_type", "stats",
                "sync_journal", "fill_failure", "last_failure", "current_layer", "current_project", "current_pair", "accounts"}) {
            if (record.has(key)) context.put(key, jsonValue(record.opt(key)));
        }
        jsonMap(record).forEach(context::putIfAbsent);
        context.remove("process_instance");
        context.remove("process_pid");
        context.put("outcome", outcome);
        event.getContexts().put("sync_attempt", context);
        return event;
    }

    static final class PendingAttempt {
        private final SentryId id;
        private final Runnable ack;

        PendingAttempt(SentryId id, Runnable ack) {
            this.id = id;
            this.ack = ack;
        }

        void delivered(SentryId sent) {
            if (id.equals(sent)) ack.run();
        }
    }

    private static final class Persisted implements DiskFlushNotification {
        private final SentryId expected;
        private final Runnable ack;

        Persisted(SentryId expected, Runnable ack) {
            this.expected = expected;
            this.ack = ack;
        }

        @Override public void markFlushed() { ack.run(); }
        @Override public boolean isFlushable(SentryId id) { return expected.equals(id); }
        @Override public void setFlushable(SentryId id) {}
    }

    private void addExample(String key, JSONObject pair, int count) {
        JSONArray list = record.optJSONArray(key);
        if (list == null) {
            list = new JSONArray();
            put(record, key, list);
        }
        if (list.length() < EXAMPLES) list.put(pair);
        put(record, key + "_omitted", count - list.length());
    }

    private JSONObject safelyReadLayers(MapContentProviderHelper map, Account account, String layerPath, boolean initial) {
        try {
            return layers(map, account, layerPath, initial);
        } catch (RuntimeException error) {
            JSONObject snapshot = new JSONObject();
            put(snapshot, "snapshot_error", error.getClass().getSimpleName());
            return snapshot;
        }
    }

    private JSONObject layers(MapContentProviderHelper map, Account account, String layerPath, boolean initial) {
        List<INGWLayer> layers = new ArrayList<>();
        MapContentProviderHelper.getLayersByAccount(map, account.name, layers);
        if (initial) {
            initialQueues.clear();
            initialBoundaries.clear();
        }
        JSONArray examples = new JSONArray();
        int counted = 0;
        int unavailable = 0;
        long queued = 0;
        long uncertain = 0;
        boolean hasInitialRemainder = false;
        for (INGWLayer candidate : layers) {
            if (!(candidate instanceof NGWVectorLayer)) continue;
            NGWVectorLayer layer = (NGWVectorLayer) candidate;
            String path = layer.getPath().toString();
            if (layerPath != null && !layerPath.equals(path)) continue;
            if ((layer.getSyncType() & Constants.SYNC_NONE) != 0 || !layer.isRemoteSendAllowed()
                    || layer.isRemoteReadOnly()) continue;
            try {
                android.database.sqlite.SQLiteDatabase db = DatabaseContext.getDatabaseForLayer(layer, true);
                long size = FeatureChanges.getChangeCount(db, layer.getChangeTableName());
                long needsReview = UploadOperationJournal.count(db, layer.getPath().getName(), UploadOperationJournal.UNCERTAIN)
                        + UploadOperationJournal.count(db, layer.getPath().getName(), UploadOperationJournal.SENDING)
                        + UploadOperationJournal.count(db, layer.getPath().getName(), UploadOperationJournal.ACCEPTED);
                counted++;
                queued += size;
                uncertain += needsReview;
                if (initial) {
                    initialQueues.put(path, size);
                    initialBoundaries.put(path, FeatureChanges.getLastChangeRecordId(db, layer.getChangeTableName()));
                } else if (size > 0) {
                    Long boundary = initialBoundaries.get(path);
                    try (android.database.Cursor first = FeatureChanges.getFirstChangeFromRecordId(
                            db, layer.getChangeTableName(), 0)) {
                        hasInitialRemainder |= boundary == null || !first.moveToFirst()
                                || first.getLong(first.getColumnIndexOrThrow(Constants.FIELD_ID)) <= boundary;
                    }
                }
                if (examples.length() >= EXAMPLES || (layerPath == null && size == 0 && needsReview == 0
                        && (initial || initialQueues.getOrDefault(path, 0L) == 0))) continue;
                JSONObject info = new JSONObject();
                put(info, "resource_id", layer.getRemoteId());
                put(info, "layer", clip(layer.getName()));
                put(info, "sync_direction", layer.getSyncDirection());
                put(info, "queued", size);
                put(info, "needs_reconciliation", needsReview);
                if (!initial && initialQueues.containsKey(path)) put(info, "queued_before", initialQueues.get(path));
                examples.put(info);
            } catch (RuntimeException error) {
                unavailable++;
            }
        }
        JSONObject snapshot = new JSONObject();
        put(snapshot, "queued_changes", queued);
        put(snapshot, "receipts_needing_reconciliation", uncertain);
        put(snapshot, "vector_layers_counted", counted);
        put(snapshot, "layers_unavailable", unavailable);
        if (!initial) put(snapshot, "ready_remainder_outside_initial_scope",
                !hasInitialRemainder && unavailable == 0 && uncertain == 0);
        put(snapshot, "layers", examples);
        return snapshot;
    }

    private static JSONObject projectIdentity(ProjectSyncRunner.Target project) {
        JSONObject identity = new JSONObject();
        put(identity, "project_uid", clip(project.uid));
        put(identity, "project_name", clip(project.name));
        return identity;
    }

    private static JSONObject stats(SyncResult result) {
        JSONObject stats = new JSONObject();
        put(stats, "io", result.stats.numIoExceptions);
        put(stats, "auth", result.stats.numAuthExceptions);
        put(stats, "parse", result.stats.numParseExceptions);
        put(stats, "conflicts", result.stats.numConflictDetectedExceptions);
        put(stats, "inserted", result.stats.numInserts);
        put(stats, "updated", result.stats.numUpdates);
        put(stats, "deleted", result.stats.numDeletes);
        put(stats, "skipped_entries", result.stats.numSkippedEntries);
        put(stats, "database_error", result.databaseError);
        put(stats, "too_many_retries", result.tooManyRetries);
        return stats;
    }

    private boolean save() {
        put(record, "checkpoint_ms", System.currentTimeMillis());
        try {
            synchronized (FILE_LOCK) {
                write(file, record);
                return true;
            }
        } catch (Exception error) {
            Log.w(TAG, "Cannot persist sync diagnostic checkpoint", error);
            return false;
        }
    }

    private static void write(AtomicFile file, JSONObject record) throws java.io.IOException {
        FileOutputStream output = file.startWrite();
        try {
            output.write(record.toString().getBytes(StandardCharsets.UTF_8));
            file.finishWrite(output);
        } catch (java.io.IOException | RuntimeException error) {
            file.failWrite(output);
            throw error;
        }
    }

    private static JSONObject read(AtomicFile file) throws java.io.IOException, JSONException {
        return new JSONObject(new String(file.readFully(), StandardCharsets.UTF_8));
    }

    private static File directory(Context context) {
        return new File(context.getFilesDir(), "sync-diagnostic-attempts");
    }

    private static UUID pairId(String target, String account) {
        return UUID.nameUUIDFromBytes((target + "\n" + account).getBytes(StandardCharsets.UTF_8));
    }

    private static String networkAvailable(Context context) {
        try { return new NetworkUtil(context).isNetworkAvailable() ? "yes" : "no"; }
        catch (RuntimeException error) { return "unknown"; }
    }

    private static String clip(String value) {
        return value == null || value.length() <= 240 ? value : value.substring(0, 240);
    }

    private static void put(JSONObject object, String key, Object value) {
        try { object.put(key, value); }
        catch (JSONException error) { Log.w(TAG, "Invalid sync diagnostic field " + key, error); }
    }

    private static Map<String, Object> jsonMap(JSONObject value) {
        Map<String, Object> result = new LinkedHashMap<>();
        Iterator<String> keys = value.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            result.put(key, jsonValue(value.opt(key)));
        }
        return result;
    }

    private static Object jsonValue(Object value) {
        if (value instanceof JSONObject) return jsonMap((JSONObject) value);
        if (value instanceof JSONArray) {
            JSONArray array = (JSONArray) value;
            List<Object> result = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) result.add(jsonValue(array.opt(i)));
            return result;
        }
        return value == JSONObject.NULL ? null : value;
    }
}
