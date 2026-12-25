package com.nextgis.mobile.util;

import android.app.Activity;
import android.app.Application;
import android.app.ProgressDialog;
import com.nextgis.maplibui.util.LoadLisaCollectorProject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, sdk = 36)
public class CollectorProgressWindowTest {
    private static boolean finish(Activity activity, ProgressDialog dialog) throws Exception {
        var method = LoadLisaCollectorProject.class.getDeclaredMethod("finishProgress", Activity.class, ProgressDialog.class);
        method.setAccessible(true);
        return (boolean) method.invoke(null, activity, dialog);
    }

    @Test public void liveWindowContinuesOnce() throws Exception {
        var host = Robolectric.buildActivity(Activity.class).setup();
        ProgressDialog progress = ProgressDialog.show(host.get(), "project", "loading");
        assertTrue(finish(host.get(), progress));
        assertFalse(finish(host.get(), progress));
        host.pause().stop().destroy();
    }

    @Test public void lateRepliesNeverOpenAProjectOnARetiredWindow() throws Exception {
        var host = Robolectric.buildActivity(Activity.class).setup();
        ProgressDialog progress = ProgressDialog.show(host.get(), "project", "loading");
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertTrue(progress.getWindow().getDecorView().isAttachedToWindow());
        host.get().getWindowManager().removeViewImmediate(progress.getWindow().getDecorView());
        assertTrue(progress.isShowing());
        assertFalse(finish(host.get(), progress));
        host.pause().stop().destroy();
        assertFalse(finish(host.get(), progress));
    }

    @Test public void finishingOwnerStopsEvenBeforeDestruction() throws Exception {
        var host = Robolectric.buildActivity(Activity.class).setup();
        ProgressDialog progress = ProgressDialog.show(host.get(), "project", "loading");
        host.get().finish();
        assertFalse(finish(host.get(), progress));
        assertFalse(progress.isShowing());
        host.pause().stop().destroy();
    }
}
