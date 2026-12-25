package com.nextgis.mobile.reliability;

import android.Manifest;
import android.accessibilityservice.AccessibilityService;
import android.app.Instrumentation;
import android.content.Context;
import android.content.IntentFilter;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.preference.PreferenceManager;
import android.provider.Settings;
import android.view.View;
import android.view.inspector.WindowInspector;
import android.widget.Button;
import android.widget.PopupMenu;

import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.nextgis.maplib.util.PermissionUtil;
import com.nextgis.maplib.util.SettingsConstants;
import com.nextgis.maplibui.service.TrackerService;
import com.nextgis.maplibui.util.SettingsConstantsUI;
import com.nextgis.mobile.activity.MainActivity;
import com.nextgis.mobile.util.AppSettingsConstants;
import com.nextgis.mobile.util.VerificationEnvironment;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Scanner;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

import static org.junit.Assert.*;

/** Exercises the real Android settings screen and the recording permission dialog. */
@RunWith(AndroidJUnit4.class)
public class TrackPermissionSettingsTest {
    private final Instrumentation inst = InstrumentationRegistry.getInstrumentation();
    private final Context app = inst.getTargetContext();

    private void await(String label, BooleanSupplier condition) throws Exception {
        long end = SystemClock.elapsedRealtime() + 25000;
        while (SystemClock.elapsedRealtime() < end) {
            if (condition.getAsBoolean()) return;
            Thread.sleep(100);
        }
        fail(label);
    }

    private boolean settingsButton(boolean click) {
        AtomicBoolean found = new AtomicBoolean();
        inst.runOnMainSync(() -> {
            for (View root : WindowInspector.getGlobalWindowViews()) {
                View candidate = root.findViewById(android.R.id.button1);
                if (candidate instanceof Button && candidate.isShown() && root.hasWindowFocus()
                        && app.getString(com.nextgis.maplibui.R.string.action_settings)
                            .contentEquals(((Button) candidate).getText())) {
                    found.set(!click || candidate.performClick());
                    break;
                }
            }
        });
        return found.get();
    }

    private void request(ActivityScenario<MainActivity> scenario, Instrumentation.ActivityMonitor monitor,
                         int attempt) throws Exception {
        scenario.onActivity(activity -> {
            PopupMenu menu = new PopupMenu(activity, activity.findViewById(android.R.id.content));
            activity.askBackgroundPerm(menu.getMenu().add("Track"));
        });
        await("Track permission dialog", () -> settingsButton(true));
        await("Open this app's settings exactly once", () -> monitor.getHits() == attempt
                && scenario.getState() == Lifecycle.State.CREATED);
        SystemClock.sleep(900);
        assertEquals("Settings should not immediately close", Lifecycle.State.CREATED, scenario.getState());
    }

    private void back(ActivityScenario<MainActivity> scenario) throws Exception {
        assertTrue(inst.getUiAutomation().performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK));
        await("Return to map", () -> scenario.getState() == Lifecycle.State.RESUMED);
        inst.waitForIdleSync();
    }

    @Test public void settingsStayOpenCancelDoesNotLoopAndSecondGrantStartsOneTrack() throws Exception {
        VerificationEnvironment.requireIsolated(app);
        assertTrue(VerificationEnvironment.isEmulator());
        assertEquals(VerificationEnvironment.PACKAGE, app.getPackageName());
        assertTrue(PermissionUtil.hasLocationPermissions(app));
        assertFalse(PermissionUtil.hasBackgroundLocationPermissions(app));
        assertFalse(TrackerService.hasRecordingSession(app));
        assertTrue(PreferenceManager.getDefaultSharedPreferences(app).edit()
                .putBoolean(AppSettingsConstants.KEY_PREF_INTRO, true)
                .putBoolean("battery_dont_show_pref", true)
                .putBoolean(SettingsConstants.KEY_PREF_TRACK_SEND, false)
                .putString(SettingsConstants.KEY_PREF_GNSS_INPUT, "system")
                .putBoolean(SettingsConstantsUI.KEY_PREF_SHOW_GEO_DIALOG, false).commit());

        IntentFilter details = new IntentFilter(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        details.addDataScheme("package");
        details.addDataSchemeSpecificPart(app.getPackageName(), android.os.PatternMatcher.PATTERN_LITERAL);
        Instrumentation.ActivityMonitor monitor = inst.addMonitor(details, null, false);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            request(scenario, monitor, 1);
            back(scenario);
            assertFalse(settingsButton(false));
            assertFalse(TrackerService.hasRecordingSession(app));
            assertFalse(PermissionUtil.hasBackgroundLocationPermissions(app));
            request(scenario, monitor, 2);
            String command = "pm grant " + VerificationEnvironment.PACKAGE + " "
                    + Manifest.permission.ACCESS_BACKGROUND_LOCATION;
            try (Scanner s = new Scanner(new ParcelFileDescriptor.AutoCloseInputStream(
                    inst.getUiAutomation().executeShellCommand(command)), "UTF-8")) {
                s.useDelimiter("\\A");
                if (s.hasNext()) fail(s.next());
            }
            await("Background access granted", () -> PermissionUtil.hasBackgroundLocationPermissions(app));
            back(scenario);
            await("Resume the requested start", TrackerService::isTrackRecordingActive);
            String id = TrackerService.getRecordingSessionId(app);
            assertNotNull(id);
            scenario.moveToState(Lifecycle.State.CREATED);
            scenario.moveToState(Lifecycle.State.RESUMED);
            assertEquals(id, TrackerService.getRecordingSessionId(app));
            assertEquals(2, monitor.getHits());
        } finally {
            inst.removeMonitor(monitor);
            if (TrackerService.hasRecordingSession(app)) {
                inst.runOnMainSync(() -> assertTrue(TrackerService.stopRecording(app,
                        TrackerService.getRecordingSessionId(app), "native-test-cleanup")));
                await("End test track", () -> !TrackerService.hasRecordingSession(app));
            }
        }
    }
}
