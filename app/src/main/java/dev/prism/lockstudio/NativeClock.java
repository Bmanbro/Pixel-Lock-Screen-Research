package dev.prism.lockstudio;

import android.Manifest;
import android.app.WallpaperInfo;
import android.app.WallpaperManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Settings;

/** ADB-enabled, build-scoped visible clock replacement. Never changes keyguard authentication. */
final class NativeClock {
    static final String KEY = "lock_screen_custom_clock_face";
    static final String PREFS = "native_clock_recovery";
    static boolean supported() {
        return "Pixel 7 Pro".equals(Build.MODEL) && "CP3A.261005.002.A1".equals(Build.ID);
    }
    static boolean permitted(Context c) {
        return c.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED;
    }
    static boolean active(Context c) { return prefs(c).getBoolean("pending", false); }
    static boolean applied(Context c) {
        return active(c) && permitted(c) && java.util.Objects.equals(prefs(c).getString("applied",null),Settings.Secure.getString(c.getContentResolver(),KEY));
    }
    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }
    static boolean wallpaperApplied(Context c) {
        if (Build.VERSION.SDK_INT < 34) return false;
        WallpaperManager wm = WallpaperManager.getInstance(c);
        WallpaperInfo info = wm.getWallpaperInfo(WallpaperManager.FLAG_LOCK);
        if (info == null && wm.getWallpaperId(WallpaperManager.FLAG_LOCK) < 0) info = wm.getWallpaperInfo(WallpaperManager.FLAG_SYSTEM);
        return info != null && c.getPackageName().equals(info.getPackageName())
            && PrismWallpaper.class.getName().equals(info.getServiceName());
    }
    private static ClockReplacement transaction(Context c) {
        SharedPreferences p = prefs(c);
        return new ClockReplacement(new ClockReplacement.Store() {
            public String read() { return Settings.Secure.getString(c.getContentResolver(), KEY); }
            public void write(String value) {
                if (!Settings.Secure.putString(c.getContentResolver(), KEY, value)) throw new IllegalStateException("Android refused the clock setting.");
            }
            public String backup() { return p.getString("original", null); }
            public String applied() { return p.getString("applied", null); }
            public boolean pending() { return p.getBoolean("pending", false); }
            public void save(String original, String applied) {
                if (!p.edit().putString("original", original).putString("applied", applied).putBoolean("pending", true).commit())
                    throw new IllegalStateException("Could not save clock recovery data.");
            }
            public void clear() {
                if (!p.edit().clear().commit()) throw new IllegalStateException("Could not finish clock recovery.");
            }
        });
    }
    static void enable(Context c) throws Exception {
        if (!supported()) throw new IllegalStateException("This Android build has not been validated for clock replacement.");
        if (!permitted(c)) throw new IllegalStateException("USB setup is required. See the repository’s live-clock setup instructions.");
        if (!wallpaperApplied(c)) throw new IllegalStateException("Apply Prism to the lock screen first, then enable its clock.");
        transaction(c).enable();
    }
    static void restore(Context c) { transaction(c).restore(); }
    static void reconcile(Context c) {
        // Also handles Android's clock picker overriding our setting. Never re-hide that choice.
        if (!active(c) || !permitted(c)) return;
        if (!wallpaperApplied(c) || !prefs(c).getString("applied", "").equals(Settings.Secure.getString(c.getContentResolver(), KEY))) {
            try { restore(c); } catch (RuntimeException ignored) { /* Keep backup for an explicit retry. */ }
        }
    }
}
