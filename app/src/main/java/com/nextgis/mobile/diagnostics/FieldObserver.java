package com.nextgis.mobile.diagnostics;

import android.app.*;
import android.content.*;
import android.net.*;
import android.os.*;
import android.view.*;
import android.widget.Toast;
import com.nextgis.maplib.util.FieldTrace;
import com.nextgis.mobile.R;
import java.util.*;

final class FieldObserver implements Application.ActivityLifecycleCallbacks,
        SharedPreferences.OnSharedPreferenceChangeListener {
    static final List<String> SAFE_SETTINGS = Arrays.asList("save_log","verbose_log","coordinates_format",
            "coordinates_fraction_digits","tracks_min_time","tracks_min_distance","tracks_location_source",
            "track_recording_enabled","track_send","preferred_units","theme","offline_sync");
    final Application app;
    private final Map<Activity,FieldPanel> panels = new IdentityHashMap<>();
    private final SharedPreferences preferences;
    private boolean listening;
    private String shown;
    FieldObserver(Application application) {
        app = application;
        preferences = androidx.preference.PreferenceManager.getDefaultSharedPreferences(app);
    }

    void refresh() {
        boolean active = FieldRecorder.running();
        if (active != listening) {
            if (active) preferences.registerOnSharedPreferenceChangeListener(this);
            else preferences.unregisterOnSharedPreferenceChangeListener(this);
            listening = active;
        }
        for (Map.Entry<Activity,FieldPanel> entry : new ArrayList<>(panels.entrySet())) {
            Activity activity = entry.getKey();
            if (activity instanceof DiagnosticActivity) {
                ((DiagnosticActivity)activity).refresh();
                continue;
            }
            if (active && entry.getValue()==null) {
                try { panels.put(activity,new FieldPanel(activity)); }
                catch (RuntimeException ignored) { FieldTrace.event("warning.ui_probe"); }
            } else if (!active && entry.getValue()!=null) detach(activity);
        }
        String status = FieldRecorder.notice;
        if (!panels.isEmpty() && status != null && !status.equals(shown)) {
            shown = status;
            int text = status.equals("interrupted") ? R.string.field_interrupted :
                    status.equals("storage") ? R.string.field_storage :
                    status.equals("timeout") ? R.string.field_timeout : R.string.field_saved;
            Toast.makeText(app,text,Toast.LENGTH_LONG).show();
        }
        if (active) shown = null;
    }

    private void detach(Activity a) {
        FieldPanel old = panels.put(a,null);
        if (old!=null) old.detach();
    }
    private void stage(Activity a,String label) {
        if (FieldRecorder.running()) {
            String screen = a.getClass().getSimpleName();
            FieldRecorder.Session s = FieldRecorder.current;
            if (s!=null && label.equals("screen.resume")) s.screen = screen;
            FieldTrace.event(label,"activity",screen,"instance",System.identityHashCode(a),
                    "rotation",a.isChangingConfigurations(),"multiWindow",a.isInMultiWindowMode(),
                    "orientation",a.getResources().getConfiguration().orientation);
        }
    }
    @Override public void onActivityCreated(Activity a,Bundle b){stage(a,b==null?"screen.create":"screen.restore");}
    @Override public void onActivityStarted(Activity a){stage(a,"screen.start");}
    @Override public void onActivityResumed(Activity a){panels.put(a,null);stage(a,"screen.resume");if(FieldRecorder.current!=null || FieldRecorder.notice!=null)refresh();}
    @Override public void onActivityPaused(Activity a){stage(a,"screen.pause");detach(a);panels.remove(a);}
    @Override public void onActivityStopped(Activity a){stage(a,"screen.stop");}
    @Override public void onActivitySaveInstanceState(Activity a,Bundle b){stage(a,"screen.save_state");}
    @Override public void onActivityDestroyed(Activity a){stage(a,"screen.destroy");detach(a);panels.remove(a);}

    @Override public void onSharedPreferenceChanged(SharedPreferences prefs,String key) {
        if (SAFE_SETTINGS.contains(key)) {
            Object value = prefs.getAll().get(key);
            FieldTrace.event("settings.change","key",key,"value",value instanceof Boolean || value instanceof Number ? value : "configured");
        }
    }

    void heartbeat(FieldRecorder.Session s) {
        long now = SystemClock.uptimeMillis();
        if (s.ping==0) {
            s.ping=now;
            FieldRecorder.MAIN.post(() -> {
                long delay = SystemClock.uptimeMillis()-s.ping;
                if (delay>=500) s.record("warning.ui_delay",new Object[]{"duration",delay});
                s.ping=0;
            });
        } else if (now-s.ping>=2000 && now-s.reported>=3000) {
            s.reported = now;
            StackTraceElement[] frames = Looper.getMainLooper().getThread().getStackTrace();
            s.record("warning.ui_stall",new Object[]{"duration",now-s.ping});
            for (int i=0; i<Math.min(frames.length,24); i++) {
                StackTraceElement frame = frames[i];
                s.record("ui.stack",new Object[]{"depth",i,"class",frame.getClassName(),
                        "method",frame.getMethodName(),"line",frame.getLineNumber()});
            }
        }
    }
    void metrics(FieldRecorder.Session s) {
        FieldRecorder.MAIN.post(() -> FieldProfile.inspect(app,s));
        ActivityManager.MemoryInfo mem = new ActivityManager.MemoryInfo();
        app.getSystemService(ActivityManager.class).getMemoryInfo(mem);
        Runtime vm = Runtime.getRuntime();
        PowerManager power = app.getSystemService(PowerManager.class);
        BatteryManager battery = app.getSystemService(BatteryManager.class);
        s.record("sample.resources",new Object[]{"heap",vm.totalMemory()-vm.freeMemory(),
                "native",Debug.getNativeHeapAllocatedSize(),"available",mem.availMem,"ram",mem.totalMem,
                "low",mem.lowMemory,"cpuMs",android.os.Process.getElapsedCpuTime(),
                "disk",s.dir.getUsableSpace(),"frames",s.frames.getAndSet(0),"slowFrames",s.jank.getAndSet(0),
                "interactive",power.isInteractive(),"powerSave",power.isPowerSaveMode(),"idle",power.isDeviceIdleMode(),
                "thermal",Build.VERSION.SDK_INT>=29 ? power.getCurrentThermalStatus() : -1,
                "battery",battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY),"charging",battery.isCharging(),
                "fine",app.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==0,
                "coarse",app.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)==0});
        ConnectivityManager cm = app.getSystemService(ConnectivityManager.class);
        NetworkCapabilities n = cm.getNetworkCapabilities(cm.getActiveNetwork());
        s.record("sample.network",new Object[]{"connected",n!=null,
                "validated",n!=null&&n.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
                "vpn",n!=null&&n.hasTransport(NetworkCapabilities.TRANSPORT_VPN),
                "wifi",n!=null&&n.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
                "cell",n!=null&&n.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR),
                "metered",cm.isActiveNetworkMetered(),"background",cm.getRestrictBackgroundStatus()});
    }
}
