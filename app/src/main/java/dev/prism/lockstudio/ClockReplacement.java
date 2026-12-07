package dev.prism.lockstudio;

import org.json.JSONObject;
import java.util.Objects;

/** Transaction with a durable pre-change snapshot; backend is injectable for device tests. */
final class ClockReplacement {
    interface Store {
        String read();
        void write(String value);
        String backup();
        String applied();
        boolean pending();
        void save(String original, String applied);
        void clear();
    }
    private final Store store;
    ClockReplacement(Store store) { this.store = store; }

    void enable() throws Exception {
        if (store.pending()) {
            if (Objects.equals(store.read(), store.applied())) return;
            throw new IllegalStateException("Clock settings changed. Restore first, then enable again.");
        }
        String original = store.read();
        JSONObject clock = original == null ? new JSONObject().put("clockId", "DEFAULT") : new JSONObject(original);
        if (!"DEFAULT".equals(clock.optString("clockId", "DEFAULT")))
            throw new IllegalStateException("Select Pixel’s default clock in Wallpaper & style first.");
        clock.put("seedColor", 0);
        String applied = clock.toString();
        store.save(original, applied); // Must reach durable storage BEFORE changing Android.
        store.write(applied);
        if (!Objects.equals(store.read(), applied)) throw new IllegalStateException("Android did not accept the clock change.");
    }

    /** Do not overwrite a newer clock choice made in Android's picker. */
    boolean restore() {
        if (!store.pending()) return false;
        if (Objects.equals(store.read(), store.applied())) {
            store.write(store.backup());
            if (!Objects.equals(store.read(), store.backup())) throw new IllegalStateException("Clock restoration needs retrying.");
        }
        store.clear();
        return true;
    }
}
