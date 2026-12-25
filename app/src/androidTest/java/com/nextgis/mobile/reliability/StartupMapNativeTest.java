package com.nextgis.mobile.reliability;

import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.preference.PreferenceManager;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.nextgis.maplib.map.MapBase;
import com.nextgis.mobile.MainApplication;
import com.nextgis.mobile.activity.MainActivity;
import com.nextgis.mobile.util.AppSettingsConstants;
import com.nextgis.mobile.util.VerificationEnvironment;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class StartupMapNativeTest {
    @Test(timeout = 90000) public void aSlowSavedMapDoesNotBlockTheWindowOrRestoreOldFragments() throws Exception {
        var instrumentation = InstrumentationRegistry.getInstrumentation();
        var app = (MainApplication) instrumentation.getTargetContext().getApplicationContext();
        VerificationEnvironment.requireIsolated(app);
        if (!VerificationEnvironment.isEmulator()) {
            assertEquals("Saved map startup must use the isolated verification package on a phone",
                    VerificationEnvironment.PACKAGE, instrumentation.getTargetContext().getPackageName());
        }
        Handler main = new Handler(Looper.getMainLooper());
        CountDownLatch initial = new CountDownLatch(1);
        instrumentation.runOnMainSync(() -> app.startupMap.observe(initial::countDown));
        assertTrue(initial.await(30, TimeUnit.SECONDS));
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(app);
        String intro = AppSettingsConstants.KEY_PREF_INTRO;
        boolean present = prefs.contains(intro), previous = prefs.getBoolean(intro, false);
        MapBase before = app.getMap();
        CountDownLatch release = new CountDownLatch(1), loaded = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        try {
            assertTrue(prefs.edit().putBoolean(intro, true).commit());
            instrumentation.runOnMainSync(() -> app.startupMap.start(
                    r -> new Thread(r, "SavedMapTest").start(), main::post, () -> {
                        try {
                            assertNotSame(Looper.getMainLooper(), Looper.myLooper());
                            assertTrue(release.await(30, TimeUnit.SECONDS));
                            app.resetMap();
                        } catch (Throwable error) { failure.set(error); }
                        finally { loaded.countDown(); }
                    }));
            try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
                scenario.onActivity(a -> {
                    assertNull(a.getMapFragment());
                    assertNull(app.loadedDiagnosticMap());
                });
                scenario.recreate();
                scenario.onActivity(a -> assertNull(a.getMapFragment()));
                CountDownLatch pulse = new CountDownLatch(1);
                main.post(pulse::countDown);
                assertTrue("Main thread stalled", pulse.await(2, TimeUnit.SECONDS));
                release.countDown();
                assertTrue("Saved map reload timed out", loaded.await(30, TimeUnit.SECONDS));
                if (failure.get() != null) throw new AssertionError(failure.get());
                MapBase after = app.getMap();
                assertNotSame(before, after);
                assertEquals(before.getPath(), after.getPath());
                long deadline = android.os.SystemClock.uptimeMillis() + 20000;
                AtomicReference<Object> fragment = new AtomicReference<>();
                do {
                    instrumentation.waitForIdleSync();
                    scenario.onActivity(a -> fragment.set(a.getMapFragment()));
                    if (fragment.get() != null) break;
                    Thread.sleep(80);
                } while (android.os.SystemClock.uptimeMillis() < deadline);
                assertNotNull("Missing map after restart", fragment.get());
                scenario.onActivity(a -> {
                    assertSame(after, app.getMap());
                    assertSame(after, app.loadedDiagnosticMap());
                });
            }
        } finally {
            release.countDown();
            if (present) prefs.edit().putBoolean(intro, previous).commit();
            else prefs.edit().remove(intro).commit();
        }
    }
}
