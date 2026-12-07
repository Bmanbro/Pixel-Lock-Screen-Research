package dev.prism.lockstudio;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Pure clock/crop logic shared by the view and wallpaper; no Android dependencies. */
public final class ClockMath {
    private ClockMath() {}
    public static String time(ZonedDateTime now, boolean twentyFour) {
        return now.format(DateTimeFormatter.ofPattern(twentyFour ? "HH:mm" : "h:mm", Locale.getDefault()));
    }
    public static long nextMinuteDelay(long epochMillis) {
        return 60_000L - Math.floorMod(epochMillis, 60_000L);
    }
    public static float clamp(float value, float low, float high) {
        return Float.isFinite(value) ? Math.max(low, Math.min(high, value)) : low;
    }
    /** Center-crop scale and translation; use the exact same transform for the foreground. */
    public static float[] crop(int imageWidth, int imageHeight, int width, int height) {
        if (imageWidth <= 0 || imageHeight <= 0 || width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Image and viewport dimensions must be positive");
        }
        float scale = Math.max((float) width / imageWidth, (float) height / imageHeight);
        return new float[]{scale, (width - imageWidth * scale) / 2f, (height - imageHeight * scale) / 2f};
    }
}
