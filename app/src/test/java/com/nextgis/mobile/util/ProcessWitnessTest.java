package com.nextgis.mobile.util;

import com.nextgis.maplib.util.MapRuntimeDiagnostics.Checkpoint;
import com.nextgis.mobile.util.AppDiagnostics.Operation;
import com.nextgis.mobile.util.AppDiagnostics.Phase;
import java.util.Arrays;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

public class ProcessWitnessTest {
    private byte[] sample() throws Exception {
        return ProcessWitness.encode(32, 1200L, 229, Operation.SYNC, Phase.START, Checkpoint.LAYER_REQUEST,
                20, 180, 72, 1500, 300, 0);
    }

    @Test public void boundedSampleIdentifiesLastObservedStageAndAgeWithoutInventingCause() throws Exception {
        byte[] sample = sample();
        Map<String,Object> state = ProcessWitness.decode(sample, 32, 1700L, 1000L, 229);
        assertEquals(500L, state.get("age_at_exit_ms"));
        assertEquals("SYNC", state.get("operation"));
        assertEquals("START", state.get("phase"));
        assertEquals("LAYER_REQUEST", state.get("checkpoint"));
        assertEquals(20, state.get("trim_level"));
        assertEquals(0, state.get("system_low"));
        assertEquals(72, state.get("native_mib"));
        assertFalse(state.containsKey("reason"));
        assertFalse(state.containsKey("account"));
        assertFalse(state.containsKey("path"));
        for (var op : Operation.values()) for (var step : Phase.values()) for (var stage : Checkpoint.values()) {
            var bytes = ProcessWitness.encode(32, 1200L, 229, op, step, stage, -1, 180, -1, -1, -1, -1);
            assertTrue(bytes.length <= 128);
            assertFalse(ProcessWitness.decode(bytes, 32, 1700L, 1000L, 229).containsKey("native_mib"));
        }
    }

    @Test public void neverMixProcessesBuildsOrInvalidFrames() throws Exception {
        var bytes = sample();
        assertNull(ProcessWitness.decode(bytes, 33, 1700, 1000, 229));
        assertNull(ProcessWitness.decode(bytes, 32, 1700, 1300, 229));
        assertNull(ProcessWitness.decode(bytes, 32, 1100, 1000, 229));
        assertNull(ProcessWitness.decode(bytes, 32, 1700, 1000, 230));
        assertNull(ProcessWitness.decode(null, 32, 1700, 1000, 229));
        for (int length : new int[]{0, 49, bytes.length - 1, bytes.length + 1, 129})
            assertNull(ProcessWitness.decode(Arrays.copyOf(bytes, length), 32, 1700, 1000, 229));
        bytes[22] = (byte) '#';
        assertNull(ProcessWitness.decode(bytes, 32, 1700, 1000, 229));
    }
}
