package com.nextgis.mobile.util;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.os.Build;
import android.os.Debug;
import android.os.Process;
import android.os.SystemClock;
import com.nextgis.maplib.util.MapRuntimeDiagnostics.Checkpoint;
import com.nextgis.mobile.BuildConfig;
import com.nextgis.mobile.util.AppDiagnostics.Operation;
import com.nextgis.mobile.util.AppDiagnostics.Phase;
import java.io.*;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** A bounded sample held by Android for this PID. No file, URI, project, coordinates or user input. */
final class ProcessWitness {
    private static final int MAGIC = 0x4c535301;
    private static final long MIN_INTERVAL_MS = 2_000L;
    private static final ScheduledThreadPoolExecutor IO = new ScheduledThreadPoolExecutor(1, r -> {
        Thread t = new Thread(r, "diagnostic-process-sample"); t.setDaemon(true); return t;
    });
    private static ActivityManager manager;
    private static long nextAllowed;
    private static boolean scheduled;
    private static Operation operation = Operation.STARTUP;
    private static Phase phase = Phase.START;
    private static Checkpoint checkpoint = Checkpoint.INIT;
    private static int trim = -1;

    private ProcessWitness() { }

    static synchronized void install(Context context) {
        if (Build.VERSION.SDK_INT < 30 || manager != null) return;
        try {
            manager = context.getApplicationContext().getSystemService(ActivityManager.class);
            if (manager != null) {
                com.nextgis.maplib.util.MapRuntimeDiagnostics.setCheckpointObserver(ProcessWitness::checkpoint);
                enqueue();
            }
        } catch (RuntimeException ignored) { /* Optional evidence cannot prevent application startup. */ }
    }

    static synchronized void operation(Operation op, Phase step) {
        if (manager == null || op == null || step == null) return;
        operation = op; phase = step; enqueue();
    }

    static synchronized void checkpoint(Checkpoint next) {
        if (manager == null || next == null || checkpoint == next) return;
        checkpoint = next; enqueue();
    }

    static synchronized void trim(int level) {
        if (manager == null || level < 0 || level > 100) return;
        trim = level; enqueue();
    }

    private static void enqueue() {
        if (scheduled) return;
        scheduled = true;
        try {
            IO.schedule(ProcessWitness::sample, Math.max(0L, nextAllowed - SystemClock.elapsedRealtime()),
                    TimeUnit.MILLISECONDS);
        } catch (RuntimeException ignored) { scheduled = false; }
    }

    @androidx.annotation.RequiresApi(30)
    private static void sample() {
        Operation last; Phase step; Checkpoint point; int level; ActivityManager service;
        long now;
        synchronized (ProcessWitness.class) {
            scheduled = false;
            nextAllowed = SystemClock.elapsedRealtime() + MIN_INTERVAL_MS;
            now = System.currentTimeMillis();
            last = operation; step = phase; point = checkpoint; level = trim; service = manager;
        }
        try {
            Runtime runtime = Runtime.getRuntime();
            int heap = mib(runtime.totalMemory() - runtime.freeMemory());
            int nativeHeap = -1, available = -1, threshold = -1, low = -1;
            try { nativeHeap = mib(Debug.getNativeHeapAllocatedSize()); } catch (RuntimeException unavailable) { }
            try {
                ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
                service.getMemoryInfo(memory);
                available = mib(memory.availMem); threshold = mib(memory.threshold);
                low = memory.lowMemory ? 1 : 0;
            } catch (RuntimeException unavailable) { }
            byte[] bytes = encode(Process.myPid(), now, BuildConfig.VERSION_CODE, last, step, point,
                    level, heap, nativeHeap, available, threshold, low);
            if (bytes.length <= 128) service.setProcessStateSummary(bytes);
        } catch (IOException | RuntimeException ignored) { /* OS may throttle summary updates. */ }
    }

    private static int mib(long bytes) { return bytes < 0 ? -1 : (int) Math.min(Integer.MAX_VALUE, bytes >> 20); }

    static byte[] encode(int pid, long now, int build, Operation last, Phase step, Checkpoint point,
                         int level, int heap, int nativeHeap, int available, int threshold, int low) throws IOException {
        ByteArrayOutputStream raw = new ByteArrayOutputStream(112);
        try (DataOutputStream out = new DataOutputStream(raw)) {
            out.writeInt(MAGIC); out.writeInt(pid); out.writeLong(now); out.writeInt(build);
            out.writeUTF(last.name()); out.writeUTF(step.name()); out.writeUTF(point.name());
            out.writeInt(level); out.writeInt(heap); out.writeInt(nativeHeap);
            out.writeInt(available); out.writeInt(threshold); out.writeInt(low);
        }
        return raw.toByteArray();
    }

    @androidx.annotation.RequiresApi(30)
    static void attach(Map<String,Object> exit, ApplicationExitInfo info, long started, int build) {
        try {
            Map<String,Object> state = decode(info.getProcessStateSummary(), info.getPid(),
                    info.getTimestamp(), started, build);
            if (state != null) exit.put("last_sample", state);
        } catch (RuntimeException ignored) { /* The OS evidence itself is still usable. */ }
    }

    static Map<String,Object> decode(byte[] data, int pid, long ended, long started, int expectedBuild) {
        if (data == null || data.length > 128 || data.length < 50) return null;
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            if (in.readInt() != MAGIC || pid <= 0 || in.readInt() != pid) return null;
            long at = in.readLong();
            int build = in.readInt();
            if (at <= 0 || at < started || at > ended || build <= 0
                    || (expectedBuild > 0 && build != expectedBuild)) return null;
            Map<String,Object> v = new LinkedHashMap<>();
            v.put("schema", 1); v.put("age_at_exit_ms", ended - at); v.put("build", build);
            v.put("operation", Operation.valueOf(in.readUTF()).name());
            v.put("phase", Phase.valueOf(in.readUTF()).name());
            v.put("checkpoint", Checkpoint.valueOf(in.readUTF()).name());
            for (String key : new String[]{"trim_level", "java_mib", "native_mib",
                    "system_available_mib", "system_threshold_mib", "system_low"}) {
                int value = in.readInt();
                if (value < -1 || ("trim_level".equals(key) && value > 100)
                        || ("system_low".equals(key) && value > 1)) return null;
                if (value >= 0) v.put(key, value);
            }
            return in.available() == 0 ? v : null;
        } catch (IOException | RuntimeException malformed) { return null; }
    }
}
