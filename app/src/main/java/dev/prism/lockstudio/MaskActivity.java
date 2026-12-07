package dev.prism.lockstudio;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.*;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import android.window.OnBackInvokedDispatcher;

public class MaskActivity extends Activity {
    private MaskView maskView;
    private boolean dirty, saving;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        Bitmap photo = PhotoStore.load(PhotoStore.photoFile(this));
        if (photo == null) { Ui.toast(this, "Import a photo first."); finish(); return; }
        LinearLayout root = Ui.column(this); root.setBackgroundColor(Ui.BG); Ui.inset(this, root);
        LinearLayout header = Ui.column(this); header.setPadding(Ui.dp(this, 20), Ui.dp(this, 14), Ui.dp(this, 20), Ui.dp(this, 10));
        header.addView(Ui.text(this, "Bring the subject forward", 23, Ui.INK));
        Ui.add(header, Ui.text(this, "Paint the person or object. Mint marks what will sit in front of the clock.", 13, Ui.MUTED), 6);
        root.addView(header);
        Bitmap retained = (Bitmap) getLastNonConfigurationInstance();
        maskView = new MaskView(photo, retained); dirty = retained != null;
        root.addView(maskView, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout controls = Ui.column(this); controls.setPadding(Ui.dp(this, 20), Ui.dp(this, 10), Ui.dp(this, 20), Ui.dp(this, 12));
        LinearLayout modes = Ui.row(this);
        Button paint = Ui.button(this, "Paint", true, v -> { maskView.erase = false; Ui.toast(this, "Paint mode"); });
        Button erase = Ui.button(this, "Erase", false, v -> { maskView.erase = true; Ui.toast(this, "Erase mode"); });
        Ui.weighted(modes, paint, false); Ui.weighted(modes, erase, false);
        Ui.weighted(modes, Ui.button(this, "Clear", false, v -> {
            maskView.mask.eraseColor(Color.TRANSPARENT); dirty = true; maskView.invalidate();
        }), true); controls.addView(modes);
        Ui.add(controls, Ui.text(this, "Brush size", 12, Ui.MUTED), 10);
        SeekBar brush = new SeekBar(this); brush.setMax(100); brush.setProgress(32); brush.setContentDescription("Subject brush size");
        brush.setMinimumHeight(Ui.dp(this, 48));
        brush.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int n, boolean user) { maskView.brushSize = Ui.dp(MaskActivity.this, 8 + n); }
            @Override public void onStartTrackingTouch(SeekBar b) {}
            @Override public void onStopTrackingTouch(SeekBar b) {}
        }); controls.addView(brush);
        LinearLayout actions = Ui.row(this);
        Ui.weighted(actions, Ui.button(this, "Cancel", false, v -> leave()), false);
        Button save = Ui.button(this, "Save depth", true, v -> {
            if (saving) return;
            saving = true; maskView.setEnabled(false);
            Bitmap snapshot = maskView.mask.copy(Bitmap.Config.ARGB_8888, false);
            new Thread(() -> {
                boolean success;
                try { PhotoStore.save(PhotoStore.maskFile(getApplicationContext()), snapshot); success = true; }
                catch (Exception e) { success = false; }
                finally { snapshot.recycle(); }
                boolean done = success;
                runOnUiThread(() -> {
                    saving = false;
                    if (isDestroyed()) return;
                    maskView.setEnabled(true);
                    if (done) { dirty = false; finish(); } else Ui.toast(this, "Could not save the depth mask. Please try again.");
                });
            }, "prism-mask-save").start();
        }); Ui.weighted(actions, save, true); controls.addView(actions); root.addView(controls); setContentView(root);
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::leave);
    }
    private void leave() {
        if (saving) { Ui.toast(this, "Saving depth…"); return; }
        if (!dirty) { finish(); return; }
        new AlertDialog.Builder(this).setTitle("Discard this mask edit?").setMessage("Your previously saved mask will stay unchanged.")
            .setNegativeButton("Keep painting", null).setPositiveButton("Discard", (d, w) -> finish()).show();
    }
    @Override public Object onRetainNonConfigurationInstance() { return maskView == null ? null : maskView.mask; }
    final class MaskView extends View {
        final Bitmap photo, mask;
        final Canvas maskCanvas;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        final PorterDuffColorFilter maskTint = new PorterDuffColorFilter(0x88c5f3d8, PorterDuff.Mode.SRC_IN);
        boolean erase;
        float brushSize = Ui.dp(MaskActivity.this, 40), lastX, lastY;
        MaskView(Bitmap image, Bitmap retained) {
            super(MaskActivity.this); photo = image;
            Bitmap existing = retained != null ? retained : PhotoStore.load(PhotoStore.maskFile(MaskActivity.this));
            if (existing != null && existing.getWidth() == photo.getWidth() && existing.getHeight() == photo.getHeight()) {
                mask = existing.copy(Bitmap.Config.ARGB_8888, true);
            } else mask = Bitmap.createBitmap(photo.getWidth(), photo.getHeight(), Bitmap.Config.ARGB_8888);
            maskCanvas = new Canvas(mask); setContentDescription("Paint foreground mask on photo; drag to select the subject");
        }
        Matrix transform() {
            float[] v = ClockMath.crop(photo.getWidth(), photo.getHeight(), getWidth(), getHeight());
            Matrix m = new Matrix(); m.setScale(v[0], v[0]); m.postTranslate(v[1], v[2]); return m;
        }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c); Matrix m = transform();
            p.setColorFilter(null); c.drawBitmap(photo, m, p);
            p.setColorFilter(maskTint);
            c.drawBitmap(mask, m, p); p.setColorFilter(null);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (!isEnabled() || saving) return false;
            Matrix inverse = new Matrix(); transform().invert(inverse);
            float[] point = {e.getX(), e.getY()}; inverse.mapPoints(point);
            Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG); brush.setColor(Color.WHITE);
            brush.setStrokeCap(Paint.Cap.ROUND); brush.setStrokeJoin(Paint.Join.ROUND);
            float[] crop = ClockMath.crop(photo.getWidth(), photo.getHeight(), getWidth(), getHeight());
            brush.setStrokeWidth(brushSize / crop[0]);
            if (erase) brush.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    lastX = point[0]; lastY = point[1];
                    maskCanvas.drawPoint(lastX, lastY, brush); dirty = true; break;
                case MotionEvent.ACTION_MOVE:
                    maskCanvas.drawLine(lastX, lastY, point[0], point[1], brush);
                    lastX = point[0]; lastY = point[1]; dirty = true; break;
                case MotionEvent.ACTION_UP: performClick(); break;
                default: break;
            }
            invalidate(); return true;
        }
        @Override public boolean performClick() { super.performClick(); return true; }
    }
}
