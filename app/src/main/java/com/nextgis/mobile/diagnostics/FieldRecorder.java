package com.nextgis.mobile.diagnostics;

import android.app.Application;
import android.os.*;
import android.os.Process;
import com.nextgis.maplib.util.FieldTrace;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** One process owns the session. It is never resumed on cold start. */
public final class FieldRecorder {
    static final ScheduledThreadPoolExecutor IO = new ScheduledThreadPoolExecutor(1,
            r -> new Thread(r, "field-journal"));
    static final Handler MAIN = new Handler(Looper.getMainLooper());
    static final Object REPORT_LOCK = new Object();
    static volatile File root;
    static volatile Session current;
    static volatile String notice;
    static FieldObserver observer;

    private FieldRecorder() {}
    static Application app() { return observer.app; }
    public static void install(Application app) {
        try {
            if (observer != null) return;
            root = new File(app.getNoBackupFilesDir(), "field-recordings");
            observer = new FieldObserver(app);
            app.registerActivityLifecycleCallbacks(observer);
            // Consume before bootstrap. There is no persistent "recording enabled" bit.
            File arm = new File(root, "once");
            if (arm.isFile()) {
                long at = arm.lastModified();
                if (arm.delete() && RecorderPolicy.armed(at, System.currentTimeMillis())) start();
            }
            IO.execute(() -> {
                synchronized (REPORT_LOCK) {
                    for (File dir : FieldReport.list()) {
                        if (current != null && current.dir.equals(dir)) continue;
                        try {
                            if (!new File(dir, "end").exists()) {
                                FieldReport.recover(dir, app);
                                notice = "interrupted";
                            }
                            Files.deleteIfExists(new File(dir,"uploading").toPath());
                            if (FieldReport.expired(dir)) FieldReport.erase(dir);
                            else if (new File(dir, "queued").exists()) FieldWorker.queue(app, dir.getName());
                        } catch (Exception ignored) { notice = "storage"; }
                    }
                }
            });
        } catch (RuntimeException ignored) { notice = "storage"; }
    }

    static boolean arm(boolean enable) {
        File f = new File(root, "once");
        try {
            if (!enable) return !f.exists() || f.delete();
            if (current != null) return false;
            root.mkdirs();
            return f.createNewFile() || f.setLastModified(System.currentTimeMillis());
        } catch (IOException | RuntimeException e) { return false; }
    }

    static boolean start() { return begin(0); }

    static synchronized boolean begin(long past) {
        if (past!=0 && (!com.nextgis.mobile.BuildConfig.FIELD_VERIFICATION || past<0 || past>=RecorderPolicy.LIMIT)) return false;
        if (current != null || observer == null || !arm(false)) return false;
        Session s = new Session(new File(root, UUID.randomUUID().toString().replace("-", "")),past);
        notice = null;
        current = s;
        FieldTrace.attach(s::record);
        IO.execute(s::open);
        MAIN.post(observer::refresh);
        return true;
    }

    static boolean running() {
        Session s = current;
        if (s == null) return false;
        if (s.clock.accepts(SystemClock.elapsedRealtime())) return true;
        stop(s, "timeout");
        return false;
    }

    static synchronized void stop(Session s, String reason) {
        if (s == null || current != s) return;
        long now = SystemClock.elapsedRealtime();
        FieldTrace.attach(null);
        synchronized (s) {
            current = null;
            s.end = Math.min(now, s.clock.start + RecorderPolicy.LIMIT);
            s.reason = s.clock.accepts(now) ? reason : "timeout";
        }
        if (s.tick != null) s.tick.cancel(false);
        IO.execute(s::close);
        MAIN.post(observer::refresh);
    }

    static void mark() {
        if (running()) FieldTrace.event("user.bookmark");
    }

    static final class Session {
        final RecorderPolicy clock;
        final PointSummary points=new PointSummary();
        final long wall = System.currentTimeMillis();
        final File dir;
        final ArrayBlockingQueue<JSONObject> events = new ArrayBlockingQueue<>(1024);
        final AtomicInteger lost = new AtomicInteger(), samplesLost = new AtomicInteger();
        final AtomicInteger frames = new AtomicInteger(), jank = new AtomicInteger();
        long seq, end, lastSample, lastFlush;
        volatile long bytes;
        volatile String reason;
        volatile ScheduledFuture<?> tick;
        FileOutputStream stream;
        BufferedOutputStream buffer;
        volatile long ping, reported;
        volatile String screen = "startup";
        int marks, lastProfile;
        long samplePeriod;
        int sampleCount;
        private synchronized boolean admit(long now) {
            if (now - samplePeriod >= 1000) { samplePeriod = now; sampleCount = 0; }
            return ++sampleCount<=28 && bytes < 16*1024*1024 && events.remainingCapacity()>=256;
        }
        final Map<String, Integer> counts = new TreeMap<>();
        final ArrayList<String> highlights = new ArrayList<>();

        Session(File directory,long past) { dir = directory; clock = new RecorderPolicy(SystemClock.elapsedRealtime()-past); }

        void record(String label, Object[] fields) {
            if (current != this) return;
            long now = SystemClock.elapsedRealtime();
            if (!clock.accepts(now)) { stop(this, "timeout"); return; }
            boolean sample = label.startsWith("sample.");
            if (sample && !admit(now)) { samplesLost.incrementAndGet(); return; }
            try {
                JSONObject item = new JSONObject().put("event", label).put("ms", now-clock.start)
                        .put("session",dir.getName())
                        .put("wall", System.currentTimeMillis()).put("pid", Process.myPid())
                        .put("tid", Process.myTid()).put("screen", screen);
                for (int i=0; i+1<fields.length; i+=2) {
                    Object v = fields[i+1];
                    if (v instanceof String) v = ((String)v).substring(0, Math.min(160, ((String)v).length()));
                    else if (!(v instanceof Number || v instanceof Boolean)) continue;
                    String key = (String) fields[i];
                    // Library sync metrics use ms for the duration, never for the session clock.
                    if ("sync.stage".equals(label) && "ms".equals(key)) key = "duration";
                    item.put(key, v);
                }
                synchronized (this) {
                    if (current != this || !clock.accepts(SystemClock.elapsedRealtime())) return;
                    item.put("seq", ++seq);
                    if (!events.offer(item)) (sample ? samplesLost : lost).incrementAndGet();
                }
            } catch (Exception e) { lost.incrementAndGet(); }
        }

        void open() {
            try {
                if (FieldReport.list().size() >= 6 || !dir.mkdirs() || dir.getUsableSpace() < 16*1024*1024)
                    throw new IOException();
                stream = new FileOutputStream(new File(dir,"events.jsonl"));
                buffer = new BufferedOutputStream(stream);
                FieldReport.write(dir, "start", FieldReport.header(this).toString());
                try { FieldReport.snapshot(dir, observer.app); }
                catch (Exception unavailable) { record("warning.snapshot_unavailable",new Object[]{}); }
                synchronized (FieldRecorder.class) {
                    if (current == this) tick = IO.scheduleWithFixedDelay(this::pump, 0, 250, TimeUnit.MILLISECONDS);
                }
            } catch (Exception e) { stop(this, "storage"); }
        }

        void pump() {
            if (current != this || !running()) return;
            try {
                long now = SystemClock.elapsedRealtime();
                drain(512);
                if (now-lastFlush >= 2000) {
                    buffer.flush();
                    stream.getFD().sync();
                    lastFlush = now;
                    if (dir.getUsableSpace()<8*1024*1024) { stop(this,"storage"); return; }
                }
                observer.heartbeat(this);
                if (now-lastSample>=3000) {
                    lastSample = now;
                    observer.metrics(this);
                }
            } catch (IOException e) { stop(this, "storage"); }
            catch (RuntimeException e) { lost.incrementAndGet(); }
        }

        void drain(int limit) throws IOException {
            for (int n=0; n<limit; n++) {
                JSONObject item = events.poll();
                if (item == null) break;
                String label = item.optString("event");
                byte[] line = (item.toString()+"\n").getBytes(StandardCharsets.UTF_8);
                if (bytes+line.length > RecorderPolicy.RAW - 256*1024) {
                    lost.addAndGet(events.size()+1);
                    events.clear();
                    stop(this, "size");
                    return;
                }
                buffer.write(line);
                bytes += line.length;
                points.observe(item);
                counts.merge(label, 1, Integer::sum);
                boolean mark = label.equals("user.bookmark");
                if (mark) marks++;
                if ((mark || label.startsWith("warning.") || label.startsWith("error."))
                        && highlights.size()<100) highlights.add(item.optLong("ms")+" ms  "+label+"  "+item.optString("screen"));
            }
        }

        void close() {
            try {
                if (buffer == null) throw new IOException();
                try (BufferedOutputStream output = buffer) {
                    drain(1024);
                    output.flush();
                    stream.getFD().sync();
                }
                FieldReport.write(dir, "end", FieldReport.footer(this).toString());
                notice = reason;
            } catch (Exception e) {
                notice = "storage";
                try { if (dir.isDirectory() && !new File(dir,"end").exists()) FieldReport.recover(dir, observer.app); }
                catch (Exception deferred) { /* the next startup can retry with more storage */ }
            }
            MAIN.post(observer::refresh);
        }
    }
}
