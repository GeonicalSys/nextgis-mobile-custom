package com.nextgis.mobile.diagnostics;

import android.content.Context;
import androidx.work.*;
import java.io.*;
import java.util.concurrent.TimeUnit;

public final class FieldWorker extends Worker {
    public FieldWorker(Context context,WorkerParameters params) {super(context,params);}
    static void queue(Context app,String id) {
        OneTimeWorkRequest work = new OneTimeWorkRequest.Builder(FieldWorker.class)
                .setInputData(new Data.Builder().putString("id",id).build())
                .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,30,TimeUnit.SECONDS).build();
        WorkManager.getInstance(app).enqueueUniqueWork("field-"+id,ExistingWorkPolicy.KEEP,work);
    }
    @Override public Result doWork() {
        String id=getInputData().getString("id");
        if (id==null || !id.matches("[0-9a-f]{32}")) return Result.failure();
        File dir=new File(getApplicationContext().getNoBackupFilesDir(),"field-recordings/"+id);
        synchronized (FieldRecorder.REPORT_LOCK) {
            File pending=new File(dir,"queued");
            if (!pending.exists()) return Result.success();
            File uploading=new File(dir,"uploading");
            try {
                FieldReport.write(dir,"uploading","1");
                if (FieldRecorder.observer!=null) FieldRecorder.MAIN.post(FieldRecorder.observer::refresh);
                boolean ok=FieldReport.delivered(dir) || FieldDelivery.submit(dir);
                if (!pending.delete()) return Result.retry();
                return ok ? Result.success() : Result.failure();
            } catch (IOException e) { return Result.retry(); }
            catch (Exception e) {
                try { FieldDelivery.fail(dir,"format"); } catch(IOException ignored) {return Result.retry();}
                pending.delete();
                return Result.failure();
            } finally {
                if (uploading.exists()) uploading.delete();
                if (FieldRecorder.observer!=null) FieldRecorder.MAIN.post(FieldRecorder.observer::refresh);
            }
        }
    }
}
