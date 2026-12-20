package com.nextgis.mobile.util;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/** A single process startup. All state transitions and window callbacks run on the main thread. */
public final class StartupMapGate {
    private final List<Runnable> windows = new ArrayList<>();
    private volatile boolean loading;

    public boolean isLoading() { return loading; }

    public void start(Executor worker, Executor main, Runnable load) {
        if (loading) throw new IllegalStateException("Map already loading");
        loading = true;
        worker.execute(() -> {
            try {
                load.run();
            } finally {
                main.execute(this::complete);
            }
        });
    }

    public void observe(Runnable ready) {
        if (loading) windows.add(ready);
        else ready.run();
    }

    public void remove(Runnable ready) { windows.remove(ready); }

    private void complete() {
        loading = false;
        List<Runnable> current = new ArrayList<>(windows);
        windows.clear();
        for (Runnable ready : current) ready.run();
    }
}
