package com.nextgis.mobile.util;

import org.junit.Test;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class StartupMapGateTest {
    private final StartupMapGate gate = new StartupMapGate();
    private final ArrayDeque<Runnable> worker = new ArrayDeque<>(), main = new ArrayDeque<>();
    private final List<String> events = new ArrayList<>();

    @Test public void onlyLiveWindowsContinueAndOnlyOnMainAfterLoad() {
        gate.start(worker::add, main::add, () -> events.add("load"));
        Runnable oldWindow = () -> events.add("old");
        gate.observe(oldWindow);
        gate.observe(() -> events.add("new"));
        assertTrue(events.isEmpty());
        worker.remove().run();
        gate.remove(oldWindow);
        assertTrue(gate.isLoading());
        assertEquals(List.of("load"), events);
        main.remove().run();
        gate.observe(() -> events.add("ready"));
        assertFalse(gate.isLoading());
        assertEquals(List.of("load", "new", "ready"), events);
    }

    @Test public void failureDoesNotLeaveTheWindowWaitingOrHideTheError() {
        gate.start(worker::add, main::add, () -> { throw new IllegalStateException("storage"); });
        gate.observe(() -> events.add("retry"));
        assertThrows(IllegalStateException.class, () -> worker.remove().run());
        main.remove().run();
        assertFalse(gate.isLoading());
        assertEquals(List.of("retry"), events);
    }

    @Test public void parallelStartupCannotInterleaveTwoMapLoads() {
        gate.start(worker::add, main::add, () -> events.add("first"));
        assertThrows(IllegalStateException.class,
                () -> gate.start(worker::add, main::add, () -> events.add("other")));
        assertEquals(1, worker.size());
        worker.remove().run();
        main.remove().run();
        assertEquals(List.of("first"), events);
    }
}
