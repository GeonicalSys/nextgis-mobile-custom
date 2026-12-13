package com.nextgis.mobile.diagnostics;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.text.InputFilter;
import android.view.*;
import android.widget.*;
import androidx.core.content.FileProvider;
import com.nextgis.mobile.R;
import com.nextgis.mobile.util.ProductionTelemetry;
import org.json.JSONObject;
import java.io.*;
import java.nio.file.Files;
import java.text.DateFormat;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

public final class DiagnosticActivity extends androidx.appcompat.app.AppCompatActivity {
    public static final int LEGACY=17491;
    private static final ExecutorService FILES=Executors.newSingleThreadExecutor();
    private LinearLayout body;
    private TextView timer;
    private String exportId;
    private boolean busy;
    private int generation;
    private final Runnable tick=new Runnable() {
        public void run() {
            FieldRecorder.Session s=FieldRecorder.current;
            if (timer!=null && s!=null && FieldRecorder.running()) {
                long t=(SystemClock.elapsedRealtime()-s.clock.start)/1000;
                timer.setText(getString(R.string.field_recording)+String.format(Locale.ROOT,"  %02d:%02d / 30:00",t/60,t%60));
                timer.postDelayed(this,1000);
            }
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state!=null) exportId=state.getString("export");
        setTitle(R.string.field_title);
        ScrollView scroll=new ScrollView(this);
        body=new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int gap=(int)(16*getResources().getDisplayMetrics().density);
        body.setPadding(gap,gap,gap,gap*2);
        scroll.addView(body);
        setContentView(scroll);
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(scroll,(v,insets)->{
            androidx.core.graphics.Insets bars=insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);
            return insets;
        });
    }
    @Override protected void onSaveInstanceState(Bundle out) {out.putString("export",exportId);super.onSaveInstanceState(out);}
    @Override protected void onResume(){super.onResume();refresh();}
    @Override protected void onPause(){if(timer!=null)timer.removeCallbacks(tick);super.onPause();}

    private TextView text(String label) {
        TextView t=new TextView(this);
        t.setText(label);t.setTextSize(16);t.setPadding(4,20,4,20);
        body.addView(t);
        return t;
    }
    private void action(int label,Runnable click) {
        Button b=new Button(this);
        b.setText(label);b.setAllCaps(false);
        b.setOnClickListener(v->click.run());body.addView(b);
    }
    private void toast(int message){Toast.makeText(this,message,Toast.LENGTH_LONG).show();}

    void refresh() {
        if (isFinishing() || isDestroyed() || body==null) return;
        int epoch=++generation;
        if (timer!=null) timer.removeCallbacks(tick);
        body.removeAllViews();
        text(getString(R.string.field_title)).setTextSize(23);
        if (busy) {text(getString(R.string.field_busy));return;}
        text(getString(R.string.field_intro));
        if (FieldRecorder.root==null) {text(getString(R.string.field_storage));return;}
        if (FieldRecorder.running()) {
            timer=text("");
            tick.run();
            action(R.string.field_mark,()->{FieldRecorder.mark();toast(R.string.field_marked);});
            action(R.string.field_stop,()->FieldRecorder.stop(FieldRecorder.current,"user"));
            action(R.string.field_back,this::finish);
            return;
        }
        int stored=FieldReport.list().size();
        text(getString(R.string.field_space,stored,6));
        if (stored<6) action(R.string.field_start,()->{if(FieldRecorder.start())finish();else toast(R.string.field_fail);});
        else text(getString(R.string.field_full));
        boolean armed=new File(FieldRecorder.root,"once").exists();
        if (stored<6 || armed) action(armed?R.string.field_cancel:R.string.field_once,()->{
            if (!FieldRecorder.arm(!armed)) toast(R.string.field_fail);
            refresh();
        });
        boolean legacyAvailable=com.nextgis.mobile.util.Logger.isExportEnabled(
                androidx.preference.PreferenceManager.getDefaultSharedPreferences(this));
        if (legacyAvailable) action(R.string.field_previous,()->new AlertDialog.Builder(this)
                .setTitle(R.string.field_previous)
                .setItems(new String[]{getString(R.string.field_normal30),getString(R.string.field_normal24),
                        getString(R.string.field_gps30),getString(R.string.field_gps24)},(dialog,which)->
                    work(()->{
                        File saved=LegacyReport.collect(which>=2,which%2==0?30:1440);
                        return saved==null?()->toast(R.string.field_empty):ProductionTelemetry.enabled()?()->confirm(saved):null;
                    })).show());
        if (legacyAvailable && getCallingActivity()!=null) action(R.string.field_legacy,()->{setResult(RESULT_OK);finish();});
        if (!ProductionTelemetry.enabled()) text(getString(R.string.field_local));
        text(getString(R.string.field_reports)).setTextSize(19);
        FILES.execute(()->{
            for(File dir:FieldReport.list()) {
                try {
                    if (!new File(dir,"end").isFile()) continue;
                    JSONObject end=new JSONObject(FieldReport.read(dir,"end"));
                    JSONObject start=new JSONObject(FieldReport.read(dir,"start"));
                    String error=new File(dir,"error").exists()?FieldReport.read(dir,"error"):null;
                    boolean uploaded=FieldReport.accepted(dir,"uploaded"),delivered=FieldReport.delivered(dir);
                    runOnUiThread(()->{if(epoch==generation && !isDestroyed()) row(dir,start,end,error,uploaded,delivered);});
                } catch(Exception ignored) {
                    runOnUiThread(()->{if(epoch==generation && !isDestroyed()) {text(getString(R.string.field_storage));remove(dir);}});
                }
            }
        });
    }
    private void row(File dir,JSONObject start,JSONObject end,String error,boolean uploaded,boolean delivered) {
        String id=dir.getName();
        String reason=end.optString("reason");
        int label="timeout".equals(reason)?R.string.field_timeout:"interrupted".equals(reason)?R.string.field_interrupted:
                "storage".equals(reason)?R.string.field_storage:"size".equals(reason)?R.string.field_limit:R.string.field_saved;
        String time=DateFormat.getDateTimeInstance().format(new Date(start.optLong("start")));
        text(start.optString("source","DIAG-01")+" · "+time+" · "+new File(dir,"events.jsonl").length()/1024+" KiB\n"+id+"\n"+getString(label)
                +"\n"+getString(R.string.field_marks)+" "+end.optInt("bookmarks")+" · "+getString(R.string.field_lost)+" "+end.optString("lost","?")
                +(end.has("duration")?" · "+end.optLong("duration")/1000+" s":"")).setTextIsSelectable(true);
        boolean pending=new File(dir,"queued").exists();
        action(R.string.field_preview,()->{
            StringBuilder preview=new StringBuilder(getString(start.has("source")?R.string.field_legacy_contents:R.string.field_contents));
            if(start.has("from")) preview.append("\n").append(DateFormat.getDateTimeInstance().format(new Date(start.optLong("from"))))
                    .append(" – ").append(DateFormat.getDateTimeInstance().format(new Date(start.optLong("until"))));
            if(end.optBoolean("limited")) preview.append("\n").append(getString(R.string.field_limited));
            preview.append("\n").append(getString(R.string.field_marks)).append(" ").append(end.optInt("bookmarks"));
            if(end.has("points") && end.optJSONObject("points")!=null && end.optJSONObject("points").optJSONArray("items")!=null)
                preview.append("\n").append(getString(R.string.field_points,end.optJSONObject("points").optJSONArray("items").length()));
            new AlertDialog.Builder(this).setTitle(R.string.field_preview).setMessage(preview.toString())
                    .setPositiveButton(android.R.string.ok,null).show();
        });
        if(delivered) text(getString(R.string.field_sent)+"\n"+id).setTextIsSelectable(true);
        else if(pending) text(getString(uploaded ? R.string.field_part :
                new File(dir,"uploading").isFile()?R.string.field_uploading:R.string.field_pending));
        else if(ProductionTelemetry.enabled()) {
            if(uploaded) text(getString(R.string.field_part));
            if(error!=null) text(getString(R.string.field_error)+"\n"+failure(error));
            action(error==null?R.string.field_send:R.string.field_again,()->confirm(dir));
        }
        action(R.string.field_export,()->{
            exportId=id;
            try {
                startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/zip")
                        .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,id+".zip"),84);
            } catch (ActivityNotFoundException unavailable) { toast(R.string.field_fail); }
        });
        action(R.string.field_share,()->prepare(dir,false,null,""));
        remove(dir);
    }
    private String failure(String code) {
        if ("hash".equals(code) || "format".equals(code) || "event_identity".equals(code))
            return getString(R.string.field_invalid);
        if (code.endsWith("413")) return getString(R.string.field_too_large);
        if ("ack".equals(code) || "event_ack".equals(code)) return getString(R.string.field_bad_ack);
        if (code.endsWith("409")) return getString(R.string.field_collision);
        if (code.endsWith("401") || code.endsWith("403") || "config".equals(code)) return getString(R.string.field_access);
        return getString(R.string.field_retry_info);
    }
    private void remove(File dir) {
        action(R.string.field_delete,()->new AlertDialog.Builder(this).setTitle(R.string.field_delete)
                .setNegativeButton(android.R.string.cancel,null).setPositiveButton(android.R.string.ok,(d,w)->
                    work(()->{
                        androidx.work.WorkManager.getInstance(getApplicationContext()).cancelUniqueWork("field-"+dir.getName());
                        synchronized(FieldRecorder.REPORT_LOCK){FieldReport.erase(dir);}
                        return null;
                    })).show());
    }
    private void confirm(File dir) {
        EditText input=new EditText(this);
        input.setHint(R.string.field_comment);input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(1000)});
        AlertDialog.Builder b=new AlertDialog.Builder(this).setMessage(R.string.field_confirm);
        if(!new File(dir,"sealed").exists()) b.setView(input);
        b.setNegativeButton(android.R.string.cancel,null)
                .setPositiveButton(R.string.field_send,(d,w)->prepare(dir,true,null,input.getText().toString())).show();
    }
    @Override protected void onActivityResult(int code,int result,Intent data) {
        super.onActivityResult(code,result,data);
        if(code==84 && result==RESULT_OK && exportId!=null && exportId.matches("[0-9a-f]{32}") && data!=null && data.getData()!=null)
            prepare(new File(FieldRecorder.root,exportId),false,data.getData(),"");
    }
    private void prepare(File dir,boolean send,Uri target,String comment) {
        work(()->{
            File zip;
            String id=dir.getName();
            synchronized (FieldRecorder.REPORT_LOCK) {
                if(!dir.isDirectory()) throw new IOException();
                if(send && (FieldReport.delivered(dir) || new File(dir,"queued").exists())) return null;
                zip=FieldReport.archive(dir,comment);
                if(send) {
                    if(!new File(dir,"sealed").isFile()) FieldReport.write(dir,"sealed",FieldDelivery.sha(zip));
                    Files.deleteIfExists(new File(dir,"error").toPath());
                    FieldReport.write(dir,"queued","1");
                    FieldWorker.queue(getApplicationContext(),id);
                    return null;
                }
            }
            if(target!=null) {
                try(OutputStream out=getContentResolver().openOutputStream(target,"wt")){
                    if(out==null)throw new IOException();
                    Files.copy(zip.toPath(),out);
                }
                return ()->toast(R.string.field_done);
            } else {
                if(getExternalCacheDir()==null)throw new IOException();
                File file=new File(getExternalCacheDir(),id+".zip");
                Files.copy(zip.toPath(),file.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                Uri uri=FileProvider.getUriForFile(this,getPackageName()+".easypicker.provider",file);
                return ()->startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("application/zip")
                        .putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),null));
            }
        });
    }
    private void work(java.util.concurrent.Callable<Runnable> job) {
        if (busy) return;
        busy=true;refresh();
        FILES.execute(()->{
            try {
                Runnable result=job.call();
                if(result!=null) runOnUiThread(()->{if(!isDestroyed()) {
                    try { result.run(); } catch(ActivityNotFoundException unavailable) { toast(R.string.field_fail); }
                }});
            } catch(Exception e) {runOnUiThread(()->toast(R.string.field_fail));}
            finally {runOnUiThread(()->{busy=false;refresh();});}
        });
    }
}
