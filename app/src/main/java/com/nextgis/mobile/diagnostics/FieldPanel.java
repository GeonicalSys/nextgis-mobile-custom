package com.nextgis.mobile.diagnostics;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Rect;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.nextgis.maplib.util.FieldTrace;
import com.nextgis.mobile.R;
import java.util.Locale;

/** Decor child only; no overlay privilege. Never reads widget text or keystrokes. */
final class FieldPanel extends androidx.appcompat.view.WindowCallbackWrapper implements Runnable {
    private final Window window;
    private final ViewGroup decor;
    private final LinearLayout panel;
    private final TextView time;
    private final Window.OnFrameMetricsAvailableListener frames;
    private boolean detached;
    private long gesture;
    private int moves;

    FieldPanel(Activity a) {
        super(a.getWindow().getCallback());
        window = a.getWindow();
        decor = (ViewGroup)window.getDecorView();
        panel = new LinearLayout(a);
        panel.setBackgroundColor(0xe52c1620);
        time = control(a,"●",v -> a.startActivity(new Intent(a,DiagnosticActivity.class)));
        control(a,a.getString(R.string.field_mark),v -> {
            FieldRecorder.mark();
            Toast.makeText(a,R.string.field_marked,Toast.LENGTH_SHORT).show();
        });
        control(a,a.getString(R.string.field_stop),v -> {
            FieldRecorder.stop(FieldRecorder.current,"user");
            a.startActivity(new Intent(a,DiagnosticActivity.class));
        });
        int wrap = ViewGroup.LayoutParams.WRAP_CONTENT;
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(wrap,wrap,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        WindowInsets insets=decor.getRootWindowInsets();
        params.topMargin = insets==null ? (int)(28*a.getResources().getDisplayMetrics().density) : insets.getSystemWindowInsetTop();
        decor.addView(panel,params);
        window.setCallback(this);
        frames = (w,f,lost) -> {
            FieldRecorder.Session s = FieldRecorder.current;
            if (s!=null && !detached) {
                s.frames.incrementAndGet();
                if (f.getMetric(FrameMetrics.TOTAL_DURATION)>32_000_000L) s.jank.incrementAndGet();
            }
        };
        try {window.addOnFrameMetricsAvailableListener(frames,FieldRecorder.MAIN);}
        catch (RuntimeException ignored) {FieldTrace.event("warning.frames_unavailable");}
        panel.setOnLongClickListener(v -> {
            params.gravity = (params.gravity & Gravity.TOP)==Gravity.TOP ?
                    Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL : Gravity.TOP|Gravity.CENTER_HORIZONTAL;
            params.bottomMargin = insets==null ? 0 : insets.getSystemWindowInsetBottom();
            panel.setLayoutParams(params);
            return true;
        });
        time.setOnLongClickListener(v -> panel.performLongClick());
        run();
    }

    private TextView control(Activity a,String label,View.OnClickListener click) {
        TextView view = new TextView(a);
        int space = (int)(9*a.getResources().getDisplayMetrics().density);
        view.setText(label);
        view.setPadding(space,space,space,space);
        view.setTextColor(Color.WHITE);
        view.setOnClickListener(click);
        panel.addView(view);
        return view;
    }

    @Override public void run() {
        FieldRecorder.Session s=FieldRecorder.current;
        if (detached || s==null || !FieldRecorder.running()) return;
        long seconds=(SystemClock.elapsedRealtime()-s.clock.start)/1000;
        time.setText(String.format(Locale.ROOT,"● %02d:%02d",seconds/60,seconds%60));
        time.postDelayed(this,1000);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (detached || !FieldRecorder.running()) return super.dispatchTouchEvent(e);
        int action=e.getActionMasked();
        long before=SystemClock.uptimeMillis();
        boolean log=action!=MotionEvent.ACTION_MOVE || ++moves%12==0;
        if (action==MotionEvent.ACTION_DOWN) {gesture=FieldTrace.next();moves=0;}
        if (log) try {
            View hit = action==MotionEvent.ACTION_DOWN ? hit(decor,(int)e.getRawX(),(int)e.getRawY(),0) : null;
            String target = hit == null || hit.getId()==View.NO_ID ? "unknown" :
                    hit.getResources().getResourceEntryName(hit.getId());
            FieldTrace.event(action==MotionEvent.ACTION_MOVE?"sample.gesture":"ui.gesture","gesture",gesture,
                    "action",action,"target",target,"enabled",hit!=null&&hit.isEnabled(),"pointers",e.getPointerCount(),
                    "width",decor.getWidth(),"height",decor.getHeight(),"tool",e.getToolType(0));
        } catch (RuntimeException ignored) { }
        boolean handled = super.dispatchTouchEvent(e);
        if (log && action!=MotionEvent.ACTION_MOVE)
            FieldTrace.event("ui.dispatch","gesture",gesture,"action",action,"handled",handled,
                    "duration",SystemClock.uptimeMillis()-before);
        return handled;
    }
    // A hit-test is only a candidate. Actual handling is recorded separately.
    private View hit(View v,int x,int y,int depth) {
        Rect bounds = new Rect();
        if (depth>40 || !v.isShown() || !v.getGlobalVisibleRect(bounds) || !bounds.contains(x,y)) return null;
        if (v instanceof ViewGroup) {
            ViewGroup group=(ViewGroup)v;
            for (int i=group.getChildCount()-1; i>=0; i--) {
                View child=hit(group.getChildAt(i),x,y,depth+1);
                if (child!=null) return child;
            }
        }
        return v.isClickable() ? v : null;
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (!detached && e.getKeyCode()==KeyEvent.KEYCODE_BACK) FieldTrace.event("ui.back","action",e.getAction());
        return super.dispatchKeyEvent(e);
    }
    void detach() {
        detached = true;
        time.removeCallbacks(this);
        if (window.getCallback()==this) window.setCallback(getWrapped());
        try {window.removeOnFrameMetricsAvailableListener(frames);} catch (RuntimeException ignored) {}
        decor.removeView(panel);
    }
}
