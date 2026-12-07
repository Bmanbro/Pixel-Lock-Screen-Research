package dev.prism.lockstudio;

import org.junit.Test;
import java.time.ZonedDateTime;
import static org.junit.Assert.*;

public class ClockMathTest {
    @Test public void midnightAndNoonRespectClockPreference() {
        ZonedDateTime midnight = ZonedDateTime.parse("2026-12-07T00:05:00-05:00[America/New_York]");
        assertEquals("12:05", ClockMath.time(midnight, false));
        assertEquals("00:05", ClockMath.time(midnight, true));
        assertEquals("12:05", ClockMath.time(midnight.plusHours(12), false));
        assertEquals("13:05", ClockMath.time(midnight.plusHours(13), true));
    }
    @Test public void tickAlignsToMinuteWithoutBusyLoop() {
        assertEquals(60_000L, ClockMath.nextMinuteDelay(0));
        assertEquals(1L, ClockMath.nextMinuteDelay(59_999));
        assertEquals(30_000L, ClockMath.nextMinuteDelay(90_000));
        assertEquals(1L, ClockMath.nextMinuteDelay(-1));
    }
    @Test public void centerCropUsesSameTransformForMaskAndPhoto() {
        assertArrayEquals(new float[]{2f, -100f, 0}, ClockMath.crop(200, 400, 200, 800), .0001f);
        assertArrayEquals(new float[]{2f, 0, -100f}, ClockMath.crop(400, 200, 800, 200), .0001f);
        assertArrayEquals(new float[]{1f, 0, 0}, ClockMath.crop(1440, 3120, 1440, 3120), .0001f);
    }
    @Test(expected = IllegalArgumentException.class) public void invalidCropDimensionsFailClearly() { ClockMath.crop(0, 200, 400, 800); }
    @Test public void corruptedValuesCannotEscapeSafeBounds() {
        assertEquals(.12f, ClockMath.clamp(Float.NaN, .12f, .64f), .00001f);
        assertEquals(.64f, ClockMath.clamp(100, .12f, .64f), .00001f);
        assertEquals(.22f, ClockMath.clamp(.22f, .12f, .64f), .00001f);
    }
}
