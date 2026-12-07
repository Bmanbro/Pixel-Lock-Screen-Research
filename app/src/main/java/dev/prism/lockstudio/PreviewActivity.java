package dev.prism.lockstudio;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.graphics.*;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.*;
import android.window.OnBackInvokedDispatcher;

public class PreviewActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state); setShowWhenLocked(true);
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().getInsetsController().hide(WindowInsets.Type.systemBars());
        getWindow().getInsetsController().setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        FrameLayout root = new FrameLayout(this); root.setBackgroundColor(Ui.BG);
        root.addView(new SceneView(this, false), new FrameLayout.LayoutParams(-1, -1));
        LinearLayout overlay = Ui.column(this); overlay.setGravity(Gravity.BOTTOM);
        Ui.inset(this, overlay);
        LinearLayout content = Ui.column(this); content.setPadding(Ui.dp(this, 24), 0, Ui.dp(this, 24), Ui.dp(this, 20));
        TextView caption = Ui.text(this, "PRISM  /  PREVIEW", 11, 0xddffffff);
        caption.setGravity(Gravity.CENTER); caption.setLetterSpacing(.16f); content.addView(caption);
        TextView note = Ui.text(this, "Your Pixel lock stays protected", 12, 0xccffffff);
        note.setGravity(Gravity.CENTER); Ui.add(content, note, 8);
        LinearLayout controls = Ui.row(this); controls.setGravity(Gravity.CENTER);
        IconButton alarm = new IconButton(this, 0, "Open alarms after unlocking");
        alarm.setOnClickListener(v -> authenticate(() -> launch(new Intent(AlarmClock.ACTION_SHOW_ALARMS))));
        controls.addView(alarm, new LinearLayout.LayoutParams(Ui.dp(this, 58), Ui.dp(this, 58)));
        Button unlock = Ui.button(this, "Unlock", false, v -> authenticate(this::finish));
        LinearLayout.LayoutParams u = new LinearLayout.LayoutParams(0, Ui.dp(this, 58), 1);
        u.setMargins(Ui.dp(this, 18), 0, Ui.dp(this, 18), 0); controls.addView(unlock, u);
        IconButton camera = new IconButton(this, 1, "Open camera after unlocking");
        camera.setOnClickListener(v -> authenticate(() -> launch(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))));
        controls.addView(camera, new LinearLayout.LayoutParams(Ui.dp(this, 58), Ui.dp(this, 58)));
        Ui.add(content, controls, 22);
        Ui.add(content, Ui.button(this, "Close preview", false, v -> closePreview()), 14);
        overlay.addView(content); root.addView(overlay, new FrameLayout.LayoutParams(-1, -1)); setContentView(root);
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::closePreview);
    }
    private void closePreview() {
        KeyguardManager km = getSystemService(KeyguardManager.class);
        if (km.isKeyguardLocked()) finishAndRemoveTask(); else finish();
    }
    private void authenticate(Runnable next) {
        KeyguardManager km = getSystemService(KeyguardManager.class);
        if (!km.isKeyguardLocked()) { next.run(); return; }
        km.requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
            @Override public void onDismissSucceeded() { if (!isFinishing() && !isDestroyed()) next.run(); }
            @Override public void onDismissCancelled() { Ui.toast(PreviewActivity.this, "Still locked"); }
            @Override public void onDismissError() { Ui.toast(PreviewActivity.this, "Use your Pixel’s unlock screen, then try again."); }
        });
    }
    private void launch(Intent i) {
        try { startActivity(i); finish(); }
        catch (android.content.ActivityNotFoundException e) { Ui.toast(this, "No app is available for this shortcut."); }
    }
    static final class IconButton extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int icon;
        public IconButton(android.content.Context a) { this(a, 0, "Open alarms after unlocking"); }
        IconButton(android.content.Context a, int icon, String label) {
            super(a); this.icon = icon; setContentDescription(label); setClickable(true); setFocusable(true);
            setBackground(Ui.shape(0x55445d60, Ui.dp(a, 40), 0x88ffffff));
        }
        @Override public CharSequence getAccessibilityClassName() { return Button.class.getName(); }
        @Override protected void onDraw(Canvas c) {
            float unit = getWidth() / 58f; c.save(); c.scale(unit, unit);
            p.setColor(Color.WHITE); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setStrokeCap(Paint.Cap.ROUND);
            if (icon == 1) {
                c.drawRoundRect(16, 22, 42, 39, 4, 4, p); c.drawCircle(29, 30.5f, 5, p);
                c.drawLine(23, 22, 25, 18, p); c.drawLine(25, 18, 33, 18, p); c.drawLine(33, 18, 35, 22, p);
            } else {
                c.drawCircle(29, 30, 11, p); c.drawLine(29, 24, 29, 30, p); c.drawLine(29, 30, 34, 32, p);
                c.drawLine(18, 21, 22, 17, p); c.drawLine(36, 17, 40, 21, p);
                c.drawLine(22, 40, 20, 43, p); c.drawLine(36, 40, 38, 43, p);
            }
            c.restore();
        }
    }
}
