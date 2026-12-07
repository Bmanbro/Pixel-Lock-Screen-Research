package dev.prism.lockstudio;

import android.content.Context;
import android.content.SharedPreferences;

final class SceneSettings {
    static final String PREFS = "prism_scene";
    static final int[] TINTS = {0xffc5f3d8, 0xffd9eaff, 0xffffc5d7, 0xffffd49d};
    int style, font, tint;
    float size = .86f, position = .22f;
    boolean depth = true, twentyFour = false, wallpaperClock = false;

    static SceneSettings load(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        SceneSettings s = new SceneSettings();
        s.style = Math.max(0, Math.min(2, p.getInt("style", 0)));
        s.font = Math.max(0, Math.min(2, p.getInt("font", 0)));
        s.tint = Math.max(0, Math.min(3, p.getInt("tint", 0)));
        s.size = ClockMath.clamp(p.getFloat("size", .86f), .45f, .96f);
        s.position = ClockMath.clamp(p.getFloat("position", .22f), .12f, .64f);
        s.depth = p.getBoolean("depth", true);
        s.twentyFour = p.getBoolean("twentyFour", android.text.format.DateFormat.is24HourFormat(c));
        s.wallpaperClock = p.getBoolean("wallpaperClock", false);
        return s;
    }

    void save(Context c) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt("style", style).putInt("font", font).putInt("tint", tint)
            .putFloat("size", size).putFloat("position", position).putBoolean("depth", depth)
            .putBoolean("twentyFour", twentyFour).putBoolean("wallpaperClock", wallpaperClock).apply();
    }
}
