package dev.prism.lockstudio;

import android.content.Context;
import android.content.SharedPreferences;

final class SceneSettings {
    static final String PREFS = "prism_scene";
    static final int[] TINTS = {0xffc5f3d8, 0xffd9eaff, 0xffffc5d7, 0xffffd49d};
    int style, font, tint;
    String customFont = "";
    int color = TINTS[0], endColor = 0xffbfa6ff;
    boolean customColor, gradient;
    float height = .28f, horizontal = .5f, spacing = 0f, opacity = 1f;
    int clockColor() { return customColor ? color : TINTS[tint]; }
    float size = .86f, position = .22f;
    boolean depth = true, twentyFour = false, wallpaperClock = false;

    static SceneSettings load(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        SceneSettings s = new SceneSettings();
        s.style = Math.max(0, Math.min(2, p.getInt("style", 0)));
        s.font = Math.max(0, Math.min(FontCatalog.NAMES.length - 1, p.getInt("font", 0)));
        s.tint = Math.max(0, Math.min(3, p.getInt("tint", 0)));
        s.size = ClockMath.clamp(p.getFloat("size", .86f), .2f, 1f);
        s.position = ClockMath.clamp(p.getFloat("position", .22f), .06f, .75f);
        s.customFont = p.getString("customFont", "");
        s.customColor = p.getBoolean("customColor", false); s.color = p.getInt("color", TINTS[0]) | 0xff000000;
        s.endColor = p.getInt("endColor", 0xffbfa6ff) | 0xff000000; s.gradient = p.getBoolean("gradient", false);
        float oldHeight = s.size * (s.font == 0 ? .70f : s.font == 1 ? .42f : .47f) / (3120f / 1440f);
        s.height = ClockMath.clamp(p.getFloat("height", oldHeight), .06f, .60f);
        s.horizontal = ClockMath.clamp(p.getFloat("horizontal", .5f), 0f, 1f);
        s.spacing = ClockMath.clamp(p.getFloat("spacing", 0), -.02f, .12f);
        s.opacity = ClockMath.clamp(p.getFloat("opacity", 1), .15f, 1f);
        s.depth = p.getBoolean("depth", true);
        s.twentyFour = p.getBoolean("twentyFour", android.text.format.DateFormat.is24HourFormat(c));
        s.wallpaperClock = p.getBoolean("wallpaperClock", false);
        return s;
    }

    void save(Context c) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("customFont", customFont).putBoolean("customColor", customColor).putInt("color", color)
            .putBoolean("gradient", gradient).putInt("endColor", endColor)
            .putFloat("height", height).putFloat("horizontal", horizontal).putFloat("spacing", spacing).putFloat("opacity", opacity)
            .putInt("style", style).putInt("font", font).putInt("tint", tint)
            .putFloat("size", size).putFloat("position", position).putBoolean("depth", depth)
            .putBoolean("twentyFour", twentyFour).putBoolean("wallpaperClock", wallpaperClock).apply();
    }
}
