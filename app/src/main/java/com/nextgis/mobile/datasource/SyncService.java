/*
 * Project:  NextGIS Mobile
 * Purpose:  Mobile GIS for Android.
 * Author:   Stanislav Petriakov, becomeglory@gmail.com
 * ****************************************************************************
 * Copyright (c) 2016 NextGIS, info@nextgis.com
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

package com.nextgis.mobile.datasource;

import static com.nextgis.maplib.util.Constants.MESSAGE_EXTRA;
import static com.nextgis.maplib.util.Constants.MESSAGE_NOTIFY_INTENT;
import static com.nextgis.maplib.util.Constants.MESSAGE_TITLE_EXTRA;
import static com.nextgis.maplibui.util.NotificationHelper.createBuilder;

import android.app.NotificationManager;
import android.app.NotificationChannel;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.os.Build;

import androidx.core.app.NotificationCompat;

import com.nextgis.maplib.service.NGWSyncService;
import com.nextgis.maplib.util.Constants;
import com.nextgis.maplib.util.NgwSyncProgress;
import com.nextgis.maplibui.util.NotificationHelper;
import com.nextgis.mobile.R;
import com.nextgis.mobile.activity.MainActivity;
import com.hypertrack.hyperlog.HyperLog;
import com.nextgis.mobile.util.SyncNotifications;

public class SyncService extends NGWSyncService {

    private static final int NOTIFICATION_ID = 518;
    private static final int FOREGROUND_NOTIFICATION_ID = SyncNotifications.ACCOUNT_PROGRESS_ID;
    private static final String FOREGROUND_CHANNEL_ID = "account_sync_fgs";
    protected MessageReceiver mMessageReceiver;
    private BroadcastReceiver mForegroundReceiver;
    private boolean mForegroundBlocked;
    // This service is bound by the Android sync framework. The adapter owns its
    // worker even when Android declines the optional foreground promotion.
    private boolean mBoundOnly;

    @Override
    public void onCreate(){
        com.nextgis.maplib.util.MapRuntimeDiagnostics.checkpoint(
                com.nextgis.maplib.util.MapRuntimeDiagnostics.Checkpoint.SYNC_CREATE);
        super.onCreate();
        mMessageReceiver = new MessageReceiver();
        IntentFilter intentFilter = new IntentFilter();
        intentFilter.addAction(MESSAGE_NOTIFY_INTENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(mMessageReceiver, intentFilter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(mMessageReceiver, intentFilter);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    FOREGROUND_CHANNEL_ID,
                    getString(com.nextgis.maplibui.R.string.sync),
                    NotificationManager.IMPORTANCE_LOW);
            channel.setShowBadge(false);
            channel.setSound(null, null);
            NotificationManager manager =
                    (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
        mForegroundReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String action = intent != null ? intent.getAction() : null;
                if (SyncAdapter.SYNC_START.equals(action)) {
                    if (NGWSyncService.isSyncStarted()) startSyncForeground(NgwSyncProgress.snapshot());
                } else if (NgwSyncProgress.SYNC_PROGRESS.equals(action)) {
                    if (NGWSyncService.isSyncStarted()) startSyncForeground(NgwSyncProgress.snapshot());
                } else if (SyncAdapter.SYNC_FINISH.equals(action)
                        || SyncAdapter.SYNC_CANCELED.equals(action)
                        || SyncAdapter.SYNC_CHANGES.equals(action)) {
                    // A rejected parallel attempt or delayed broadcast cannot stop an active worker.
                    if (!NGWSyncService.isSyncStarted()) {
                        mBoundOnly = false;
                        stopForeground(true);
                    }
                }
            }
        };
        IntentFilter foregroundFilter = new IntentFilter();
        foregroundFilter.addAction(SyncAdapter.SYNC_START);
        foregroundFilter.addAction(SyncAdapter.SYNC_FINISH);
        foregroundFilter.addAction(SyncAdapter.SYNC_CANCELED);
        foregroundFilter.addAction(SyncAdapter.SYNC_CHANGES);
        foregroundFilter.addAction(NgwSyncProgress.SYNC_PROGRESS);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(
                    mForegroundReceiver,
                    foregroundFilter,
                    Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(mForegroundReceiver, foregroundFilter);
        }
        com.nextgis.maplib.util.MapRuntimeDiagnostics.checkpoint(
                com.nextgis.maplib.util.MapRuntimeDiagnostics.Checkpoint.SYNC_READY);
    }

    private void startSyncForeground() {
        startSyncForeground(NgwSyncProgress.snapshot());
    }

    private void startSyncForeground(NgwSyncProgress.Snapshot snapshot) {
        if (mForegroundBlocked || mBoundOnly) return;
        Intent open = new Intent(this, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent contentIntent = PendingIntent.getActivity(
                this,
                0,
                open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        boolean determinate = snapshot != null && snapshot.determinate && snapshot.active;
        NotificationCompat.Builder builder = new NotificationCompat.Builder(
                this, FOREGROUND_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_action_sync)
                .setContentTitle(getString(com.nextgis.maplib.R.string.synchronization))
                .setContentText(getString(snapshot != null && snapshot.retryingConnection
                        ? R.string.sync_retry_connection : com.nextgis.maplib.R.string.sync_progress))
                .setContentIntent(contentIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setPriority(NotificationCompat.PRIORITY_LOW);
        if (determinate) {
            builder.setProgress(snapshot.total, snapshot.done, false);
        } else {
            builder.setProgress(0, 0, true);
        }
        try {
            promoteAccountSync(builder.build());
        } catch (RuntimeException exception) {
            if ("foreground_not_allowed".equals(
                    com.nextgis.maplibui.service.ForegroundFillPolicy.denial(exception))) {
                // No service restart or competing retry. System cancellation, quota
                // expiry and the durable recovery journal still govern this pass.
                mBoundOnly = true;
                HyperLog.w(Constants.TAG, "SyncService: foreground denied, continuing bound account sync");
                return;
            }
            HyperLog.w(Constants.TAG, "SyncService: could not enter foreground", exception);
            cancelTimedOutWork();
        }
    }

    void promoteAccountSync(android.app.Notification notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(FOREGROUND_NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        } else {
            startForeground(FOREGROUND_NOTIFICATION_ID, notification);
        }
    }

    @Override public void onTimeout(int startId, int foregroundServiceType) {
        HyperLog.w(Constants.TAG, "Account data sync reached foreground time limit");
        cancelTimedOutWork();
    }

    private void cancelTimedOutWork() {
        mForegroundBlocked = true;
        try { com.nextgis.maplibui.util.ProjectOperationCoordinator.requestDataSyncCancellation(this); }
        catch (RuntimeException error) { HyperLog.w(Constants.TAG, "Account sync cancellation failed", error); }
        finally {
            NgwSyncProgress.cancel();
            try { stopForeground(true); } finally { stopSelf(); }
        }
    }

    @Override
    protected SyncAdapter createSyncAdapter(Context context, boolean autoInitialize) {
        return new SyncAdapter(context, autoInitialize);
    }

    @Override
    public void onDestroy(){
        com.nextgis.maplib.util.MapRuntimeDiagnostics.checkpoint(
                com.nextgis.maplib.util.MapRuntimeDiagnostics.Checkpoint.SYNC_DONE);
        mForegroundBlocked = true;
        unregisterReceiver(mMessageReceiver);
        if (mForegroundReceiver != null) {
            unregisterReceiver(mForegroundReceiver);
            mForegroundReceiver = null;
        }
        stopForeground(true);
        SyncNotifications.cancelProgress(this, FOREGROUND_NOTIFICATION_ID);
        super.onDestroy();
    }

    protected class MessageReceiver
            extends BroadcastReceiver    {
        @Override
        public void onReceive(Context context, Intent intent)        {
            if (intent.getAction().equals(MESSAGE_NOTIFY_INTENT)) {
                // show notification about it
                showNotificationErrorLayer(context, intent.getStringExtra(MESSAGE_EXTRA),
                        intent.getStringExtra(MESSAGE_TITLE_EXTRA));
            }
       }
    }

    // show notification
    public void showNotificationErrorLayer(
            Context context,
            String message,
            String title ){

        Intent notificationIntent = new Intent(context, MainActivity.class);
        notificationIntent.setFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent contentIntent = PendingIntent.getActivity(
                context, 0, notificationIntent, PendingIntent.FLAG_CANCEL_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = createBuilder(context, com.nextgis.maplibui.R.string.sync);
        builder.setSmallIcon(com.nextgis.maplibui.R.drawable.ic_action_information_light)
                .setWhen(System.currentTimeMillis())
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setOngoing(false);

        Bitmap largeIcon = NotificationHelper.getLargeIcon(com.nextgis.maplibui.R.drawable.ic_action_information_light, context.getResources());
                builder.setProgress(0, 0, false)
                        .setTicker(context.getString(com.nextgis.maplib.R.string.sync_finished))
                        .setContentTitle(title)
                        .setStyle(new NotificationCompat.BigTextStyle().bigText(message));
                        //.setContentTitle(context.getString(com.nextgis.maplib.R.string.synchronization)).setContentText(context.getString(com.nextgis.maplib.R.string.sync_finished));

        builder.setLargeIcon(largeIcon);
        NotificationManager notificationManager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        notificationManager.notify(NOTIFICATION_ID, builder.build());
    }
}
