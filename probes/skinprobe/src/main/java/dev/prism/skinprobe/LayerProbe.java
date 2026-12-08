package dev.prism.skinprobe;

import android.accessibilityservice.AccessibilityService;
import android.graphics.*;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.os.Handler;
import android.os.Looper;
import org.json.*;
import java.io.*;
import java.util.*;

/** Temporary visual-only layer. Records allowlisted control bounds, never input or notification text. */
public class LayerProbe extends AccessibilityService {
    private View overlay;
    private Rect sensor;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable inspect = this::inspect;
    private static final Set<String> IDS = new HashSet<>(Arrays.asList("device_entry_icon_view", "device_entry_icon_fg", "device_entry_icon_bg", "start_button", "end_button", "date", "weather_text_view", "date_smartspace_view", "date_smartspace_view_large", "weather_smartspace_view", "weather_smartspace_view_large", "keyguard_pin_view", "keyguard_password_view", "keyguard_pattern_view", "keyguard_bouncer_container", "alternate_bouncer", "pinEntry", "qs_frame", "quick_settings_container", "quick_settings_panel", "clock", "large_clock", "small_clock", "lockscreen_clock_view_large", "lockscreen_clock_view"));
    @Override protected void onServiceConnected() {
        overlay=new View(this) {
            final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                if(getSharedPreferences("probe",MODE_PRIVATE).getBoolean("sensorTrial",false)) {
                    if(sensor!=null && getSystemService(android.app.KeyguardManager.class).isKeyguardLocked()) {
                        p.setStyle(Paint.Style.FILL);p.setColor(0xff77e5e0);canvas.drawCircle(sensor.exactCenterX(),sensor.exactCenterY(),sensor.width()/2f,p);
                        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(7);p.setColor(0xffffffff);canvas.drawCircle(sensor.exactCenterX(),sensor.exactCenterY(),sensor.width()*.22f,p);
                    }
                    return;
                }
                p.setColor(0xff67ffe0);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(8);
                canvas.drawRect(12,200,getWidth()-12,270,p);
                p.setStyle(Paint.Style.FILL);p.setTextSize(38);canvas.drawText("PRISM LAYER TEST · touch passes through",35,250,p);
            }
        };
        WindowManager.LayoutParams params=new WindowManager.LayoutParams(-1,-1,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT);
        params.setFitInsetsTypes(0);params.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        getSystemService(WindowManager.class).addView(overlay,params);
        handler.postDelayed(inspect, 1000);
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) { if (!handler.hasCallbacks(inspect)) handler.postDelayed(inspect, 100); }
    private void inspect() {
        sensor=null;
        JSONArray found = new JSONArray();
        for (AccessibilityWindowInfo window : getWindows()) {
            AccessibilityNodeInfo root=window.getRoot();
            Rect wr=new Rect();window.getBoundsInScreen(wr);
            try { found.put(new JSONObject().put("id","window").put("type",window.getType()).put("active",window.isActive()).put("focused",window.isFocused()).put("bounds",wr.flattenToString()).put("package",root==null ? "null" : String.valueOf(root.getPackageName()))); }catch(JSONException ignored){}
            if(root!=null && "com.android.systemui".contentEquals(root.getPackageName()==null ? "" : root.getPackageName())) scan(root,found,0);
        }
        try(FileOutputStream out=openFileOutput("bounds.json",MODE_PRIVATE)) { out.write(found.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)); }
        catch(IOException ignored) {}
        if(overlay!=null)overlay.invalidate();
    }
    private void scan(AccessibilityNodeInfo node,JSONArray out,int depth) {
        if(depth>40)return;
        String full=node.getViewIdResourceName();
        if("com.android.systemui:id/device_entry_icon_view".equals(full) && node.isVisibleToUser()) {sensor=new Rect();node.getBoundsInScreen(sensor);}
        if(out.length()<400) {
            Rect r=new Rect();node.getBoundsInScreen(r);
            try { out.put(new JSONObject().put("id",full).put("class",node.getClassName()).put("clickable",node.isClickable()).put("longClick",node.isLongClickable()).put("visible",node.isVisibleToUser()).put("bounds",r.flattenToString())); } catch(JSONException ignored) {}
        }
        for(int i=0;i<node.getChildCount();i++) { AccessibilityNodeInfo child=node.getChild(i);if(child!=null)scan(child,out,depth+1); }
    }
    @Override public void onInterrupt() {}
    @Override public void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if(overlay!=null)getSystemService(WindowManager.class).removeView(overlay);
        super.onDestroy();
    }
}
