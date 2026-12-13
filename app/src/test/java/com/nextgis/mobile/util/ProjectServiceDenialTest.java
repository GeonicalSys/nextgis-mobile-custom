package com.nextgis.mobile.util;

import android.app.ForegroundServiceStartNotAllowedException;
import android.app.Service;
import android.content.ComponentName;
import android.content.ContextWrapper;
import android.content.Intent;
import android.os.DeadSystemException;
import com.nextgis.maplib.map.MapBase;
import com.nextgis.maplib.util.NgwSyncIo;
import com.nextgis.maplib.util.NgwSyncProgress;
import com.nextgis.maplib.util.SyncWorkspaceSession;
import com.nextgis.maplibui.service.ForegroundFillPolicy;
import com.nextgis.maplibui.service.LayerFillService;
import com.nextgis.maplibui.util.CollectorImportJournal;
import com.nextgis.maplibui.util.ProjectOperationCoordinator;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, application = SyncRecoveryJournalConfirmationTest.ModelApplication.class,
        shadows = SyncRecoveryJournalConfirmationTest.QuietLog.class)
public class ProjectServiceDenialTest {
    private static ForegroundServiceStartNotAllowedException quota() {
        return new ForegroundServiceStartNotAllowedException(
                "Time limit already exhausted for foreground service type dataSync");
    }

    public static class DeniedService extends LayerFillService {
        int denyAt, calls;
        @Override protected void startForegroundDataSync() {
            if (++calls == denyAt) throw quota();
        }
    }

    @Test public void androidRefusalAndSystemDeathHaveNarrowBoundaries() {
        assertEquals("data_sync_quota", ForegroundFillPolicy.denial(quota()));
        assertEquals("foreground_not_allowed", ForegroundFillPolicy.denial(
                new ForegroundServiceStartNotAllowedException("background")));
        RuntimeException system = new RuntimeException(new DeadSystemException());
        assertFalse(NgwSyncProgress.publishUi(() -> { throw system; }));
        try {
            NgwSyncProgress.publishUi(() -> { throw new SecurityException("not a dead system"); });
            fail();
        } catch (SecurityException expected) { }
    }

    @Test public void launchDenialReleasesTheReservation() throws Exception { refusal(0); }
    @Test public void quotaAtCreationReleasesTheExactTicketAndKeepsTheJournal() throws Exception { refusal(1); }
    @Test public void quotaAtDeliveryReleasesTheExactTicketAndKeepsTheJournal() throws Exception { refusal(2); }

    private void refusal(int stage) throws Exception {
        var app = (SyncRecoveryJournalConfirmationTest.ModelApplication) RuntimeEnvironment.getApplication();
        MapBase previous = MapBase.getActiveInstance();
        var map = new SyncRecoveryJournalConfirmationTest.ModelMap(app, new File(app.getFilesDir(), "fill/map.ngm"));
        app.model = map;
        List<String> stages = new ArrayList<>();
        try (SyncWorkspaceSession session = new SyncWorkspaceSession(map, "fill", NgwSyncIo.captureGeneration(),
                (layer, phase, status, req, attempt, error) -> stages.add(phase));
             SyncWorkspaceSession.Scope ignored = session.enter()) {
            CollectorImportJournal.Snapshot journal = new CollectorImportJournal.Snapshot();
            journal.groupId = 73; journal.accountName = "demo"; journal.projectUid = "fill";
            journal.remoteIds = journal.fullProjectRemoteIds = new long[]{12};
            journal.names = new String[]{"test"}; journal.configJsons = new String[]{null};
            journal.formIds = new long[]{0}; journal.editables = new boolean[]{true};
            assertTrue(CollectorImportJournal.save(app, journal));
            Intent input = new Intent(app, LayerFillService.class).setAction(LayerFillService.ACTION_ADD_BATCH);
            ContextWrapper simulated = new ContextWrapper(app) {
                @Override public ComponentName startForegroundService(Intent intent) {
                    if (stage == 0) throw quota();
                    return intent.getComponent();
                }
            };
            assertEquals(stage != 0, LayerFillService.startFillIntent(simulated, input));
            if (stage != 0) {
                assertTrue(ProjectOperationCoordinator.isBusy());
                assertFalse(session.isQuiet());
                var controller = Robolectric.buildService(DeniedService.class);
                controller.get().denyAt = stage;
                controller.create();
                try {
                    assertEquals(Service.START_NOT_STICKY, controller.get().onStartCommand(input, 0, 7));
                    assertEquals(stage, controller.get().calls);
                } finally { controller.destroy(); }
            }
            assertTrue(session.hasFailed());
            assertFalse(session.isCancelled());
            assertTrue(session.isQuiet());
            assertFalse(ProjectOperationCoordinator.isBusy());
            assertFalse(app.isLayerFillServiceBusy());
            assertEquals(List.of("fill_" + new String[]{"launch", "create", "delivery"}[stage]
                    + "_data_sync_quota"), stages);
            assertArrayEquals(new long[]{12}, CollectorImportJournal.load(app).remoteIds);
            CollectorImportJournal.clear(app);
        } finally {
            SyncRecoveryJournalConfirmationTest.ModelMap.restoreActive(previous);
        }
    }
}
