package com.nextgis.mobile.diagnostics;

import org.junit.Test;
import static org.junit.Assert.*;

public class RecorderPolicyTest {
    @Test public void exclusiveDeadlineIncludesSleepAndDoesNotSlide() {
        RecorderPolicy policy = new RecorderPolicy(91234);
        assertTrue(policy.accepts(91234));
        for (long delta=1;delta<1800000;delta+=1777) assertTrue(policy.accepts(91234+delta));
        assertTrue(policy.accepts(91234+1799999));
        assertFalse(policy.accepts(91234+1800000));
        assertFalse(policy.accepts(91234+3600000));
        assertFalse(policy.accepts(91233));
        assertFalse(policy.accepts(Long.MAX_VALUE));
    }
    @Test public void nextLaunchRequiresAnExplicitFreshRequest() {
        assertFalse(RecorderPolicy.armed(0,100));
        assertFalse(RecorderPolicy.armed(200,100));
        assertTrue(RecorderPolicy.armed(100,1800099));
        assertFalse(RecorderPolicy.armed(100,1800100));
    }
    @Test public void permanentConflictDoesNotLoop() {
        for(int status:new int[]{400,401,403,409,413}) assertFalse(RecorderPolicy.temporary(status));
        for(int status:new int[]{408,429,500,503}) assertTrue(RecorderPolicy.temporary(status));
    }
}
