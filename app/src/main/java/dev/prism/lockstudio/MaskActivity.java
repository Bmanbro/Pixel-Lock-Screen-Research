package dev.prism.lockstudio;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.*;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import android.window.OnBackInvokedDispatcher;
import java.util.ArrayList;

public class MaskActivity extends Activity {
    private MaskView maskView;
    private SubjectMaskSession session;
    private TextView status, sizeLabel;
    private SeekBar size;
    private Button undo, redo, paint, erase, select;
    private final ArrayList<View> editControls = new ArrayList<>();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        session = (SubjectMaskSession) getLastNonConfigurationInstance();
        if (session == null) {
            Bitmap photo = PhotoStore.load(PhotoStore.photoFile(this));
            if (photo == null) { Ui.toast(this, "Import a photo first."); finish(); return; }
            session = new SubjectMaskSession(getApplicationContext(), photo, PhotoStore.load(PhotoStore.maskFile(this)));
        }
        LinearLayout root = Ui.column(this); root.setBackgroundColor(Ui.BG); Ui.inset(this, root);
        LinearLayout header = Ui.column(this); header.setPadding(Ui.dp(this, 20), Ui.dp(this, 10), Ui.dp(this, 20), Ui.dp(this, 8));
        header.addView(Ui.text(this, "Bring the subject forward", 22, Ui.INK));
        status = Ui.text(this, session.status, 12, Ui.MUTED); status.setMinLines(2);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        Ui.add(header, status, 4); root.addView(header);
        maskView = new MaskView(); root.addView(maskView, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout controls = Ui.column(this); controls.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        LinearLayout automatic = Ui.row(this);
        Button auto = Ui.button(this, "Auto subject", true, v -> new AlertDialog.Builder(this)
            .setTitle("Find subjects automatically?")
            .setMessage("Your photo is processed on this device. First use downloads Google's subject model through Play services and may use mobile data. The selection replaces this draft; Undo brings it back.")
            .setNegativeButton("Cancel", null).setPositiveButton("Find subjects", (d, w) -> session.autoSubject()).show());
        editControls.add(auto); Ui.weighted(automatic, auto, false);
        Ui.weighted(automatic, Ui.button(this, "Fit photo", false, v -> {
            session.zoom = 1; session.offsetX = session.offsetY = 0; maskView.invalidate();
        }), true); controls.addView(automatic);
        LinearLayout modes = Ui.row(this);
        paint = modeButton("Paint", 0); erase = modeButton("Erase", 1); select = modeButton("Tap select", 2);
        Ui.weighted(modes, paint, false); Ui.weighted(modes, erase, false); Ui.weighted(modes, select, true); Ui.add(controls, modes, 6);
        sizeLabel = Ui.text(this, "Brush size", 12, Ui.MUTED); Ui.add(controls, sizeLabel, 4);
        size = new SeekBar(this); size.setMax(100); size.setMinimumHeight(Ui.dp(this, 48)); editControls.add(size);
        size.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int n, boolean user) {
                if (!user) return;
                if (session.mode == 2) session.tolerance = n; else session.brushProgress = n;
                updateSizeLabel(); maskView.invalidate();
            }
            @Override public void onStartTrackingTouch(SeekBar b) {}
            @Override public void onStopTrackingTouch(SeekBar b) {}
        }); controls.addView(size);
        LinearLayout history = Ui.row(this);
        undo = Ui.button(this, "Undo", false, v -> session.undo());
        redo = Ui.button(this, "Redo", false, v -> session.redo());
        Button clear = Ui.button(this, "Clear", false, v -> session.clear()); editControls.add(clear);
        Ui.weighted(history, undo, false); Ui.weighted(history, redo, false); Ui.weighted(history, clear, true); controls.addView(history);
        // A scrollable tool tray keeps the photo reachable on small screens and with larger text.
        ScrollView tray = new ScrollView(this); tray.setFillViewport(false); tray.addView(controls);
        int trayHeight = getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE ? 144 : 244;
        root.addView(tray, new LinearLayout.LayoutParams(-1, Ui.dp(this, trayHeight)));
        LinearLayout actions = Ui.row(this); actions.setPadding(Ui.dp(this, 16), Ui.dp(this, 6), Ui.dp(this, 16), Ui.dp(this, 8));
        Ui.weighted(actions, Ui.button(this, "Cancel", false, v -> leave()), false);
        Button save = Ui.button(this, "Save depth", true, v -> session.save()); editControls.add(save);
        Ui.weighted(actions, save, true); root.addView(actions); setContentView(root);
        session.changed = this::refresh; refresh();
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::leave);
    }
    private Button modeButton(String title, int mode) {
        Button b = Ui.button(this, title, false, v -> {
            session.mode = mode;
            session.status = mode == 2 ? "Tap a connected area of similar color. Lower tolerance keeps selection tighter."
                : mode == 1 ? "Erase removes foreground. Pinch to zoom for precise edges." : "Paint adds foreground. Move with two fingers; pinch to zoom.";
            refresh();
        }); editControls.add(b); return b;
    }
    private void updateSizeLabel() {
        sizeLabel.setText(session.mode == 2 ? "Color tolerance · " + session.tolerance : "Brush diameter · " + (8 + session.brushProgress) + " dp");
        size.setContentDescription(session.mode == 2 ? "Subject color tolerance" : "Subject brush size");
    }
    private void refresh() {
        if (isDestroyed()) return;
        if (session.saved) { finish(); return; }
        status.setText(session.status);
        for (View v : editControls) { v.setEnabled(!session.busy); v.setAlpha(session.busy ? .45f : 1); }
        undo.setEnabled(!session.busy && session.history.canUndo()); redo.setEnabled(!session.busy && session.history.canRedo());
        for (Button b : new Button[]{paint, erase, select}) {
            boolean selected = b == (session.mode == 0 ? paint : session.mode == 1 ? erase : select);
            b.setSelected(selected); b.setTextColor(selected ? Ui.BG : Ui.INK);
            b.setBackground(Ui.shape(selected ? Ui.MINT : Ui.CARD, Ui.dp(this, 18), selected ? 0 : 0xff3e5457));
        }
        size.setProgress(session.mode == 2 ? session.tolerance : session.brushProgress); updateSizeLabel(); maskView.invalidate();
    }
    private void leave() {
        if (session.saving) { Ui.toast(this, "Saving depth…"); return; }
        if (!session.dirty) { finish(); return; }
        new AlertDialog.Builder(this).setTitle("Discard this mask edit?").setMessage("Your previously saved mask will stay unchanged.")
            .setNegativeButton("Keep painting", null).setPositiveButton("Discard", (d, w) -> finish()).show();
    }
    @Override public Object onRetainNonConfigurationInstance() {
        if (maskView != null) maskView.finishStroke();
        return session;
    }
    @Override protected void onDestroy() {
        if (session != null) {
            session.changed = null;
            if (!isChangingConfigurations()) session.dispose();
        }
        super.onDestroy();
    }
    final class MaskView extends View {
        final Canvas maskCanvas = new Canvas(session.mask);
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        final PorterDuffColorFilter maskTint = new PorterDuffColorFilter(0x88c5f3d8, PorterDuff.Mode.SRC_IN);
        final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
        final PorterDuffXfermode eraser = new PorterDuffXfermode(PorterDuff.Mode.CLEAR);
        float lastX, lastY, downX, downY, previousDistance, previousMidX, previousMidY;
        boolean navigating, stroke;
        byte[] beforeStroke;
        MaskView() {
            super(MaskActivity.this);
            setContentDescription("Paint foreground mask on photo; drag to select the subject");
        }
        float scale() { return Math.min((float) getWidth() / session.photo.getWidth(), (float) getHeight() / session.photo.getHeight()) * session.zoom; }
        Matrix transform() {
            float factor = scale(); Matrix m = new Matrix(); m.setScale(factor, factor);
            m.postTranslate((getWidth() - session.photo.getWidth() * factor) / 2 + session.offsetX,
                (getHeight() - session.photo.getHeight() * factor) / 2 + session.offsetY); return m;
        }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c); if (session.photo.isRecycled()) return;
            c.drawColor(0xff0b1214); Matrix m = transform();
            p.setColorFilter(null); c.drawBitmap(session.photo, m, p);
            p.setColorFilter(maskTint); c.drawBitmap(session.mask, m, p); p.setColorFilter(null);
        }
        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) { clampPan(); }
        private void clampPan() {
            float maxX = Math.max(0, (session.photo.getWidth() * scale() - getWidth()) / 2);
            float maxY = Math.max(0, (session.photo.getHeight() * scale() - getHeight()) / 2);
            session.offsetX = Math.max(-maxX, Math.min(maxX, session.offsetX));
            session.offsetY = Math.max(-maxY, Math.min(maxY, session.offsetY));
        }
        private float[] photoPoint(float x, float y) {
            Matrix inverse = new Matrix(); transform().invert(inverse); float[] result = {x, y}; inverse.mapPoints(result); return result;
        }
        private void brushTo(float x, float y) {
            if (!stroke) { beforeStroke = session.alpha(); stroke = true; }
            brush.setColor(Color.WHITE); brush.setStrokeCap(Paint.Cap.ROUND); brush.setStrokeJoin(Paint.Join.ROUND);
            brush.setStrokeWidth(Ui.dp(MaskActivity.this, 8 + session.brushProgress) / Math.max(.001f, scale()));
            brush.setXfermode(session.mode == 1 ? eraser : null);
            maskCanvas.drawLine(lastX, lastY, x, y, brush); lastX = x; lastY = y;
        }
        private void cancelStroke() {
            if (stroke && beforeStroke != null) session.setAlpha(beforeStroke);
            stroke = false; beforeStroke = null;
        }
        private void finishStroke() {
            if (stroke && beforeStroke != null) {
                session.history.checkpoint(beforeStroke); session.dirty = true;
            }
            stroke = false; beforeStroke = null;
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (!isEnabled() || session.busy) return false;
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                navigating = false; previousDistance = 0; stroke = false; beforeStroke = null;
                downX = e.getX(); downY = e.getY(); float[] pt = photoPoint(downX, downY); lastX = pt[0]; lastY = pt[1];
                return true;
            }
            if (e.getPointerCount() >= 2) {
                if (!navigating) { cancelStroke(); navigating = true; }
                float midX = (e.getX(0) + e.getX(1)) / 2, midY = (e.getY(0) + e.getY(1)) / 2;
                float distance = (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1));
                if (action == MotionEvent.ACTION_MOVE && previousDistance > 0) {
                    float zoom = Math.max(1, Math.min(8, session.zoom * distance / previousDistance)), ratio = zoom / session.zoom;
                    session.offsetX = midX - getWidth() / 2f - (previousMidX - getWidth() / 2f - session.offsetX) * ratio;
                    session.offsetY = midY - getHeight() / 2f - (previousMidY - getHeight() / 2f - session.offsetY) * ratio;
                    session.zoom = zoom; clampPan();
                }
                previousMidX = midX; previousMidY = midY; previousDistance = distance; invalidate(); return true;
            }
            if (navigating) { if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) navigating = false; return true; }
            float[] pt = photoPoint(e.getX(), e.getY());
            if (action == MotionEvent.ACTION_MOVE && session.mode != 2) {
                brushTo(pt[0], pt[1]); invalidate();
            } else if (action == MotionEvent.ACTION_UP) {
                if (session.mode == 2) {
                    if (Math.hypot(e.getX() - downX, e.getY() - downY) < Ui.dp(MaskActivity.this, 16)
                        && pt[0] >= 0 && pt[1] >= 0 && pt[0] < session.photo.getWidth() && pt[1] < session.photo.getHeight()) {
                        session.selectRegion((int) pt[0], (int) pt[1]);
                    }
                } else {
                    brushTo(pt[0], pt[1]); finishStroke(); session.notifyChanged();
                }
                performClick(); invalidate();
            } else if (action == MotionEvent.ACTION_CANCEL) { cancelStroke(); invalidate(); }
            return true;
        }
        @Override public boolean performClick() { super.performClick(); return true; }
    }
}
