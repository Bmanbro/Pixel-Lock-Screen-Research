package dev.prism.lockstudio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import com.google.android.gms.common.moduleinstall.InstallStatusListener;
import com.google.android.gms.common.moduleinstall.ModuleInstall;
import com.google.android.gms.common.moduleinstall.ModuleInstallClient;
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest;
import com.google.android.gms.common.moduleinstall.ModuleInstallStatusUpdate;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation;
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenter;
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions;
import java.nio.ByteBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Retained editor model. No Activity, View or personal photo is passed to an external server. */
final class SubjectMaskSession {
    final Bitmap photo, mask;
    final MaskHistory history = new MaskHistory(16 * 1024 * 1024);
    final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private SubjectSegmenter segmenter;
    private ModuleInstallClient installer;
    private InstallStatusListener installListener;
    private boolean disposed, inference, processing;
    private int autoRequest;
    private Runnable downloadTimeout;
    boolean busy, saving, saved, dirty;
    String status = "Pinch to zoom; move with two fingers. Mint comes in front of the clock.";
    Runnable changed;
    int mode, brushProgress = 32, tolerance = 32;
    float zoom = 1, offsetX, offsetY;

    SubjectMaskSession(Context appContext, Bitmap source, Bitmap existing) {
        context = appContext.getApplicationContext(); photo = source;
        // alpha-only mask at a quarter of the memory
        mask = Bitmap.createBitmap(source.getWidth(), source.getHeight(), Bitmap.Config.ALPHA_8);
        if (existing != null && existing.getWidth() == source.getWidth() && existing.getHeight() == source.getHeight())
            new Canvas(mask).drawBitmap(existing, 0, 0, null);
        if (existing != null) existing.recycle();
    }
    void notifyChanged() { if (!disposed && changed != null) changed.run(); }
    byte[] alpha() {
        int w = mask.getWidth(), h = mask.getHeight(), stride = mask.getRowBytes();
        byte[] rows = new byte[stride * h]; mask.copyPixelsToBuffer(ByteBuffer.wrap(rows));
        if (stride == w) return rows;
        byte[] result = new byte[w * h];
        for (int y = 0; y < h; y++) System.arraycopy(rows, y * stride, result, y * w, w);
        return result;
    }
    void setAlpha(byte[] alpha) {
        int w = mask.getWidth(), h = mask.getHeight(), stride = mask.getRowBytes();
        if (alpha.length != w * h) throw new IllegalArgumentException("Mask size mismatch");
        byte[] rows = alpha;
        if (stride != w) {
            rows = new byte[stride * h];
            for (int y = 0; y < h; y++) System.arraycopy(alpha, y * w, rows, y * stride, w);
        }
        mask.copyPixelsFromBuffer(ByteBuffer.wrap(rows));
    }
    void checkpoint() { history.checkpoint(alpha()); dirty = true; }
    void undo() {
        if (busy) return;
        byte[] previous = history.undo(alpha());
        if (previous != null) { setAlpha(previous); dirty = true; }
        notifyChanged();
    }
    void redo() {
        if (busy) return;
        byte[] next = history.redo(alpha());
        if (next != null) { setAlpha(next); dirty = true; }
        notifyChanged();
    }
    void clear() {
        if (busy) return;
        checkpoint(); mask.eraseColor(Color.TRANSPARENT); notifyChanged();
    }
    void selectRegion(int x, int y) {
        if (busy || disposed) return;
        busy = processing = true; status = "Selecting connected colors…"; notifyChanged();
        int threshold = tolerance;
        worker.execute(() -> {
            byte[] selection = null;
            try {
                int[] pixels = new int[photo.getWidth() * photo.getHeight()];
                photo.getPixels(pixels, 0, photo.getWidth(), 0, 0, photo.getWidth(), photo.getHeight());
                selection = MaskAlgorithms.colorRegion(pixels, photo.getWidth(), photo.getHeight(), x, y, threshold);
            } catch (RuntimeException ignored) { /* Preserve the current mask on failure. */ }
            byte[] result = selection;
            main.post(() -> {
                processing = false;
                if (disposed) { release(); return; }
                busy = false;
                if (result != null) {
                    checkpoint(); byte[] current = alpha();
                    for (int i = 0; i < current.length; i++) if (result[i] != 0) current[i] = (byte) 255;
                    setAlpha(current); status = "Connected area added. Undo if it spread too far; lower tolerance to refine.";
                } else status = "Selection failed. Your existing mask is unchanged.";
                notifyChanged();
            });
        });
    }
    void autoSubject() {
        if (busy || disposed) return;
        int request = ++autoRequest;
        busy = true; status = "Checking the on-device subject model…"; notifyChanged();
        downloadTimeout = () -> {
            if (!disposed && autoRequest == request && busy && !inference && !processing) {
                autoRequest++; stopInstallListener();
                fail("The model is taking longer to download. You can keep painting and retry later; your mask is unchanged.");
            }
        };
        main.postDelayed(downloadTimeout, 90000);
        try {
            if (segmenter == null) segmenter = SubjectSegmentation.getClient(
                new SubjectSegmenterOptions.Builder().enableForegroundConfidenceMask().build());
            installer = ModuleInstall.getClient(context);
            installer.areModulesAvailable(segmenter).addOnSuccessListener(response -> {
                if (disposed || autoRequest != request) return;
                if (response.areModulesAvailable()) processPhoto(); else downloadModel(request);
            }).addOnFailureListener(e -> {
                if (autoRequest == request) fail("Could not check the model. Check Google Play services, then retry. Painting still works.");
            });
        } catch (RuntimeException e) { fail("Automatic selection is unavailable. Your existing mask is unchanged."); }
    }
    private void downloadModel(int request) {
        if (disposed) return;
        status = "Downloading subject model through Google Play services…"; notifyChanged();
        installListener = update -> {
            if (disposed || autoRequest != request) return;
            ModuleInstallStatusUpdate.ProgressInfo progress = update.getProgressInfo();
            if (progress != null && progress.getTotalBytesToDownload() > 0) {
                long percent = progress.getBytesDownloaded() * 100 / progress.getTotalBytesToDownload();
                status = "Downloading subject model · " + percent + "%"; notifyChanged();
            }
            int state = update.getInstallState();
            if (state == ModuleInstallStatusUpdate.InstallState.STATE_COMPLETED) {
                stopInstallListener(); processPhoto();
            } else if (state == ModuleInstallStatusUpdate.InstallState.STATE_FAILED
                    || state == ModuleInstallStatusUpdate.InstallState.STATE_CANCELED) {
                stopInstallListener(); fail("Model download did not finish. Check your connection and retry; your mask is unchanged.");
            }
        };
        installer.installModules(ModuleInstallRequest.newBuilder().addApi(segmenter).setListener(installListener).build())
            .addOnSuccessListener(response -> {
                if (!disposed && autoRequest == request && response.areModulesAlreadyInstalled()) { stopInstallListener(); processPhoto(); }
            }).addOnFailureListener(e -> {
                if (autoRequest != request) return;
                stopInstallListener(); fail("Could not download the model. Check your connection and Google Play services, then retry.");
            });
    }
    private void processPhoto() {
        if (disposed || inference || processing) return;
        clearDownloadTimeout();
        inference = true; status = "Finding subjects on this device…"; notifyChanged();
        try { segmenter.process(InputImage.fromBitmap(photo, 0)).addOnCompleteListener(task -> {
            inference = false;
            if (disposed) { release(); return; }
            if (!task.isSuccessful()) { fail("Could not find subjects. Your mask is unchanged; retry or use Tap select and Paint."); return; }
            processing = true;
            worker.execute(() -> {
                byte[] alpha = null;
                try { alpha = MaskAlgorithms.confidenceAlpha(task.getResult().getForegroundConfidenceMask(), photo.getWidth(), photo.getHeight()); }
                catch (RuntimeException ignored) { /* Reject incomplete model results without touching the draft. */ }
                byte[] result = alpha;
                main.post(() -> {
                    processing = false;
                    if (disposed) { release(); return; }
                    applyModelMask(result);
                });
            });
        }); } catch (RuntimeException e) {
            inference = false;
            fail("Automatic selection could not start. Your existing mask is unchanged.");
        }
    }
    /** Apply only a complete, nonempty result; callers can inject synthetic results to test rollback. */
    void applyModelMask(byte[] result) {
        if (disposed) return;
        busy = false;
        boolean any = false;
        if (result != null && result.length == mask.getWidth() * mask.getHeight()) {
            for (byte value : result) if ((value & 255) > 128) { any = true; break; }
        }
        if (any) {
            checkpoint(); setAlpha(result);
            status = "Subjects selected. Paint or erase to refine; Undo returns your previous mask.";
        } else status = "No clear subject found. Your mask is unchanged; try Tap select or Paint.";
        notifyChanged();
    }
    private void fail(String message) {
        if (disposed) return;
        clearDownloadTimeout();
        busy = false; status = message; notifyChanged();
    }
    void save() {
        if (busy || disposed) return;
        busy = saving = true; status = "Saving depth…"; notifyChanged();
        // saved masks stay white with alpha
        Bitmap copy = Bitmap.createBitmap(mask.getWidth(), mask.getHeight(), Bitmap.Config.ARGB_8888);
        Paint white = new Paint(); white.setColor(Color.WHITE); new Canvas(copy).drawBitmap(mask, 0, 0, white);
        worker.execute(() -> {
            boolean success;
            try { PhotoStore.save(PhotoStore.maskFile(context), copy); success = true; }
            catch (Exception e) { success = false; }
            finally { copy.recycle(); }
            boolean result = success;
            main.post(() -> {
                busy = saving = false;
                if (disposed) return;
                saved = result;
                if (result) dirty = false; else status = "Could not save. Your previous mask is unchanged; please retry.";
                notifyChanged();
            });
        });
    }
    private void stopInstallListener() {
        if (installer != null && installListener != null) installer.unregisterListener(installListener);
        installListener = null;
    }
    private void clearDownloadTimeout() {
        if (downloadTimeout != null) main.removeCallbacks(downloadTimeout);
        downloadTimeout = null;
    }
    void dispose() {
        disposed = true; changed = null; clearDownloadTimeout(); stopInstallListener(); worker.shutdown();
        if (!inference && !processing) release();
    }
    private void release() {
        if (segmenter != null) { segmenter.close(); segmenter = null; }
        if (!photo.isRecycled()) photo.recycle();
        if (!mask.isRecycled()) mask.recycle();
        history.clear();
    }
}
