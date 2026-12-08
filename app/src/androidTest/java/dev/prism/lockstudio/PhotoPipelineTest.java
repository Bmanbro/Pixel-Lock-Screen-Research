package dev.prism.lockstudio;

import android.content.Context;
import android.graphics.*;
import android.net.Uri;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.time.ZonedDateTime;
import static org.junit.Assert.*;

/** Synthetic images live in an isolated cache directory, never in the user's photo store. */
@RunWith(AndroidJUnit4.class)
public class PhotoPipelineTest {
    private Context fixtureContext() {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        File directory = new File(app.getCacheDir(), "photo-test-" + java.util.UUID.randomUUID());
        assertTrue(directory.mkdirs());
        return new android.content.ContextWrapper(app) {
            @Override public File getFilesDir() { return directory; }
            @Override public File getCacheDir() { return directory; }
        };
    }
    @Test public void importBoundsLargeImagesAndRemovesOldMask() throws Exception {
        Context c = fixtureContext();
        Bitmap source = Bitmap.createBitmap(1800, 2400, Bitmap.Config.ARGB_8888);
        source.eraseColor(Color.BLUE);
        File fixture = new File(c.getCacheDir(), "import-fixture.png");
        try {
            PhotoStore.save(fixture, source);
            PhotoStore.save(PhotoStore.maskFile(c), source);
            PhotoStore.importPhoto(c, Uri.fromFile(fixture));
            Bitmap imported = PhotoStore.load(PhotoStore.photoFile(c));
            assertNotNull(imported);
            assertEquals(1200, imported.getWidth()); assertEquals(1600, imported.getHeight());
            assertFalse("A mask for the previous photo must never attach to a new photo", PhotoStore.maskFile(c).exists());
            imported.recycle();
        } finally { source.recycle(); PhotoStore.reset(c); fixture.delete(); c.getFilesDir().delete(); }
    }
    @Test public void paintedMaskCoversOnlySelectedPhotoPixels() throws Exception {
        Context c = fixtureContext();
        Bitmap photo = Bitmap.createBitmap(400, 800, Bitmap.Config.ARGB_8888); photo.eraseColor(0xff17334c);
        Bitmap mask = Bitmap.createBitmap(400, 800, Bitmap.Config.ARGB_8888);
        Canvas m = new Canvas(mask); Paint p = new Paint(); p.setColor(Color.WHITE); m.drawRect(200, 0, 400, 800, p);
        SceneRenderer renderer = new SceneRenderer();
        Bitmap plain = Bitmap.createBitmap(400, 800, Bitmap.Config.ARGB_8888);
        Bitmap layered = Bitmap.createBitmap(400, 800, Bitmap.Config.ARGB_8888);
        try {
            PhotoStore.save(PhotoStore.photoFile(c), photo); PhotoStore.save(PhotoStore.maskFile(c), mask); renderer.load(c);
            SceneSettings s = new SceneSettings(); s.style = 2; s.depth = false;
            ZonedDateTime now = ZonedDateTime.parse("2026-12-07T09:41:00Z");
            renderer.draw(new Canvas(plain), 400, 800, s, now, true);
            s.depth = true; renderer.draw(new Canvas(layered), 400, 800, s, now, true);
            int covered = 0;
            for (int y = 180; y < 400; y++) for (int x = 0; x < 400; x++) {
                if (x < 200) assertEquals("Unpainted area must retain the clock", plain.getPixel(x, y), layered.getPixel(x, y));
                else if (plain.getPixel(x, y) != layered.getPixel(x, y)) {
                    assertEquals("Painted foreground must reveal the original photo", 0xff17334c, layered.getPixel(x, y)); covered++;
                }
            }
            assertTrue(covered > 1000);
        } finally {
            renderer.release(); photo.recycle(); mask.recycle(); plain.recycle(); layered.recycle(); PhotoStore.reset(c); c.getFilesDir().delete();
        }
    }
    @Test public void renderersShareOnePhotoAndReloadOnlyWhenItChanges() throws Exception {
        Context c = fixtureContext();
        Bitmap first = Bitmap.createBitmap(40, 80, Bitmap.Config.ARGB_8888), second = Bitmap.createBitmap(50, 80, Bitmap.Config.ARGB_8888);
        Bitmap out = Bitmap.createBitmap(40, 80, Bitmap.Config.ARGB_8888);
        first.eraseColor(0xff17334c); second.eraseColor(0xff4c3317);
        SceneRenderer a = new SceneRenderer(), b = new SceneRenderer(); SceneSettings s = new SceneSettings();
        try {
            PhotoStore.save(PhotoStore.photoFile(c), first); a.load(c); b.load(c);
            assertFalse(b.loadIfChanged(c));
            a.release();
            b.draw(new Canvas(out), 40, 80, s, ZonedDateTime.now(), false);
            assertEquals("Releasing one renderer must not recycle another's photo", 0xff17334c, out.getPixel(20, 10));
            PhotoStore.save(PhotoStore.photoFile(c), second);
            assertTrue(b.loadIfChanged(c));
            b.draw(new Canvas(out), 40, 80, s, ZonedDateTime.now(), false);
            assertEquals(0xff4c3317, out.getPixel(20, 10));
        } finally { a.release(); b.release(); first.recycle(); second.recycle(); out.recycle(); PhotoStore.reset(c); c.getFilesDir().delete(); }
    }
    @Test public void corruptPhotoFailsWithoutReplacingTheSavedPhoto() throws Exception {
        Context c = fixtureContext();
        Bitmap original = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888); original.eraseColor(Color.RED);
        File invalid = new File(c.getCacheDir(), "invalid-image.png");
        try {
            PhotoStore.save(PhotoStore.photoFile(c), original);
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(invalid)) { out.write(new byte[]{1, 2, 3}); }
            try { PhotoStore.importPhoto(c, Uri.fromFile(invalid)); fail("Invalid image must fail decoding"); }
            catch (java.io.IOException expected) { /* The existing image must survive. */ }
            Bitmap saved = PhotoStore.load(PhotoStore.photoFile(c));
            assertNotNull(saved); assertEquals(Color.RED, saved.getPixel(5, 5)); saved.recycle();
        } finally { original.recycle(); invalid.delete(); PhotoStore.reset(c); c.getFilesDir().delete(); }
    }
}
