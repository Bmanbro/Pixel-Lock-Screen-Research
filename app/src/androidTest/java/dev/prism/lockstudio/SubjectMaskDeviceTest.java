package dev.prism.lockstudio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;

/** Synthetic artwork tests editor behavior, never claims segmentation-model accuracy. */
@RunWith(AndroidJUnit4.class)
public class SubjectMaskDeviceTest {
    @Test public void draftAndUndoSurviveRotationAndCancelPreservesSavedMask() throws Exception {
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        java.io.File photoFile = PhotoStore.photoFile(c), maskFile = PhotoStore.maskFile(c);
        byte[] originalPhoto = photoFile.isFile() ? java.nio.file.Files.readAllBytes(photoFile.toPath()) : null;
        byte[] originalMask = maskFile.isFile() ? java.nio.file.Files.readAllBytes(maskFile.toPath()) : null;
        Bitmap photo = Bitmap.createBitmap(300, 500, Bitmap.Config.ARGB_8888); photo.eraseColor(0xff445566);
        Bitmap previous = Bitmap.createBitmap(300, 500, Bitmap.Config.ARGB_8888);
        previous.setPixel(10, 10, Color.WHITE);
        try {
            PhotoStore.save(photoFile, photo); PhotoStore.save(maskFile, previous);
            try (ActivityScenario<MaskActivity> activity = ActivityScenario.launch(MaskActivity.class)) {
                onView(withContentDescription("Paint foreground mask on photo; drag to select the subject")).perform(swipeDown());
                activity.recreate();
                onView(withText("Undo")).perform(scrollTo(), click());
                onView(withText("Redo")).perform(scrollTo(), click());
                onView(withText("Cancel")).perform(click());
                onView(withText("Discard")).perform(click());
            }
            Bitmap unchanged = PhotoStore.load(maskFile);
            assertNotNull(unchanged); assertTrue("Cancel must leave the saved mask intact", previous.sameAs(unchanged)); unchanged.recycle();
        } finally {
            photo.recycle(); previous.recycle(); PhotoStore.reset(c);
            if (originalPhoto != null) java.nio.file.Files.write(photoFile.toPath(), originalPhoto);
            if (originalMask != null) java.nio.file.Files.write(maskFile.toPath(), originalMask);
        }
    }
    @Test public void undoRestoresSoftMaskAlphaExactly() {
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Bitmap photo = Bitmap.createBitmap(3, 2, Bitmap.Config.ARGB_8888);
        Bitmap existing = Bitmap.createBitmap(3, 2, Bitmap.Config.ARGB_8888);
        existing.setPixel(1, 0, 0x80ffffff);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            SubjectMaskSession s = new SubjectMaskSession(c, photo, existing);
            byte[] original = s.alpha();
            s.clear(); assertEquals(0, Color.alpha(s.mask.getPixel(1, 0)));
            s.undo(); assertArrayEquals(original, s.alpha());
            s.redo(); assertEquals(0, Color.alpha(s.mask.getPixel(1, 0)));
            s.dispose();
        });
    }
    @Test public void failedAndEmptyModelResultsPreserveDraftWhileSuccessIsUndoable() {
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Bitmap photo = Bitmap.createBitmap(3, 2, Bitmap.Config.ARGB_8888);
            Bitmap existing = Bitmap.createBitmap(3, 2, Bitmap.Config.ARGB_8888);
            existing.setPixel(0, 0, 0x80ffffff);
            SubjectMaskSession s = new SubjectMaskSession(c, photo, existing);
            byte[] original = s.alpha();
            s.applyModelMask(null); assertArrayEquals(original, s.alpha());
            s.applyModelMask(new byte[6]); assertArrayEquals(original, s.alpha());
            s.applyModelMask(new byte[]{-1}); assertArrayEquals(original, s.alpha());
            assertFalse("Rejected results must not pollute undo history", s.history.canUndo());
            byte[] candidate = {0, -1, -1, 0, 0, 0}; s.applyModelMask(candidate);
            assertArrayEquals(candidate, s.alpha()); s.undo(); assertArrayEquals(original, s.alpha());
            s.dispose();
        });
    }
    @Test public void oddWidthMaskRoundTripsAndKeepsSavedAlpha() {
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Bitmap photo = Bitmap.createBitmap(101, 37, Bitmap.Config.ARGB_8888), saved = Bitmap.createBitmap(101, 37, Bitmap.Config.ARGB_8888);
        saved.setPixel(100, 36, Color.argb(200, 255, 255, 255));
        SubjectMaskSession s = new SubjectMaskSession(c, photo, saved);
        byte[] alpha = s.alpha();
        assertEquals(101 * 37, alpha.length); assertEquals(200, alpha[alpha.length - 1] & 255);
        for (int i = 0; i < alpha.length; i += 3) alpha[i] = (byte) i;
        s.setAlpha(alpha); assertArrayEquals(alpha, s.alpha());
        s.dispose();
    }
}
