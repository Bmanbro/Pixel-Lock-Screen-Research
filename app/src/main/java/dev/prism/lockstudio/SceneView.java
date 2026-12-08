package dev.prism.lockstudio;

import android.content.Context;
import android.content.BroadcastReceiver;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import java.time.ZonedDateTime;

final class SceneView extends View {
    final SceneRenderer renderer = new SceneRenderer();
    SceneSettings settings;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            invalidate();
            handler.postDelayed(this, ClockMath.nextMinuteDelay(System.currentTimeMillis()));
        }
    };
    private final BroadcastReceiver timeChange = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { restartTick(); }
    };
    private final boolean rounded;
    private final Path clip = new Path();
    private final RectF clipBounds = new RectF();
    public SceneView(Context c) { this(c, false); }
    SceneView(Context c, boolean rounded) {
        super(c); this.rounded = rounded; settings = SceneSettings.load(c);
        setContentDescription("Live clock with layered mountain artwork");
    }
    void reload() {
        settings = SceneSettings.load(getContext()); renderer.loadIfChanged(getContext()); invalidate();
        setContentDescription(renderer.hasPhoto() ? "Live clock with your photo" : "Live clock with layered mountain artwork");
    }
    private void restartTick() {
        handler.removeCallbacks(tick);
        if (isAttachedToWindow() && getWindowVisibility() == VISIBLE) tick.run();
    }
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow(); reload();
        IntentFilter filter = new IntentFilter(); filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        getContext().registerReceiver(timeChange, filter, Context.RECEIVER_NOT_EXPORTED); restartTick();
    }
    @Override protected void onDetachedFromWindow() {
        handler.removeCallbacks(tick); getContext().unregisterReceiver(timeChange); renderer.release();
        super.onDetachedFromWindow();
    }
    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility); restartTick();
    }
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c); int saved = c.save();
        if (rounded) {
            clip.rewind(); clipBounds.set(0, 0, getWidth(), getHeight()); clip.addRoundRect(clipBounds,
                getWidth() * .075f, getWidth() * .075f, Path.Direction.CW); c.clipPath(clip);
        }
        renderer.draw(c, getWidth(), getHeight(), settings, ZonedDateTime.now(), true); c.restoreToCount(saved);
    }
}
