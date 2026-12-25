package com.nextgis.mobile.util;

import android.accounts.Account;
import android.content.ContentProviderClient;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SyncResult;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.preference.PreferenceManager;

import com.hypertrack.hyperlog.HyperLog;
import com.nextgis.maplib.map.MapBase;
import com.nextgis.maplib.map.MapContentProviderHelper;
import com.nextgis.maplib.map.MapDrawable;
import com.nextgis.maplib.util.Constants;
import com.nextgis.maplib.util.NetworkUtil;
import com.nextgis.maplib.util.NgwSyncIo;
import com.nextgis.maplib.util.NgwServerPass;
import com.nextgis.maplib.util.NgwSyncProgress;
import com.nextgis.maplib.util.ProjectSyncState;
import com.nextgis.maplib.util.SettingsConstants;
import com.nextgis.maplib.util.SyncWorkspaceSession;
import com.nextgis.maplib.util.SyncResultUtil;
import com.nextgis.maplibui.GISApplication;
import com.nextgis.maplibui.util.CollectorProjectRegistry;
import com.nextgis.maplibui.util.ProjectOperationCoordinator;
import com.nextgis.maplibui.util.SettingsConstantsUI;
import com.nextgis.mobile.R;
import com.nextgis.mobile.datasource.SyncAdapter;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.FutureTask;

/** Serial account/project queue. Background maps never replace the map displayed by the UI. */
public final class ProjectSyncRunner {
    public static final String EXTRA_RECOVERY_TARGET = "ngw_recovery_target";

    public static final class Target {
        public final String uid, name, path, mapName;
        Target(String uid, String name, String path, String mapName) throws IOException {
            this.uid = uid == null ? "" : uid;
            this.name = name == null || name.trim().isEmpty() ? mapName : name;
            this.path = new File(path).getCanonicalPath();
            if (mapName == null || mapName.isEmpty() || !new File(mapName).getName().equals(mapName)
                    || mapName.contains("\\") || mapName.equals(".") || mapName.equals("..")) {
                throw new IOException("Invalid project map name");
            }
            this.mapName = mapName;
        }
        public String key() { return uid + "|" + path + "|" + mapName; }
        File mapFile() { return new File(path, mapName + Constants.MAP_EXT); }
    }

    private ProjectSyncRunner() { }

    private static final class RepairSummary extends ProjectSyncState.Tally {
        final SyncAttemptDiagnostics diagnostics;
        final java.util.Set<String> repaired = new java.util.HashSet<>();
        final java.util.Set<String> review = new java.util.HashSet<>();
        int confirmed;
        RepairSummary(SyncAttemptDiagnostics diagnostics) { this.diagnostics = diagnostics; }

        @Override public void recovery(SyncWorkspaceSession.Recovery step) {
            if (diagnostics != null) diagnostics.recovery(step);
        }

        @Override public synchronized void observe(com.nextgis.maplib.api.ILayer layer, String phase,
                int status, String request, int attempt, Throwable error) {
            super.observe(layer, phase, status, request, attempt, error);
            if ("policy_repaired".equals(phase)) repaired.add(layer.getPath().getAbsolutePath());
            else if ("review_required".equals(phase)) review.add(layer.getPath().getAbsolutePath());
            else if ("feature_confirmed".equals(phase) || "attachment_confirmed".equals(phase)) confirmed++;
            if (diagnostics != null) diagnostics.observeLayer(layer,phase,status,request,attempt,error);
        }

        synchronized void store(Context context, Target target) {
            if (repaired.isEmpty() && review.isEmpty()) return;
            String summary = context.getString(com.nextgis.maplibui.R.string.sync_webgis_summary,
                    repaired.size(),confirmed,review.size());
            context.getSharedPreferences("webgis_sync_repairs",Context.MODE_PRIVATE)
                    .edit().putString(target.path,summary).apply();
        }
    }

    public static boolean allProjects(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean(AppSettingsConstants.KEY_PREF_SYNC_ALL_PROJECTS, true);
    }

    /** Recovery identifiers are matched against this trusted inventory; no path is accepted in extras. */
    public static List<Target> inventory(Context context) throws IOException {
        LinkedHashMap<String, Target> unique = new LinkedHashMap<>();
        android.content.SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        MapBase active = ((GISApplication) context.getApplicationContext()).getMap();
        if (active != null) {
            Target target = new Target(prefs.getString(SettingsConstants.KEY_PREF_ACTIVE_COLLECTOR_PROJECT_UID, ""),
                    active.getName(), active.getPath().getAbsolutePath(),
                    prefs.getString(SettingsConstantsUI.KEY_PREF_MAP_NAME, "default"));
            unique.put(target.path, target);
        }
        for (CollectorProjectRegistry.ProjectInfo info : CollectorProjectRegistry.listProjects(context)) {
            Target target = new Target(info.getProjectUid(), info.getName(), info.getMapPath(), info.getMapName());
            unique.putIfAbsent(target.path, target);
        }
        return new ArrayList<>(unique.values());
    }

    static List<Target> plan(List<Target> inventory, boolean all, String layerPath, String recovery) {
        List<Target> targets = new ArrayList<>();
        for (Target target : inventory) {
            if (recovery != null ? recovery.equals(target.key())
                    : (all && layerPath == null || targets.isEmpty())) targets.add(target);
            if (recovery == null && (!all || layerPath != null)) break;
        }
        return targets;
    }

    interface Pass {
        void perform(Account account, Bundle extras, String authority,
                     ContentProviderClient provider, SyncResult result);
    }

    public static void run(Context context, List<Account> accounts, Bundle extras, String authority,
                           ContentProviderClient provider, SyncResult result) {
        run(context, accounts, extras, authority, provider, result,
                (account, bundle, auth, client, part) -> new SyncAdapter(context, true)
                        .onPerformSync(account, bundle, auth, client, part));
    }

    static void run(Context context, List<Account> accounts, Bundle extras, String authority,
                    ContentProviderClient provider, SyncResult result, Pass pass) {
        // Android may dispatch a previously queued account sync as the network drops.
        // Ask its scheduler to retry without starting progress, diagnostics or a new journal.
        if (!new NetworkUtil(context).isNetworkAvailable()) {
            result.stats.numIoExceptions++;
            result.delayUntil = System.currentTimeMillis() / 1000L + 30;
            return;
        }
        GISApplication app = (GISApplication) context.getApplicationContext();
        Bundle requested = extras == null ? new Bundle() : new Bundle(extras);
        boolean held = requested.getBoolean(OfflineSyncIntentService.EXTRA_PROJECT_OPERATION_ALREADY_HELD, false)
                && ProjectOperationCoordinator.isDataSyncActive();
        ProjectOperationCoordinator.Lease lease = held ? null
                : ProjectOperationCoordinator.tryBegin(context, ProjectOperationCoordinator.Kind.DATA_SYNC);
        if (!held && lease == null) {
            // A scheduled tick must retry after a manual sync/import rather than disappear as success.
            result.stats.numIoExceptions++;
            result.delayUntil = System.currentTimeMillis() / 1000L + 30;
            return;
        }
        boolean ownsProgress = false;
        boolean interrupted = false;
        boolean diagnosticProjectFailure = false;
        List<String> failedProjects = new ArrayList<>();
        int failureReasons = SyncResultUtil.FAILURE_NONE;
        SyncAdapter.FailurePresentation failurePresentation = null;
        SyncAdapter notifications = new SyncAdapter(context, true);
        long generation = NgwSyncIo.captureGeneration();
        String layerPath = requested.getString(com.nextgis.maplib.datasource.ngw.SyncAdapter.ACTION_LPATH);
        String recoveryTarget = requested.getString(EXTRA_RECOVERY_TARGET);
        boolean manual = requested.getBoolean(ContentResolver.SYNC_EXTRAS_MANUAL, false);
        SyncAttemptDiagnostics diagnostics = null;
        boolean handled = false;
        AppDiagnostics.operation(AppDiagnostics.Operation.SYNC, AppDiagnostics.Phase.START);
        try (NgwServerPass servers = NgwServerPass.begin()) {
            boolean all = allProjects(context);
            diagnostics = SyncAttemptDiagnostics.start(context, accounts,
                    recoveryTarget != null ? "recovery" : manual ? "manual" : "scheduled",
                    layerPath != null ? "layer" : recoveryTarget != null ? "recovery_project"
                            : all ? "all_projects" : "active_project");
            ProjectOperationCoordinator.requireScopedSyncDependents();
            com.nextgis.maplib.service.NGWSyncService.markSyncStarted();
            NgwSyncProgress.publishUi(() -> {
                context.sendBroadcast(new Intent(SyncAdapter.SYNC_START).setPackage(context.getPackageName()));
                notifications.sendNotification(context, SyncAdapter.SYNC_START, null);
            });
            List<Target> targets = plan(inventory(context), all, layerPath, recoveryTarget);
            if (diagnostics != null) diagnostics.plan(targets, accounts.size());
            SyncRecoveryJournal.enqueueOrThrow(context, targets, accounts, manual);
            if (diagnostics != null) diagnostics.queued();
            ownsProgress = NgwSyncProgress.ensureSession(context, Math.max(1, targets.size() * accounts.size()));
            for (Target target : targets) {
                if (Thread.currentThread().isInterrupted() || generation != NgwSyncIo.captureGeneration()) break;
                final long started = System.currentTimeMillis();
                if (diagnostics != null) diagnostics.project(target);
                RepairSummary repairs = new RepairSummary(diagnostics);
                MapContentProviderHelper map = null;
                SyncWorkspaceSession session = null;
                boolean background = false;
                boolean fullProjectComplete = false;
                boolean projectFailureRecorded = false;
                boolean lateChildFailed = false;
                boolean lateChildCancelled = false;
                java.util.Set<String> requiredAccounts = java.util.Collections.emptySet();
                try {
                    MapBase active = app.getMap();
                    background = !target.path.equals(active.getPath().getCanonicalPath());
                    if (!background) map = (MapContentProviderHelper) active;
                    else {
                        if (!target.mapFile().isFile()) throw new IOException("Project map file is missing");
                        map = new MapDrawable(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888),
                                context, target.mapFile(), app.getLayerFactory(), false);
                    }
                    session = new SyncWorkspaceSession(map, target.uid, generation,
                            repairs);
                    try (SyncWorkspaceSession.Scope scope = session.enter()) {
                        if (background && !map.load()) throw new IOException("Cannot load project map");
                        onMain(app::prepareProjectSyncState);
                        onMain(app::finalizeCollectorImportVerifyAndRepairIfNeeded);
                        interrupted |= awaitChildren(session, lease);
                        if (interrupted || session.isCancelled()) throw new InterruptedException("Project sync cancelled");
                        if (app.hasCollectorImportBatchRegistered() || session.hasFailed()) {
                            throw new IOException("Unfinished project import could not be repaired");
                        }
                        boolean projectComplete = true;
                        java.util.Set<String> completedAccounts = new java.util.HashSet<>();
                        for (Account account : accounts) {
                            if (Thread.currentThread().isInterrupted() || session.isCancelled()) break;
                            SyncResult part = new SyncResult();
                            Bundle bundle = new Bundle(requested);
                            SyncResultUtil.clearAccountFailureSnapshot(bundle);
                            bundle.putBoolean(OfflineSyncIntentService.EXTRA_PROJECT_OPERATION_ALREADY_HELD, true);
                            bundle.putBoolean(com.nextgis.maplib.datasource.ngw.SyncAdapter.EXTRA_QUEUE_OWNS_LIFECYCLE, true);
                            if (diagnostics != null) diagnostics.account(target, account, map, layerPath);
                            try {
                                pass.perform(account, bundle, authority, provider, part);
                            } catch (RuntimeException error) {
                                if (diagnostics != null) diagnostics.error(error);
                                else AppDiagnostics.report(AppDiagnostics.Operation.SYNC, error);
                                SyncWorkspaceSession.markFailed(); part.stats.numIoExceptions++;
                                HyperLog.e(Constants.TAG, "Project account sync failed project=" + target.key(), error);
                            }
                            if (diagnostics != null) diagnostics.stage("drain_account_tasks");
                            interrupted |= awaitChildren(session, lease);
                            // No successful result may hide ready local edits still left in this account's outbox.
                            boolean pending = !part.hasError()
                                    && com.nextgis.maplibui.mapui.LocalChangesWorker.hasPending(map, account.name);
                            if (pending) part.stats.numIoExceptions++;
                            boolean complete = !part.hasError() && !session.hasFailed()
                                    && !session.isCancelled() && !interrupted && !Thread.currentThread().isInterrupted()
                                    && !app.hasCollectorImportBatchRegistered();
                            boolean pendingOnly = pending && !session.hasFailed()
                                    && !session.isCancelled() && !interrupted && !Thread.currentThread().isInterrupted()
                                    && !app.hasCollectorImportBatchRegistered();
                            if (complete && !SyncRecoveryJournal.complete(context, target, account.name)) {
                                part.stats.numIoExceptions++;
                                complete = false;
                            }
                            if (!complete) {
                                projectFailureRecorded = true;
                                if (!failedProjects.contains(target.name)) failedProjects.add(target.name);
                            }
                            projectComplete &= complete;
                            if (complete) completedAccounts.add(account.name);
                            int reasons = SyncResultUtil.FAILURE_NONE;
                            if (!complete) {
                                reasons = SyncResultUtil.readAccountFailureReasons(bundle, part);
                                repairs.failure(reasons);
                                if (reasons == SyncResultUtil.FAILURE_NONE || session.hasFailed()
                                        || session.isCancelled() || interrupted
                                        || Thread.currentThread().isInterrupted()
                                        || app.hasCollectorImportBatchRegistered())
                                    reasons |= SyncResultUtil.FAILURE_OTHER;
                                failureReasons |= reasons;
                            }
                            if (diagnostics != null)
                                diagnostics.accountResult(account, map, layerPath, part, reasons, complete, pendingOnly);
                            aggregate(result, part);
                            if (session.isCancelled() || interrupted) break;
                        }
                        requiredAccounts =
                                com.nextgis.maplibui.mapui.LocalChangesWorker.projectAccounts(map);
                        boolean fullProject = requested.getString(
                                com.nextgis.maplib.datasource.ngw.SyncAdapter.ACTION_LPATH) == null
                                && !requiredAccounts.isEmpty() && completedAccounts.containsAll(requiredAccounts);
                        fullProjectComplete = projectComplete && fullProject && !session.hasFailed()
                                && !session.isCancelled() && !interrupted
                                && !com.nextgis.maplibui.mapui.LocalChangesWorker.hasPending(map, null);
                    }
                } catch (Exception error) {
                    fullProjectComplete = false;
                    if (error instanceof InterruptedException) interrupted = true;
                    else {
                        diagnosticProjectFailure = true;
                        result.stats.numIoExceptions++;
                        projectFailureRecorded = true;
                        failureReasons |= SyncResultUtil.FAILURE_OTHER;
                        if (!failedProjects.contains(target.name)) failedProjects.add(target.name);
                        HyperLog.e(Constants.TAG, "Project sync failed project=" + target.key(), error);
                        if (diagnostics != null) diagnostics.error(error);
                        else AppDiagnostics.report(AppDiagnostics.Operation.SYNC, error);
                    }
                } finally {
                    try {
                        if (session != null) {
                            if (diagnostics != null) diagnostics.stage("drain_project_tasks");
                            interrupted |= awaitChildren(session, lease);
                            lateChildFailed = session.hasFailed();
                            lateChildCancelled = session.isCancelled();
                            if (diagnostics != null && lateChildFailed)
                                diagnostics.stage("project_child_failed");
                            diagnosticProjectFailure |= lateChildFailed;
                            fullProjectComplete &= !lateChildFailed && !lateChildCancelled;
                            if (lateChildFailed || lateChildCancelled || interrupted
                                    || Thread.currentThread().isInterrupted())
                                failureReasons |= SyncResultUtil.FAILURE_OTHER;
                            session.close();
                        }
                        if (background && map != null) map.closeSyncWorkspace();
                        // Restore only runtime bookkeeping for the open project, retaining every journal.
                        onMain(app::prepareProjectSyncState);
                    } catch (Exception error) {
                        diagnosticProjectFailure = true;
                        fullProjectComplete = false;
                        result.stats.numIoExceptions++;
                        projectFailureRecorded = true;
                        failureReasons |= SyncResultUtil.FAILURE_OTHER;
                        if (!failedProjects.contains(target.name)) failedProjects.add(target.name);
                        HyperLog.e(Constants.TAG, "Project sync cleanup failed project=" + target.key(), error);
                        if (diagnostics != null) diagnostics.error(error);
                    }
                }
                // A child can fail during final drain after account outcomes were collected.
                // Report that project once, after cleanup, without turning cancellation into an error.
                projectFailureRecorded = recordLateProjectFailure(result, failedProjects, target.name,
                        lateChildFailed, projectFailureRecorded, lateChildCancelled || interrupted
                                || Thread.currentThread().isInterrupted()
                                || generation != NgwSyncIo.captureGeneration());
                repairs.store(context,target);
                // Persist only after all child jobs and cleanup have finished successfully.
                boolean completed = false;
                if (fullProjectComplete && !repairs.hasReview() && !interrupted && !Thread.currentThread().isInterrupted()
                        && generation == NgwSyncIo.captureGeneration()) {
                    if (diagnostics != null) diagnostics.completingProject();
                    long now = System.currentTimeMillis();
                    if (!com.nextgis.maplib.util.ProjectSyncState.markComplete(context, target.path, now, started))
                        throw new IOException("Cannot persist full project sync completion");
                    android.content.SharedPreferences.Editor clock = context.getSharedPreferences(
                            Constants.PREFERENCES, Context.MODE_PRIVATE).edit();
                    for (String account : requiredAccounts)
                        clock.putLong(SettingsConstants.KEY_PREF_LAST_SYNC_TIMESTAMP + "_" + account.hashCode(), now);
                    clock.apply();
                    completed = true;
                }
                boolean cancelledHere = interrupted || lateChildCancelled || Thread.currentThread().isInterrupted()
                        || generation != NgwSyncIo.captureGeneration();
                ProjectSyncState.Outcome outcome = completed ? ProjectSyncState.Outcome.COMPLETE
                        : cancelledHere ? ProjectSyncState.Outcome.CANCELLED
                        : layerPath != null && !projectFailureRecorded ? ProjectSyncState.Outcome.LAYER
                        : ProjectSyncState.Outcome.PARTIAL;
                if (!repairs.save(context, target.path, target.uid, outcome))
                    android.util.Log.w(Constants.TAG, "Project attempt summary unavailable");
                else if (completed && !cancelledHere && diagnostics != null)
                    diagnostics.projectCompleted(target, requiredAccounts);
                if (interrupted || generation != NgwSyncIo.captureGeneration()) break;
            }
            handled = true;
        } catch (Exception error) {
            diagnosticProjectFailure = true;
            result.stats.numIoExceptions++;
            failureReasons |= SyncResultUtil.FAILURE_OTHER;
            HyperLog.e(Constants.TAG, com.nextgis.maplib.util.ProdLogUtil.withStack("Project sync queue failed", error));
            if (diagnostics != null) diagnostics.error(error);
            else AppDiagnostics.report(AppDiagnostics.Operation.SYNC, error);
            handled = true;
        } finally {
            boolean cancelled = interrupted || Thread.currentThread().isInterrupted()
                    || generation != NgwSyncIo.captureGeneration();
            boolean failed = result.hasError() || !failedProjects.isEmpty();
            if (diagnostics != null) {
                try {
                    if (handled) diagnostics.finish(result, diagnosticProjectFailure, cancelled);
                    else diagnostics.abandon();
                } catch (RuntimeException unavailable) {
                    android.util.Log.w("ProjectSyncRunner", "Cannot finish sync diagnostics", unavailable);
                }
            }
            AppDiagnostics.operation(AppDiagnostics.Operation.SYNC,
                    cancelled ? AppDiagnostics.Phase.CANCELLED
                            : failed ? AppDiagnostics.Phase.FAILED : AppDiagnostics.Phase.FINISHED);
            try {
                if (ownsProgress) {
                    if (interrupted || generation != NgwSyncIo.captureGeneration()) NgwSyncProgress.cancel();
                    else NgwSyncProgress.finishSession();
                }
                com.nextgis.maplib.service.NGWSyncService.markSyncFinished();
                String finish = interrupted || generation != NgwSyncIo.captureGeneration()
                        ? SyncAdapter.SYNC_CANCELED : SyncAdapter.SYNC_FINISH;
                NgwSyncProgress.publishUi(() -> context.sendBroadcast(new Intent(finish).setPackage(context.getPackageName())));
                if ((result.hasError() || !failedProjects.isEmpty())
                        && !SyncAdapter.SYNC_CANCELED.equals(finish)) {
                    failurePresentation = SyncAdapter.failurePresentation(context, failureReasons);
                    SyncAdapter.FailurePresentation presentation = failurePresentation;
                    NgwSyncProgress.publishUi(() -> notifications.sendFailureNotification(context, presentation));
                } else {
                    NgwSyncProgress.publishUi(() -> notifications.sendNotification(context, finish, null));
                }
            } finally {
                if (lease != null) lease.close();
                if (interrupted) Thread.currentThread().interrupt();
            }
        }
        if (!failedProjects.isEmpty()) {
            result.stats.numIoExceptions = Math.max(1, result.stats.numIoExceptions);
            if (requested.getBoolean(ContentResolver.SYNC_EXTRAS_MANUAL, false)) {
                SyncAdapter.FailurePresentation presentation = failurePresentation;
                NgwSyncProgress.publishUi(() -> context.sendBroadcast(SyncAdapter.buildFailureAlert(
                        context, presentation, failedProjects)));
            }
        }
    }

    /** Keep the database lease until every queued callback, service and write has actually finished. */
    private static boolean awaitChildren(SyncWorkspaceSession session, ProjectOperationCoordinator.Lease lease) {
        boolean interrupted = Thread.interrupted();
        try (AutoCloseable ignored = ProjectOperationCoordinator.allowSyncDependents(session.getToken())) {
            while (!session.isQuiet()) {
                if (lease != null) lease.heartbeat();
                session.expireUndelivered();
                try { session.waitForProgress(); }
                catch (InterruptedException cancel) { interrupted = true; }
            }
        } catch (Exception impossible) { throw new IllegalStateException(impossible); }
        return interrupted;
    }

    private static void onMain(Runnable action) throws Exception {
        if (Looper.myLooper() == Looper.getMainLooper()) { action.run(); return; }
        FutureTask<Void> task = new FutureTask<>(action, null);
        if (!SyncWorkspaceSession.post(new Handler(Looper.getMainLooper()), task)) {
            throw new IOException("Cannot deliver project callback");
        }
        task.get();
    }

    /** Late child outcome only; caller supplies failure state for this project, not its display name. */
    static boolean recordLateProjectFailure(SyncResult result, List<String> failedProjects,
                                           String projectName, boolean childFailed,
                                           boolean alreadyFailed, boolean cancelled) {
        if (!childFailed || alreadyFailed || cancelled) return alreadyFailed;
        result.stats.numIoExceptions++;
        if (!failedProjects.contains(projectName)) failedProjects.add(projectName);
        return true;
    }

    static void aggregate(SyncResult total, SyncResult part) {
        total.stats.numIoExceptions += part.stats.numIoExceptions;
        total.stats.numAuthExceptions += part.stats.numAuthExceptions;
        total.stats.numParseExceptions += part.stats.numParseExceptions;
        total.stats.numConflictDetectedExceptions += part.stats.numConflictDetectedExceptions;
        total.stats.numInserts += part.stats.numInserts;
        total.stats.numUpdates += part.stats.numUpdates;
        total.stats.numDeletes += part.stats.numDeletes;
        total.databaseError |= part.databaseError;
        total.tooManyDeletions |= part.tooManyDeletions;
        total.tooManyRetries |= part.tooManyRetries;
        total.delayUntil = Math.max(total.delayUntil, part.delayUntil);
    }
}
