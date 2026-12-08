package dev.prism.lockstudio;

import android.app.KeyguardManager;
import android.content.*;
import android.graphics.Canvas;
import android.os.Handler;
import android.os.Looper;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;
import java.time.ZonedDateTime;

public class PrismWallpaper extends WallpaperService {
    @Override public Engine onCreateEngine() { return new PrismEngine(); }

    final class PrismEngine extends Engine implements SharedPreferences.OnSharedPreferenceChangeListener {
        final Handler handler = new Handler(Looper.getMainLooper());
        final SceneRenderer renderer = new SceneRenderer();
        final SharedPreferences prefs = getSharedPreferences(SceneSettings.PREFS, MODE_PRIVATE);
        boolean visible, ready;
        final Runnable tick = this::draw;
        final BroadcastReceiver events = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) { if (Intent.ACTION_WALLPAPER_CHANGED.equals(i.getAction())) NativeClock.reconcile(PrismWallpaper.this); if (visible) draw(); }
        };
        @Override public void onCreate(SurfaceHolder holder) {
            super.onCreate(holder); renderer.load(PrismWallpaper.this);
            prefs.registerOnSharedPreferenceChangeListener(this);
            getSharedPreferences(NativeClock.PREFS, MODE_PRIVATE).registerOnSharedPreferenceChangeListener(this);
            IntentFilter f = new IntentFilter();
            f.addAction(Intent.ACTION_TIME_CHANGED); f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
            f.addAction(Intent.ACTION_WALLPAPER_CHANGED); f.addAction(Intent.ACTION_USER_PRESENT); f.addAction(Intent.ACTION_SCREEN_ON);
            registerReceiver(events, f, Context.RECEIVER_NOT_EXPORTED);
        }
        @Override public void onVisibilityChanged(boolean v) {
            visible = v; handler.removeCallbacks(tick);
            if (v) { renderer.loadIfChanged(PrismWallpaper.this); draw(); }
        }
        @Override public void onWallpaperFlagsChanged(int which) { NativeClock.reconcile(PrismWallpaper.this); draw(); }
        @Override public void onSurfaceCreated(SurfaceHolder holder) { super.onSurfaceCreated(holder); ready = true; draw(); }
        @Override public void onSurfaceChanged(SurfaceHolder holder, int format, int width, int height) { draw(); }
        @Override public void onSurfaceDestroyed(SurfaceHolder holder) {
            ready = false; handler.removeCallbacks(tick); super.onSurfaceDestroyed(holder);
        }
        @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) { if (visible) draw(); }
        void draw() {
            handler.removeCallbacks(tick);
            if (!visible || !ready || !getSurfaceHolder().getSurface().isValid()) return;
            SceneSettings s = SceneSettings.load(PrismWallpaper.this);
            boolean replacement = NativeClock.active(PrismWallpaper.this);
            boolean clock = (replacement || s.wallpaperClock) && (isPreview() || getSystemService(KeyguardManager.class).isKeyguardLocked());
            Canvas c = null;
            try {
                c = getSurfaceHolder().lockCanvas();
                if (c != null) renderer.draw(c, c.getWidth(), c.getHeight(), s, ZonedDateTime.now(), clock, !replacement);
            } finally { if (c != null) getSurfaceHolder().unlockCanvasAndPost(c); }
            if (clock) handler.postDelayed(tick, ClockMath.nextMinuteDelay(System.currentTimeMillis()));
        }
        @Override public void onDestroy() {
            handler.removeCallbacksAndMessages(null); prefs.unregisterOnSharedPreferenceChangeListener(this);
            getSharedPreferences(NativeClock.PREFS, MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(this);
            unregisterReceiver(events); renderer.release(); super.onDestroy();
            new Handler(Looper.getMainLooper()).postDelayed(() -> NativeClock.reconcile(PrismWallpaper.this), 1000);
        }
    }
}
