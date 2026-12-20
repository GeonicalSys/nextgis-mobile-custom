package com.nextgis.mobile.datasource;

import android.app.Application;
import android.app.ForegroundServiceStartNotAllowedException;
import android.app.Notification;
import android.content.BroadcastReceiver;
import android.content.Intent;
import com.nextgis.maplib.service.NGWSyncService;
import com.nextgis.maplib.util.NgwSyncIo;
import com.nextgis.maplib.util.NgwSyncProgress;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;
import java.lang.reflect.Field;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, sdk = 35)
@LooperMode(LooperMode.Mode.PAUSED)
public class SyncForegroundPolicyTest {
    public static class Denied extends SyncService {
        int attempts;
        RuntimeException failure;
        @Override void promoteAccountSync(Notification notification) {
            attempts++;
            if (failure != null) throw failure;
        }
    }
    ServiceController<Denied> controller;
    Denied service;
    BroadcastReceiver receiver;
    long generation;

    @Before public void start() throws Exception {
        controller = Robolectric.buildService(Denied.class).create();
        service = controller.get();
        Field field = SyncService.class.getDeclaredField("mForegroundReceiver");
        field.setAccessible(true);
        receiver = (BroadcastReceiver) field.get(service);
        NGWSyncService.markSyncStarted();
        NgwSyncProgress.beginSession(service, 1);
        generation = NgwSyncIo.captureGeneration();
    }

    @After public void stop() {
        NGWSyncService.markSyncFinished();
        NgwSyncProgress.finishSession();
        if (controller != null) controller.destroy();
    }

    private void signal(String action) { receiver.onReceive(service, new Intent(action)); }

    private void verifyDenial(String reason) {
        service.failure = new ForegroundServiceStartNotAllowedException(reason);
        signal(SyncAdapter.SYNC_START);
        signal(NgwSyncProgress.SYNC_PROGRESS);
        signal(SyncAdapter.SYNC_FINISH); // Stale finish while the worker is still present.
        signal(NgwSyncProgress.SYNC_PROGRESS);
        assertEquals(1, service.attempts);
        assertEquals(generation, NgwSyncIo.captureGeneration());
        assertTrue(NgwSyncProgress.snapshot().active);
        NGWSyncService.markSyncFinished();
        signal(SyncAdapter.SYNC_FINISH);
        service.failure = null;
        NGWSyncService.markSyncStarted();
        signal(SyncAdapter.SYNC_START);
        assertEquals(2, service.attempts);
    }

    @Test public void deniedPromotionDoesNotCancelAccountOrRepeatOnProgress() {
        verifyDenial("startForeground not allowed due to mAllowStartForeground false");
    }

    @Test public void bootRestrictionAlsoLeavesBoundAdapterRunning() {
        verifyDenial("FGS type dataSync not allowed to start from BOOT_COMPLETED!");
    }

    @Test public void timeoutStillStopsWorkAndBlocksFurtherNotifications() {
        service.onTimeout(1, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        signal(NgwSyncProgress.SYNC_PROGRESS);
        assertFalse(NgwSyncProgress.snapshot().active);
        assertEquals(0, service.attempts);
    }

    @Test public void exhaustedDataSyncBudgetStillStopsWork() {
        service.failure = new ForegroundServiceStartNotAllowedException("Time limit already exhausted for dataSync");
        signal(SyncAdapter.SYNC_START);
        assertFalse(NgwSyncProgress.snapshot().active);
    }

    @Test public void missingPermissionIsNotAnOptionalPromotionDenial() {
        service.failure = new SecurityException("Permission denied");
        signal(SyncAdapter.SYNC_START);
        assertFalse(NgwSyncProgress.snapshot().active);
    }
}
