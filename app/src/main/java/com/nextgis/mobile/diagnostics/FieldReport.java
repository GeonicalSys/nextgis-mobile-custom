package com.nextgis.mobile.diagnostics;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.content.res.Configuration;
import android.os.*;
import android.util.*;
import com.nextgis.mobile.BuildConfig;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

final class FieldReport {
    private FieldReport() {}
    static List<File> list() {
        File[] dirs = FieldRecorder.root.listFiles(f -> f.isDirectory() &&
                f.getName().matches("[0-9a-f]{32}") && !Files.isSymbolicLink(f.toPath()));
        if (dirs == null) return Collections.emptyList();
        Arrays.sort(dirs, Comparator.comparingLong(File::lastModified).reversed());
        return Arrays.asList(dirs);
    }
    static void erase(File dir) throws IOException {
        if (!dir.getParentFile().equals(FieldRecorder.root) || !dir.getName().matches("[0-9a-f]{32}")
                || Files.isSymbolicLink(dir.toPath())) throw new IOException();
        File[] files = dir.listFiles();
        if (files != null) for (File f : files) if (!f.isDirectory()) Files.deleteIfExists(f.toPath());
        File cache=FieldRecorder.app().getExternalCacheDir();
        if(cache!=null) Files.deleteIfExists(new File(cache,dir.getName()+".zip").toPath());
        Files.deleteIfExists(dir.toPath());
    }
    static boolean expired(File dir) {
        // A job may outlive RETAIN while the device is offline. Only explicit deletion
        // may remove a submitted report which still lacks either acknowledgement.
        if (new File(dir,"queued").exists() || new File(dir,"uploading").exists()) return false;
        if (new File(dir,"sealed").exists() && !delivered(dir)) return false;
        long time = new File(dir,"end").lastModified();
        return time > 0 && System.currentTimeMillis()-time > RecorderPolicy.RETAIN;
    }
    static boolean accepted(File dir, String stage) {
        try {
            String hash=read(dir,"sealed");
            return hash.matches("[0-9a-f]{64}") && hash.equals(read(dir,stage));
        } catch (IOException unavailable) { return false; }
    }
    static boolean delivered(File dir) { return accepted(dir,"uploaded") && accepted(dir,"sent"); }
    static void write(File dir, String name, String data) throws IOException {
        AtomicFile file = new AtomicFile(new File(dir,name));
        FileOutputStream out = file.startWrite();
        try {
            out.write(data.getBytes(StandardCharsets.UTF_8));
            file.finishWrite(out);
        } catch (IOException ex) { file.failWrite(out); throw ex; }
    }
    static String read(File dir, String name) throws IOException {
        File file = new File(dir,name);
        if (file.length()>256*1024) throw new IOException();
        return new String(new AtomicFile(file).readFully(), StandardCharsets.UTF_8);
    }
    static JSONObject header(FieldRecorder.Session s) throws JSONException {
        return new JSONObject().put("schema",2).put("kind","mobile-field-session")
                .put("event_id",s.dir.getName()).put("start",s.wall).put("elapsed",s.clock.start)
                .put("pid",android.os.Process.myPid()).put("flavor",BuildConfig.FLAVOR)
                .put("version",BuildConfig.VERSION_NAME).put("build",BuildConfig.VERSION_CODE)
                .put("revision",BuildConfig.SOURCE_REVISION);
    }
    static JSONObject footer(FieldRecorder.Session s) throws JSONException {
        return new JSONObject().put("reason",s.reason).put("duration",s.end-s.clock.start)
                .put("points",s.points.finish())
                .put("bookmarks",s.marks).put("lost",s.lost.get()).put("samplesLost",s.samplesLost.get())
                .put("counts",new JSONObject(s.counts)).put("highlights",new JSONArray(s.highlights));
    }
    static void recover(File dir, Context app) throws Exception {
        File events = new File(dir,"events.jsonl");
        JSONObject end = new JSONObject().put("reason","interrupted").put("lost","unknown");
        if (!new File(dir,"start").exists()) {
            if (new File(dir,"sealed").exists() || new File(dir,"queued").exists()
                    || new File(dir,"report.zip").exists()) throw new IOException("Missing report identity");
            erase(dir); return;
        }
        if (new File(dir,"sealed").exists()) throw new IOException("Sealed report metadata missing");
        try (RandomAccessFile file = new RandomAccessFile(events,"rw")) {
            long length = file.length(), valid = 0, last = 0, elapsed = 0;
            if (length > RecorderPolicy.RAW) throw new IOException("Oversized journal");
            PointSummary points=new PointSummary();
            JSONArray marks=new JSONArray();
            int bookmarks=0;
            try (InputStream in=new BufferedInputStream(new FileInputStream(events))) {
                ByteArrayOutputStream line=new ByteArrayOutputStream();
                int value;
                while ((value=in.read())!=-1 && line.size()<=65536) {
                    if (value!='\n') { line.write(value); continue; }
                    JSONObject item;
                    try {
                        item=new JSONObject(line.toString("UTF-8"));
                        if (item.getLong("seq")<=last || !item.has("event")) break;
                        last=item.getLong("seq");
                    } catch (JSONException damaged) {break;}
                    elapsed=Math.max(elapsed,item.optLong("ms"));
                    if ("user.bookmark".equals(item.optString("event"))) {
                        bookmarks++;
                        if (marks.length()<100) marks.put(item.optLong("ms")+" ms  user.bookmark");
                    }
                    points.observe(item);
                    valid+=line.size()+1L;
                    line.reset();
                }
            }
            if (valid!=length) {file.setLength(valid); file.getFD().sync();}
            end.put("points",points.finish()).put("bookmarks",bookmarks).put("highlights",marks)
                    .put("duration",elapsed).put("recovered_bytes",valid);
        }
        if (Build.VERSION.SDK_INT >= 30) try {
            JSONObject start = new JSONObject(read(dir,"start"));
            ActivityManager am = app.getSystemService(ActivityManager.class);
            for (ApplicationExitInfo info : am.getHistoricalProcessExitReasons(null,start.getInt("pid"),8)) {
                long age = info.getTimestamp()-start.getLong("start");
                if (age>=0 && age<=RecorderPolicy.LIMIT && app.getPackageName().equals(info.getProcessName())) {
                    end.put("osExitReason",info.getReason()).put("osStatus",info.getStatus()).put("exitTime",info.getTimestamp());
                    break;
                }
            }
        } catch (Exception unavailable) { end.put("osExitReason","unknown"); }
        write(dir,"end",end.toString());
    }

    static void snapshot(File dir, Context app) throws Exception {
        DisplayMetrics m = app.getResources().getDisplayMetrics();
        Configuration c = app.getResources().getConfiguration();
        ActivityManager am = app.getSystemService(ActivityManager.class);
        JSONObject device = new JSONObject().put("brand",Build.BRAND).put("manufacturer",Build.MANUFACTURER)
                .put("model",Build.MODEL).put("device",Build.DEVICE).put("hardware",Build.HARDWARE)
                .put("release",Build.VERSION.RELEASE).put("api",Build.VERSION.SDK_INT)
                .put("patch",Build.VERSION.SECURITY_PATCH).put("firmware",Build.DISPLAY)
                .put("abi",new JSONArray(Arrays.asList(Build.SUPPORTED_ABIS)))
                .put("processors",Runtime.getRuntime().availableProcessors()).put("heapLimit",Runtime.getRuntime().maxMemory())
                .put("memoryClass",am.getMemoryClass()).put("lowRam",am.isLowRamDevice())
                .put("gles",am.getDeviceConfigurationInfo().getGlEsVersion())
                .put("width",m.widthPixels).put("height",m.heightPixels).put("density",m.densityDpi)
                .put("font",c.fontScale).put("orientation",c.orientation).put("uiMode",c.uiMode)
                .put("locales",c.getLocales().toLanguageTags()).put("zone",TimeZone.getDefault().getID());
        PackageInfo pi = app.getPackageManager().getPackageInfo(app.getPackageName(),PackageManager.GET_PERMISSIONS);
        device.put("installed",pi.firstInstallTime).put("updated",pi.lastUpdateTime);
        JSONObject permissions = new JSONObject();
        if (pi.requestedPermissions!=null) for (String p:pi.requestedPermissions)
            permissions.put(p,app.checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED);
        device.put("permissions",permissions);
        JSONObject prefs = new JSONObject();
        SharedPreferences source = androidx.preference.PreferenceManager.getDefaultSharedPreferences(app);
        for (String key : FieldObserver.SAFE_SETTINGS) {
            Object value = source.getAll().get(key);
            if (value instanceof Boolean || value instanceof Number) prefs.put(key,value);
            else prefs.put(key, value == null ? "default" : "configured");
        }
        write(dir,"device",device.put("settings",prefs).toString());
    }

    static String summary(JSONObject start,JSONObject end) {
        return "LISA DIAG-01 / " + start.optString("event_id")+"\n" + start.optString("flavor")
                +" "+start.optString("version")+" ("+start.optInt("build")+")\n"+
                "Stop: "+end.optString("reason")+"\nDuration ms: "+end.optString("duration","unknown")
                +"\nLost: "+end.optString("lost","unknown")+" / samples: "+end.optString("samplesLost","unknown")
                +"\nMarks and warnings (ms from start)\n"+end.optString("highlights","[]")+"\n"
                +PointSummary.text(end);
    }

    /** Sealed on first send. Export without send can be rebuilt with another comment. */
    static File archive(File dir, String comment) throws Exception {
        File zipFile = new File(dir,"report.zip");
        if (new File(dir,"sealed").exists()) {
            if (!zipFile.isFile() || !FieldDelivery.sha(zipFile).equals(read(dir,"sealed")))
                throw new IOException("Unexpected sealed bytes");
            return zipFile;
        }
        JSONObject start = new JSONObject(read(dir,"start")), end = new JSONObject(read(dir,"end"));
        File part = new File(dir,"archive.part");
        try (FileOutputStream out = new FileOutputStream(part);
             ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(out))) {
            entry(zip,"manifest.json",start.toString());
            entry(zip,"summary.txt",summary(start,end));
            entry(zip,"final-state.json",end.toString());
            if (new File(dir,"device").isFile()) entry(zip,"device.json",read(dir,"device"));
            if (!comment.isEmpty()) entry(zip,"comment.txt",comment.substring(0, Math.min(1000,comment.length())));
            zip.putNextEntry(new ZipEntry("events.jsonl"));
            Files.copy(new File(dir,"events.jsonl").toPath(),zip);
            zip.closeEntry();
            zip.finish();
            zip.flush();
            out.getFD().sync();
        }
        try {
            if (part.length()>RecorderPolicy.ZIP) throw new IOException("Report exceeds ZIP size limit");
            validate(part,dir.getName());
            Files.move(part.toPath(),zipFile.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        } finally {Files.deleteIfExists(part.toPath());}
        return zipFile;
    }

    static void validate(File archive,String id) throws IOException {
        if (archive.length()>RecorderPolicy.ZIP) throw new IOException("Oversized archive");
        Set<String> names = new HashSet<>();
        long total=0;
        try (ZipFile zip = new ZipFile(archive)) {
            Enumeration<? extends ZipEntry> entries=zip.entries();
            while(entries.hasMoreElements()) {
                ZipEntry e=entries.nextElement();
                if (e.getSize()<0 || e.getSize()>RecorderPolicy.UNPACKED-total || !names.add(e.getName())
                        || !Arrays.asList("manifest.json","summary.txt","events.jsonl","device.json",
                        "comment.txt","final-state.json").contains(e.getName())) throw new IOException("Invalid report entry");
                total+=e.getSize();
            }
            if(!names.containsAll(Arrays.asList("manifest.json","summary.txt","final-state.json","events.jsonl")))
                throw new IOException("Incomplete report");
            try(InputStream in=zip.getInputStream(zip.getEntry("manifest.json"))) {
                JSONObject manifest=new JSONObject(new String(com.nextgis.maplib.util.UnderlayFiles.readBounded(in,256*1024),
                        StandardCharsets.UTF_8));
                if (!id.equals(manifest.optString("event_id")) || manifest.optInt("schema")!=2)
                    throw new IOException("Report identity changed");
            } catch (JSONException invalid) {throw new IOException("Invalid report manifest",invalid);}
        }
    }

    private static void entry(ZipOutputStream zip,String name,String data) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(data.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}
