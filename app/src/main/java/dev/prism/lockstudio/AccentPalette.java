package dev.prism.lockstudio;

import org.json.JSONObject;
import java.util.Objects;

/** Independent theme transaction; a later Android theme selection always takes precedence. */
final class AccentPalette {
    private final ClockReplacement.Store store;
    AccentPalette(ClockReplacement.Store store) { this.store=store; }
    void apply(int color) throws Exception {
        String current=store.read();
        if(store.pending() && !Objects.equals(current,store.applied()))
            throw new IllegalStateException("Android’s theme changed. Use Restore system accent first, then try again.");
        JSONObject theme=current==null?new JSONObject():new JSONObject(current);
        String rgb=ClockColors.hex(color);
        theme.put("android.theme.customization.system_palette",rgb);
        theme.put("android.theme.customization.accent_color",rgb);
        theme.put("android.theme.customization.color_source","preset");
        theme.put("android.theme.customization.theme_style","TONAL_SPOT");
        String applied=theme.toString();
        boolean previouslyPending=store.pending();
        String original=previouslyPending?store.backup():current;
        store.save(original,applied);
        try { store.write(applied); }
        catch(RuntimeException error) {
            // A rejected second color must still be able to restore the first color's baseline.
            if(previouslyPending && Objects.equals(store.read(),current))store.save(original,current);
            throw error;
        }
        if(!Objects.equals(store.read(),applied))throw new IllegalStateException("Android did not accept the accent. Restore and retry.");
    }
    boolean restore() {
        if(!store.pending())return false;
        boolean owned=Objects.equals(store.read(),store.applied());
        if(owned) {
            store.write(store.backup());
            if(!Objects.equals(store.read(),store.backup()))throw new IllegalStateException("Could not restore the accent; retry.");
        }
        store.clear();return owned;
    }
}
