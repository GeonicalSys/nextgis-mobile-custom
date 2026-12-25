/*
 * Project:  NextGIS Mobile
 * Purpose:  Mobile GIS for Android.
 * Author:   Dmitry Baryshnikov (aka Bishop), bishop.dev@gmail.com
 * Author:   NikitaFeodonit, nfeodonit@yandex.com
 * Author:   Stanislav Petriakov, becomeglory@gmail.com
 * *****************************************************************************
 * Copyright (c) 2014-2019, 2021 NextGIS, info@nextgis.com
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.nextgis.mobile;

import android.accounts.Account;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.preference.PreferenceManager;
import android.text.TextUtils;
import android.util.Log;

import com.hypertrack.hyperlog.HyperLog;
import com.nextgis.maplib.api.ILayer;
import com.nextgis.maplib.datasource.Field;
import com.nextgis.maplib.map.LayerGroup;
import com.nextgis.maplib.map.MapBase;
import com.nextgis.maplib.map.MapDrawable;
import com.nextgis.maplib.map.NGWVectorLayer;
import com.nextgis.maplib.map.VectorLayer;
import com.nextgis.maplib.util.AccountUtil;
import com.nextgis.maplib.util.Constants;
import com.nextgis.maplib.util.GeoConstants;
import com.nextgis.maplib.util.NGWUtil;
import com.nextgis.maplib.util.NetworkUtil;
import com.nextgis.maplib.util.SettingsConstants;
import com.nextgis.maplibui.GISApplication;
import com.nextgis.maplibui.mapui.LayerFactoryUI;
import com.nextgis.maplibui.mapui.RemoteTMSLayerUI;
import com.nextgis.maplibui.mapui.TrackLayerUI;
import com.nextgis.maplibui.mapui.VectorLayerUI;
import com.nextgis.maplibui.service.TrackerService;
import com.nextgis.maplibui.util.CollectorProjectRegistry;
import com.nextgis.maplibui.util.SettingsConstantsUI;
import com.nextgis.mobile.activity.SettingsActivity;
import com.nextgis.mobile.util.LegacyUnderlayMigrationContract;
import com.nextgis.mobile.util.Logger;
import com.nextgis.mobile.util.OfflineSyncIntentService;
import com.nextgis.mobile.util.SyncRecoveryJournal;
import com.nextgis.mobile.util.DefaultBasemapInitializer;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import static com.nextgis.maplib.util.Constants.MAP_EXT;
import static com.nextgis.maplib.util.Constants.TAG;
import static com.nextgis.maplib.util.GeoConstants.TMSTYPE_OSM;
import static com.nextgis.maplibui.fragment.NGWSettingsFragment.setAccountSyncEnabled;
import static com.nextgis.mobile.util.AppSettingsConstants.AUTHORITY;
import static com.nextgis.mobile.util.AppSettingsConstants.KEY_PREF_APP_VERSION;


import org.maplibre.android.MapLibre;
import org.maplibre.android.MapStrictMode;
import org.maplibre.android.WellKnownTileServer;

/**
 * Main application class
 * The initial layers create here. Also upgrade db from previous version is here too.
 */
public class MainApplication extends GISApplication implements com.nextgis.maplibui.mapui.LocalChangesWorker.AttemptOwner
{
    @Override public com.nextgis.maplibui.mapui.LocalChangesWorker.UploadTally startUploadAttempt() {
        return com.nextgis.mobile.util.SyncAttemptDiagnostics.immediateUpload(this);
    }

    public static final String LAYER_OSM = "osm";
    public static final String LAYER_TRACKS = "tracks";
    private com.nextgis.mobile.location.BackgroundLocationController backgroundLocationController;
    private com.nextgis.mobile.stakeout.SharedStakeoutSession stakeoutSession;
    private final DefaultBasemapInitializer defaultBasemapInitializer = new DefaultBasemapInitializer();

    public DefaultBasemapInitializer getDefaultBasemapInitializer() {
        return defaultBasemapInitializer;
    }

    @androidx.annotation.MainThread
    public com.nextgis.mobile.stakeout.SharedStakeoutSession getStakeoutSession() {
        if (stakeoutSession == null) {
            stakeoutSession = new com.nextgis.mobile.stakeout.SharedStakeoutSession(this,
                    android.preference.PreferenceManager.getDefaultSharedPreferences(this), getGpsEventSource());
        }
        return stakeoutSession;
    }

    /** Explicit UI/task exit cancels automatic GPS, independently of recording sessions. */
    public void closeAutomaticLocation() {
        if (backgroundLocationController != null) backgroundLocationController.closeExplicitly();
    }

    public void closeAutomaticLocationIfTaskRemoved() {
        if (backgroundLocationController != null) backgroundLocationController.closeRemovedTask();
    }

    public void disableAutomaticBackgroundLocation(String sessionId) {
        if (backgroundLocationController != null) backgroundLocationController.disableBackground(sessionId);
    }

    public boolean isAutomaticBackgroundLocationWanted(String sessionId) {
        return backgroundLocationController != null && backgroundLocationController.isBackgroundWanted(sessionId);
    }

    public final com.nextgis.mobile.util.StartupMapGate startupMap =
            new com.nextgis.mobile.util.StartupMapGate();
    private boolean preloadSavedMap;

    @Override protected boolean deferSavedMapLoad() {
        preloadSavedMap = isDefaultApplicationProcess();
        return preloadSavedMap;
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        com.nextgis.mobile.util.AppDiagnostics.trimMemory(level);
    }

    @Override
    public void onCreate() {
        if (com.nextgis.maplib.scripts.ProjectScriptProcess.isSandbox(this)) {
            super.onCreate();
            return;
        }
        initializeDiagnostics();
        if (isDefaultApplicationProcess()) com.nextgis.mobile.diagnostics.FieldRecorder.install(this);
        com.nextgis.mobile.util.AppDiagnostics.startupPhase("stale_sync_notifications");
        if (isDefaultApplicationProcess()) {
            com.nextgis.mobile.util.SyncNotifications.clearStaleProgress(this);
        }
        // set userAgent info
        com.nextgis.mobile.util.AppDiagnostics.startupPhase("user_agent_and_account_identity");
        try {
            NetworkUtil.setUserAgentPrefix(this, "NextGIS-Mobile/" + BuildConfig.VERSION_NAME,
                    TrackerService.getUid(this), BuildConfig.VERSION_CODE);
            NetworkUtil.setUserAgentPostfix(System.getProperty("http.agent"));
        } catch (Exception ex){
            Log.e(TAG, ex.getMessage());
        }

        com.nextgis.mobile.util.AppDiagnostics.startupPhase("preferences_and_local_log");
        mSharedPreferences = PreferenceManager.getDefaultSharedPreferences(this);
        if (Logger.isExportEnabled(mSharedPreferences)) {
            Logger.initialize(this);
        }

        installHyperLogCrashHandler();

        com.nextgis.mobile.util.AppDiagnostics.startupPhase("underlay_recovery");
        if (isDefaultApplicationProcess()) {
            try {
                com.nextgis.maplib.util.SharedUnderlayStore.catalog(this).recover();
                com.nextgis.maplib.util.SharedUnderlayStore.catalog(this).cleanAbandonedStages();
            }
            catch (java.io.IOException e) { HyperLog.w(TAG, "Underlay recovery deferred", e); }
        }

        com.nextgis.mobile.util.AppDiagnostics.startupPhase("collector_bootstrap");
        final boolean deferLegacyDebugWorkspace =
                LegacyUnderlayMigrationContract.shouldDeferDebugProjectBootstrap(this);
        if (isDefaultApplicationProcess() && !deferLegacyDebugWorkspace) {
            try {
                CollectorProjectRegistry.ensureInitialLocalProject(
                        this, getString(R.string.project_local_default_name));
            } catch (RuntimeException e) {
                // Project bootstrap must never turn a recoverable storage problem into a startup
                // crash. GISApplication can still open the previous configured map.
                HyperLog.w(TAG, "Initial local project setup failed: "
                        + e.getMessage(), e);
            }
        } else if (isDefaultApplicationProcess()) {
            HyperLog.i(TAG, "Debug legacy workspace kept in place for underlay migration");
        }

        com.nextgis.mobile.util.AppDiagnostics.startupPhase("shared_track_migration");
        com.nextgis.maplib.util.MapRuntimeDiagnostics.checkpoint(com.nextgis.maplib.util.MapRuntimeDiagnostics.Checkpoint.TRACK_MIGRATION);
        boolean trackMigrationFailed = false;
        if (isDefaultApplicationProcess()) {
            // Read legacy track schemas before opening map helpers can upgrade those databases.
            try { com.nextgis.maplibui.util.SharedTrackProjects.prepare(this); }
            catch (java.io.IOException | RuntimeException error) {
                HyperLog.w(TAG, "Shared track migration deferred; legacy sources retained", error);
                trackMigrationFailed = true;
            }
        }
        com.nextgis.mobile.util.AppDiagnostics.startupPhase("gis_application_load");
        com.nextgis.maplib.util.MapRuntimeDiagnostics.checkpoint(com.nextgis.maplib.util.MapRuntimeDiagnostics.Checkpoint.MAP_BOOTSTRAP);
        super.onCreate();
        if (trackMigrationFailed) android.widget.Toast.makeText(this,
                R.string.shared_tracks_migration_failed, android.widget.Toast.LENGTH_LONG).show();

        final String appVersionLog = "NextGIS Mobile versionName=" + BuildConfig.VERSION_NAME
                + " versionCode=" + BuildConfig.VERSION_CODE;
        Log.i(TAG, appVersionLog);
        HyperLog.d(TAG, appVersionLog);

        com.nextgis.mobile.util.AppDiagnostics.startupPhase("upgrade_and_tracker_identity");
        updateFromOldVersion();
        com.nextgis.maplib.util.TrackSendSettings.migrateDefault(mSharedPreferences);
        NGWUtil.NGUA = "ng_mobile";
        NGWUtil.UUID = TrackerService.getUid(this);

        com.nextgis.mobile.util.AppDiagnostics.startupPhase("background_workers");
        com.nextgis.maplib.util.MapRuntimeDiagnostics.checkpoint(com.nextgis.maplib.util.MapRuntimeDiagnostics.Checkpoint.WORKER_SETUP);
        if (isDefaultApplicationProcess()) {
            com.nextgis.mobile.usage.UsageAnalytics.start(this);
            backgroundLocationController = new com.nextgis.mobile.location.BackgroundLocationController(this);
            backgroundLocationController.start();
            // Keep project opening ahead of registry scans and recovery. Never join
            // this queue from an Activity or hold the Application monitor while posting.
            java.util.concurrent.ScheduledExecutorService startup =
                    java.util.concurrent.Executors.newSingleThreadScheduledExecutor(
                            job -> new Thread(job, "MobileStartup"));
            Handler main = new Handler(Looper.getMainLooper());
            if (preloadSavedMap) startupMap.start(startup, main::post, this::loadStartupMap);
            startup.execute(() -> scheduleStartupJob("updates",
                    () -> com.nextgis.mobile.util.AppUpdateWorker.schedule(this)));
            startup.execute(() -> scheduleStartupJob("tracks", () -> {
                try (var ignored = com.nextgis.maplib.util.MapRuntimeDiagnostics.startupStep(
                        com.nextgis.maplib.util.MapRuntimeDiagnostics.StartupPhase.TRACK_JOBS)) {
                    com.nextgis.maplibui.mapui.TrackWorker.scheduleAll(this);
                }
            }));
            startup.execute(() -> scheduleStartupJob("uploads", () -> {
                try (var ignored = com.nextgis.maplib.util.MapRuntimeDiagnostics.startupStep(
                        com.nextgis.maplib.util.MapRuntimeDiagnostics.StartupPhase.UPLOAD_JOBS)) {
                    com.nextgis.maplibui.mapui.LocalChangesWorker.scheduleAll(this);
                }
            }));
            if (LegacyUnderlayMigrationContract.shouldScheduleSharedCatalogMigration(deferLegacyDebugWorkspace)) {
                startup.execute(() -> scheduleStartupJob("underlays",
                        () -> com.nextgis.maplibui.util.SharedUnderlayProjects.scheduleMigration(this)));
            }
            startup.schedule(() -> {
                SyncRecoveryJournal.schedulePendingIfNeeded(this);
                main.post(this::onStartupJobsScheduled);
            }, 3, java.util.concurrent.TimeUnit.SECONDS);
            startup.shutdown(); // Execute already queued jobs, including delayed recovery.
        }
        com.nextgis.mobile.util.AppDiagnostics.startupFinished();
    }

    /** Main looper marker after the serial queue has checked pending recovery. */
    protected void onStartupJobsScheduled() {}

    private static void scheduleStartupJob(String name, Runnable job) {
        try { job.run(); }
        catch (RuntimeException failure) {
            HyperLog.w(TAG, "Startup job deferred: " + name, failure);
        }
    }

    /** Runs before the local crash logger, which must delegate to Sentry and Android. */
    protected void initializeDiagnostics() {
        com.nextgis.mobile.util.AppDiagnostics.initialize(this);
    }

    private boolean isDefaultApplicationProcess() {
        String processName = null;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            processName = android.app.Application.getProcessName();
        } else {
            int pid = android.os.Process.myPid();
            android.app.ActivityManager manager =
                    (android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
            if (manager != null && manager.getRunningAppProcesses() != null) {
                for (android.app.ActivityManager.RunningAppProcessInfo process
                        : manager.getRunningAppProcesses()) {
                    if (process != null && process.pid == pid) {
                        processName = process.processName;
                        break;
                    }
                }
            }
        }
        return TextUtils.isEmpty(processName) || getPackageName().equals(processName);
    }



    /**
     * Install HyperLog crash handler so crashes are persisted locally before process death.
     * Ensures every crash is written to HyperLog file before the process dies.
     */
    private void installHyperLogCrashHandler() {
        try {
            com.nextgis.maplib.util.LocalLogInitializer.initialize(
                    this, new com.nextgis.mobile.util.CustomLogMessageFormat(this));
        } catch (Exception ignored) {
            // HyperLog may already be initialized by Logger
        }
        if (!(Thread.getDefaultUncaughtExceptionHandler() instanceof com.nextgis.maplibui.util.HyperLogCrashHandler)) {
            Thread.setDefaultUncaughtExceptionHandler(
                    new com.nextgis.maplibui.util.HyperLogCrashHandler()
            );
        }
    }

    @Override
    public void sendScreen(String name) {
        // Legacy interface hook retained for maplibui compatibility; telemetry is disabled.
    }

    @Override
    public String getAccountsType() {
        return BuildConfig.nextgismobile_accounts_auth; // Constants.NGW_ACCOUNT_TYPE;
    }

    @Override
    public boolean isCollectorApplication() {
        return false;
    }

    @Override
    public MapBase getMapBase() {
        return getMap();
    }

    /** Main-thread diagnostics must never initialize a map by calling getMap(). */
    public MapBase loadedDiagnosticMap() { return startupMap.isLoading() ? null : mMap; }

    /** Retire only the captured live map; this does not wait for blocking renderer IO. */
    public synchronized boolean retireMapForStorageMove(MapBase expected) {
        if (expected == null || mMap != expected) return false;
        mMap.retireSqliteVectorSources();
        return true;
    }

    public synchronized boolean canRebindMapAfterStorageMove(MapBase expected, java.io.File actualPath) {
        return storageMoveOwnerMatches(expected, actualPath);
    }

    /** Check and replacement share the same monitor as resetMap/closeMapObj. */
    public synchronized boolean rebindMapAfterStorageMove(MapBase expected, java.io.File actualPath) {
        if (!storageMoveOwnerMatches(expected, actualPath)) return false;
        resetMap();
        return true;
    }

    private boolean storageMoveOwnerMatches(MapBase expected, java.io.File actualPath) {
        if (expected == null || actualPath == null || mMap != expected) return false;
        return actualPath.getAbsolutePath().equals(
                android.preference.PreferenceManager.getDefaultSharedPreferences(this)
                        .getString(com.nextgis.maplib.util.SettingsConstants.KEY_PREF_MAP_PATH, ""));
    }

    @Override
    public void startCreateNGWLayerSync(String lpath) {
        OfflineSyncIntentService.startActionFoo(this, lpath);
    }


    @Override
    public void sendEvent(String category, String action, String label) {
        // Legacy interface hook retained for maplibui compatibility; telemetry is disabled.
    }

    private void updateFromOldVersion() {
        try {
            int currentVersionCode = getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
            int savedVersionCode = mSharedPreferences.getInt(KEY_PREF_APP_VERSION, 0);

            switch (savedVersionCode) {
                case 0:
                    int source;
                    if (mSharedPreferences.contains(SettingsConstants.KEY_PREF_LOCATION_SOURCE)) {
                        try {
                            source = mSharedPreferences.getInt(SettingsConstants.KEY_PREF_LOCATION_SOURCE, 3);
                        } catch (ClassCastException e) {
                            source = 3;
                        }
                        mSharedPreferences.edit()
                                .remove(SettingsConstants.KEY_PREF_LOCATION_SOURCE)
                                .remove(SettingsConstants.KEY_PREF_LOCATION_SOURCE + "_str")
                                .putString(SettingsConstants.KEY_PREF_LOCATION_SOURCE, source + "").apply();
                    }
                    if (mSharedPreferences.contains(SettingsConstants.KEY_PREF_TRACKS_SOURCE)) {
                        try {
                            source = mSharedPreferences.getInt(SettingsConstants.KEY_PREF_TRACKS_SOURCE, 1);
                        } catch (ClassCastException e) {
                            source = 3;
                        }
                        mSharedPreferences.edit()
                                .remove(SettingsConstants.KEY_PREF_TRACKS_SOURCE)
                                .remove(SettingsConstants.KEY_PREF_TRACKS_SOURCE + "_str")
                                .putString(SettingsConstants.KEY_PREF_TRACKS_SOURCE, source + "").apply();
                    }
                case 13:
                case 14:
                case 15:
                    mSharedPreferences.edit().remove(SettingsConstantsUI.KEY_PREF_SHOW_STATUS_PANEL)
                            .remove(SettingsConstantsUI.KEY_PREF_COORD_FORMAT + "_int")
                            .remove(SettingsConstantsUI.KEY_PREF_COORD_FORMAT).apply();
                default:
                    break;
            }

            if (savedVersionCode < 44) {
                Log.d(TAG, "Skip legacy non-pro sync disabling migration for savedVersionCode="
                        + savedVersionCode);
            }

            if(savedVersionCode < currentVersionCode) {
                mSharedPreferences.edit().putInt(KEY_PREF_APP_VERSION, currentVersionCode).apply();
            }
        } catch (PackageManager.NameNotFoundException ignored) { }
    }

    public void checkTracksLayerExist()
    {
        boolean mapChanged = ensureBaseOsmLayerAtBottom();
        List<ILayer> allTracks = new ArrayList<>();
        LayerGroup.getLayersByType(mMap, Constants.LAYERTYPE_TRACKS, allTracks);
        if (allTracks.isEmpty()) {
            String trackLayerName = getString(com.nextgis.maplib.R.string.tracks);
            TrackLayerUI trackLayer =
                    new TrackLayerUI(getApplicationContext(), mMap.createLayerStorage(LAYER_TRACKS));
            trackLayer.setName(trackLayerName);
            trackLayer.setVisible(trackLayer.isVisible());
            mMap.addLayer(trackLayer);
            mapChanged = true;
        } else {
            // Every project has one view of the same store; remove duplicate views, not their files.
            ILayer sharedTracks = allTracks.get(0);
            for (int i = 1; i < allTracks.size(); i++) {
                ILayer duplicate = allTracks.get(i);
                if (duplicate.getParent() instanceof LayerGroup) {
                    ((LayerGroup) duplicate.getParent()).removeLayer(duplicate);
                    mapChanged = true;
                }
            }
            if (sharedTracks.getParent() != mMap && sharedTracks.getParent() instanceof LayerGroup) {
                ((LayerGroup) sharedTracks.getParent()).removeLayer(sharedTracks);
                mMap.addLayer(sharedTracks);
                mapChanged = true;
            }
        }

        List<ILayer> tracks = new ArrayList<>();
        for (int i = 0; i < mMap.getLayerCount(); i++) {
            ILayer layer = mMap.getLayer(i);
            if (0 != (layer.getType() & Constants.LAYERTYPE_TRACKS)) {
                tracks.add(layer);
            }
        }
        if (tracks.isEmpty()) {
            if (mapChanged) {
                mMap.save();
            }
            return;
        }

        int firstTopTrackIndex = mMap.getLayerCount() - tracks.size();
        boolean tracksAlreadyOnTop = true;
        for (int i = 0; i < tracks.size(); i++) {
            if (mMap.getLayer(firstTopTrackIndex + i) != tracks.get(i)) {
                tracksAlreadyOnTop = false;
                break;
            }
        }
        if (!tracksAlreadyOnTop) {
            for (ILayer track : tracks) {
                mMap.moveLayer(mMap.getLayerCount() - 1, track);
            }
            mapChanged = true;
        }
        if (mapChanged) {
            mMap.save();
        }
    }


    @Override
    public Context getSelfContext() {
        return getApplicationContext();
    }

    @Override
    public String getAuthority()
    {
        return AUTHORITY;
    }

    @Override
    public void showSettings(String settings, int code, final Activity activity)
    {
        if(TextUtils.isEmpty(settings)) {
            settings = SettingsConstantsUI.ACTION_PREFS_GENERAL;
        }

        switch (settings) {
            case SettingsConstantsUI.ACTION_PREFS_GENERAL:
            case SettingsConstantsUI.ACTION_PREFS_LOCATION:
            case SettingsConstantsUI.ACTION_PREFS_TRACKING:
                break;
            default:
                return;
        }

        Intent intent = new Intent(this, SettingsActivity.class);
        intent.setAction(settings);
        //intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        if (activity != null && code != -1)
            activity.startActivityForResult(intent, code);
        else {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        }
    }

    @Override
    protected void onFirstRun()
    {
        initBaseLayers();
    }


    public void initBaseLayers() {
        if (ensureBaseOsmLayerAtBottom()) {
            mMap.save();
        }
    }


    private boolean ensureBaseOsmLayerAtBottom() {
        ILayer existingOsm = mMap.getLayerByPathName(LAYER_OSM);
        if (existingOsm != null) {
            if (mMap.getChildLayerIndex(existingOsm) != 0) {
                mMap.moveLayer(0, existingOsm);
                return true;
            }
            return false;
        }

        String layerName = getString(com.nextgis.maplibui.R.string.osm);
        final RemoteTMSLayerUI layer = new RemoteTMSLayerUI(
                getApplicationContext(),
                mMap.createLayerStorage(LAYER_OSM));
        layer.setName(layerName);
        layer.setURL(SettingsConstantsUI.OSM_URL);
        layer.setTMSType(TMSTYPE_OSM);
        layer.setVisible(false);
        layer.setMinZoom(GeoConstants.DEFAULT_MIN_ZOOM);
        layer.setMaxZoom(19);

        mMap.addLayer(layer);
        mMap.moveLayer(0, layer);

        defaultBasemapInitializer.initialize(this, mMap, layer,
                Uri.parse("android.resource://" + getPackageName() + "/" + R.raw.mapnik));
        return true;
    }


    public VectorLayer createEmptyVectorLayer(
            String layerName,
            String layerPath,
            int layerType,
            List<Field> fields)
    {
        VectorLayerUI vectorLayer = new VectorLayerUI(this, mMap.createLayerStorage(layerPath));
        vectorLayer.setName(layerName);
        vectorLayer.setVisible(true);
        vectorLayer.setMinZoom(GeoConstants.DEFAULT_MIN_ZOOM);
        vectorLayer.setMaxZoom(GeoConstants.DEFAULT_MAX_ZOOM);

        vectorLayer.create(layerType, fields);
        return vectorLayer;
    }
}
