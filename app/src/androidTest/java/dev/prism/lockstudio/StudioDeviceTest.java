package dev.prism.lockstudio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.time.ZonedDateTime;
import static org.junit.Assert.*;
import static androidx.test.espresso.Espresso.*;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static androidx.test.espresso.assertion.ViewAssertions.*;

@RunWith(AndroidJUnit4.class)
public class StudioDeviceTest {
    @Test public void editorLaunchesAndReturnsFromPreview() {
        try (ActivityScenario<MainActivity> activity = ActivityScenario.launch(MainActivity.class)) {
            onView(withText("Prism")).check(matches(isDisplayed()));
            onView(withText("Open preview")).perform(scrollTo(), click());
            onView(withText("PRISM  /  PREVIEW")).check(matches(isDisplayed()));
            onView(withText("Close preview")).perform(click());
            onView(withText("Prism")).check(matches(isDisplayed()));
        }
    }
    @Test public void chosenFinishSurvivesActivityRecreation() {
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        SceneSettings original = SceneSettings.load(c);
        try (ActivityScenario<MainActivity> activity = ActivityScenario.launch(MainActivity.class)) {
            onView(withText("Outline")).perform(scrollTo(), click());
            activity.recreate();
            onView(withText("Outline")).perform(scrollTo()).check(matches(isSelected()));
            assertEquals(1, SceneSettings.load(c).style);
        } finally { original.save(c); }
    }
    @Test public void foregroundActuallyOccludesClockPixels() {
        SceneRenderer r = new SceneRenderer(); // no imported user photo; deterministic original sample
        SceneSettings s = new SceneSettings(); s.position = .34f; s.style = 2;
        Bitmap front = Bitmap.createBitmap(400, 867, Bitmap.Config.ARGB_8888);
        Bitmap back = Bitmap.createBitmap(400, 867, Bitmap.Config.ARGB_8888);
        ZonedDateTime fixed = ZonedDateTime.parse("2026-12-07T09:41:00-05:00[America/New_York]");
        s.depth = false; r.draw(new Canvas(front), 400, 867, s, fixed, true);
        s.depth = true; r.draw(new Canvas(back), 400, 867, s, fixed, true);
        int differences = 0;
        for (int y = 340; y < 540; y++) for (int x = 80; x < 350; x++) {
            if (front.getPixel(x, y) != back.getPixel(x, y)) differences++;
        }
        assertTrue("Foreground should cover a visible portion of the clock", differences > 1000);
        assertEquals("Top sky should stay unchanged", front.getPixel(30, 30), back.getPixel(30, 30));
        front.recycle(); back.recycle();
    }
    @Test public void finishChoicesProduceDifferentArtwork() {
        SceneRenderer r = new SceneRenderer(); SceneSettings s = new SceneSettings();
        Bitmap glass = Bitmap.createBitmap(300, 650, Bitmap.Config.ARGB_8888);
        Bitmap outline = Bitmap.createBitmap(300, 650, Bitmap.Config.ARGB_8888);
        ZonedDateTime time = ZonedDateTime.parse("2026-12-07T09:41:00Z");
        r.draw(new Canvas(glass), 300, 650, s, time, true);
        s.style = 1; r.draw(new Canvas(outline), 300, 650, s, time, true);
        assertFalse(glass.sameAs(outline)); glass.recycle(); outline.recycle();
    }
    @Test public void paintingAndSavingSubjectCreatesUsableMask() throws Exception {
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        java.io.File photoFile = PhotoStore.photoFile(c), maskFile = PhotoStore.maskFile(c);
        byte[] originalPhoto = photoFile.isFile() ? java.nio.file.Files.readAllBytes(photoFile.toPath()) : null;
        byte[] originalMask = maskFile.isFile() ? java.nio.file.Files.readAllBytes(maskFile.toPath()) : null;
        Bitmap fixture = Bitmap.createBitmap(400, 800, Bitmap.Config.ARGB_8888);
        fixture.eraseColor(0xff305670);
        try {
            PhotoStore.reset(c); PhotoStore.save(photoFile, fixture);
            try (ActivityScenario<MaskActivity> activity = ActivityScenario.launch(MaskActivity.class)) {
                onView(withContentDescription("Paint foreground mask on photo; drag to select the subject")).perform(swipeDown());
                onView(withText("Save depth")).perform(click());
                long deadline = android.os.SystemClock.uptimeMillis() + 5000;
                while (!maskFile.isFile() && android.os.SystemClock.uptimeMillis() < deadline) {
                    android.os.SystemClock.sleep(20);
                }
                assertTrue("Save must create a mask", maskFile.isFile());
                Bitmap saved = PhotoStore.load(maskFile); assertNotNull(saved);
                int painted = 0;
                for (int y = 0; y < saved.getHeight(); y += 4) for (int x = 0; x < saved.getWidth(); x += 4) {
                    if (android.graphics.Color.alpha(saved.getPixel(x, y)) > 0) painted++;
                }
                assertTrue("The brush gesture must paint a visible subject region", painted > 20); saved.recycle();
            }
        } finally {
            fixture.recycle(); PhotoStore.reset(c);
            if (originalPhoto != null) java.nio.file.Files.write(photoFile.toPath(), originalPhoto);
            if (originalMask != null) java.nio.file.Files.write(maskFile.toPath(), originalMask);
        }
    }
}
