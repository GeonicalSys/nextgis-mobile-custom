package com.nextgis.mobile.diagnostics;

import android.app.Application;
import android.os.SystemClock;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, sdk = 35)
public class FieldRecorderStageTest {
    @Test public void syncDurationCannotOverwriteTheSessionClock() throws Exception {
        FieldRecorder.Session saved = FieldRecorder.current;
        FieldRecorder.Session session = new FieldRecorder.Session(new File("stage-test"), 100L);
        try {
            FieldRecorder.current = session;
            long before = SystemClock.elapsedRealtime() - session.clock.start;
            session.record("sync.stage", new Object[]{"stage", "scan", "ms", 91000L});
            long after = SystemClock.elapsedRealtime() - session.clock.start;
            JSONObject event = session.events.remove();
            assertEquals("sync.stage", event.getString("event"));
            assertEquals("scan", event.getString("stage"));
            assertEquals(91000L, event.getLong("duration"));
            assertTrue(event.getLong("ms") >= before && event.getLong("ms") <= after);
            assertEquals(0, session.lost.get());
        } finally {
            FieldRecorder.current = saved;
        }
    }
}
