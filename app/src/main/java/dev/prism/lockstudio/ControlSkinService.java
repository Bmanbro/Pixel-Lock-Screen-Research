package dev.prism.lockstudio;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.*;
import android.graphics.Canvas;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.os.*;
import android.view.*;
import android.view.accessibility.*;

/** Optional, visual-only skin. No touch, gestures, node actions, text input, or authentication actions. */
public class ControlSkinService extends AccessibilityService implements SharedPreferences.OnSharedPreferenceChangeListener {
    static final String PREFS="prism_control_skin";
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable scan=this::scan;
    private final Runnable unlockGuard=new Runnable() {
        @Override public void run() {
            if(state==null)return;
            if(!getSystemService(KeyguardManager.class).isDeviceLocked()) {invalidateState();return;}
            handler.postDelayed(this,50);
        }
    };
    private View overlay;
    private ControlSkinArtwork artwork;
    private ControlSkinState state;
    private ControlSkinState candidate;
    private long paintedMinute=-1;
    private long wakeSceneUntil;
    private long layoutWaitStarted;
    private final Runnable finishWakeScene=() -> {if(overlay!=null)overlay.invalidate();};
    private boolean registered;
    private final BroadcastReceiver events=new BroadcastReceiver() {
        @Override public void onReceive(Context c,Intent i) {
            if(Intent.ACTION_SCREEN_ON.equals(i.getAction())) {handler.removeCallbacks(scan);scan();}
            else {invalidateState();schedule(0);}
        }
    };
    private final DisplayManager.DisplayListener displays=new DisplayManager.DisplayListener() {
        public void onDisplayAdded(int id) {invalidateState();}
        public void onDisplayRemoved(int id) {invalidateState();}
        public void onDisplayChanged(int id) {
            if(id!=Display.DEFAULT_DISPLAY)return;
            if(!eligible())invalidateState();else schedule(0);
        }
    };
    static boolean requested(Context c) {return c.getSharedPreferences(PREFS,MODE_PRIVATE).getBoolean("enabled",false);}
    static void request(Context c,boolean enabled) {c.getSharedPreferences(PREFS,MODE_PRIVATE).edit().putBoolean("enabled",enabled).apply();}
    @Override protected void onServiceConnected() {
        if(overlay!=null)return;
        artwork=new ControlSkinArtwork(this);
        overlay=new View(this) {
            @Override protected void onDraw(Canvas canvas) {
                if(state!=null && eligible()) {
                    SceneSettings style=SceneSettings.load(ControlSkinService.this);
                    // SystemUI's black reveal is below this window. During wake, reconstruct the
                    // whole matching scene instead of exposing bright control-sized photo islands.
                    if(SystemClock.uptimeMillis()<wakeSceneUntil)artwork.drawBackdrop(canvas,getWidth(),getHeight(),style);
                    artwork.draw(canvas,getWidth(),getHeight(),style,state);
                }
            }
        };
        overlay.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        WindowManager.LayoutParams p=new WindowManager.LayoutParams(-1,-1,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);
        p.setFitInsetsTypes(0);p.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        getSystemService(WindowManager.class).addView(overlay,p);
        for(String name:new String[]{PREFS,SceneSettings.PREFS,NativeClock.PREFS})getSharedPreferences(name,MODE_PRIVATE).registerOnSharedPreferenceChangeListener(this);
        IntentFilter filter=new IntentFilter();filter.addAction(Intent.ACTION_SCREEN_OFF);filter.addAction(Intent.ACTION_SCREEN_ON);filter.addAction(Intent.ACTION_USER_PRESENT);filter.addAction(Intent.ACTION_WALLPAPER_CHANGED);
        registerReceiver(events,filter,Context.RECEIVER_NOT_EXPORTED);getSystemService(DisplayManager.class).registerDisplayListener(displays,handler);registered=true;
        schedule(0);
    }
    private boolean eligible() {
        Display display=getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
        return requested(this) && NativeClock.supported() && NativeClock.applied(this) && NativeClock.wallpaperApplied(this)
            && getSystemService(PowerManager.class).isInteractive() && display!=null && display.getState()==Display.STATE_ON
            && getSystemService(KeyguardManager.class).isKeyguardLocked()
            && getSystemService(KeyguardManager.class).isDeviceLocked();
    }
    private void invalidateState() {state=null;candidate=null;layoutWaitStarted=0;if(overlay!=null)overlay.invalidate();handler.removeCallbacks(scan);handler.removeCallbacks(unlockGuard);}
    private void schedule(long delay) {if(overlay!=null) {handler.removeCallbacks(scan);handler.postDelayed(scan,delay);}}
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        int type=event.getEventType();
        boolean transition=type==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || type==AccessibilityEvent.TYPE_WINDOWS_CHANGED;
        if(transition || "com.android.systemui".contentEquals(event.getPackageName()==null?"":event.getPackageName())) {
            // Content notifications also arrive for unchanged controls. Coalesce their updates
            // without erasing the last frame; true window transitions revalidate below.
            if(transition) {
                // Revalidate atomically. Clearing before a harmless window-layer notification
                // caused a second native/custom flash just after wake finished.
                clearCache();handler.removeCallbacks(scan);scan();
            }
            else {handler.removeCallbacks(scan);handler.post(scan);}
        }
    }
    private void scan() {
        handler.removeCallbacks(scan);
        if(overlay==null || !eligible() || overlay.getWidth()<=0 || overlay.getHeight()<=overlay.getWidth()) {invalidateState();return;}
        if(state==null && layoutWaitStarted==0)layoutWaitStarted=SystemClock.uptimeMillis();
        // SystemUI may publish its usable tree after the screen-on/window event. Avoid the
        // steady-state 750 ms wait during this bounded acquisition period.
        if(state==null && SystemClock.uptimeMillis()-layoutWaitStarted<1500)clearCache();
        ControlSkinState next=null;
        for(AccessibilityWindowInfo window:getWindows()) {
            if(window.getType()==AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY)continue;
            if(!window.isActive() && !window.isFocused())continue;
            AccessibilityNodeInfo root=window.getRoot(ControlSkinReader.PREFETCH);
            if(root==null || window.getType()!=AccessibilityWindowInfo.TYPE_SYSTEM || !"com.android.systemui".contentEquals(root.getPackageName()==null?"":root.getPackageName())) {next=null;break;}
            next=ControlSkinReader.read(root,overlay.getWidth(),overlay.getHeight());
            if(!next.usable()){next=null;break;}
        }
        // A fixed wake delay exposed native icons for a second. Instead require two matching
        // verified layouts one frame apart before first paint, without delaying stable updates.
        if(state==null && next!=null && !ControlSkinState.sameVisuals(candidate,next)) {
            candidate=next;schedule(16);return;
        }
        if(state==null && next!=null) {
            // A short sleep need not produce an observed OFF/ON Display callback. Start the
            // matching backdrop with the first verified frame, including that first wake.
            wakeSceneUntil=SystemClock.uptimeMillis()+900;
            handler.removeCallbacks(finishWakeScene);handler.postAtTime(finishWakeScene,wakeSceneUntil);
        }
        candidate=null;
        long minute=System.currentTimeMillis()/60000;
        boolean changed=!ControlSkinState.sameVisuals(state,next) || minute!=paintedMinute;
        paintedMinute=minute;
        state=next;if(changed)overlay.invalidate();
        if(state!=null)layoutWaitStarted=0;
        schedule(state==null && SystemClock.uptimeMillis()-layoutWaitStarted<1500?32:750);
        if(state!=null && !handler.hasCallbacks(unlockGuard))handler.post(unlockGuard);
    }
    @Override public void onSharedPreferenceChanged(SharedPreferences p,String key) {invalidateState();schedule(120);}
    @Override public void onInterrupt() {invalidateState();}
    @Override public void onDestroy() {
        invalidateState();handler.removeCallbacksAndMessages(null);
        if(registered) {
            unregisterReceiver(events);getSystemService(DisplayManager.class).unregisterDisplayListener(displays);
            for(String name:new String[]{PREFS,SceneSettings.PREFS,NativeClock.PREFS})getSharedPreferences(name,MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(this);
        }
        if(overlay!=null)getSystemService(WindowManager.class).removeView(overlay);
        if(artwork!=null)artwork.release();overlay=null;super.onDestroy();
    }
}
