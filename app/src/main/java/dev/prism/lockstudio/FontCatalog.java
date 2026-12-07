package dev.prism.lockstudio;

import android.content.Context;
import android.database.Cursor;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.net.Uri;
import android.provider.OpenableColumns;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.*;

final class FontCatalog {
    static final String[] NAMES = {"Tall", "Round", "Editorial", "Bebas Neue", "Anton", "Orbitron", "Space Grotesk", "DM Serif", "Bungee", "Mono", "Light", "Serif Italic"};
    private static final String[] ASSETS = {"bebas.ttf", "anton.ttf", "orbitron.ttf", "space.ttf", "editorial.ttf", "bungee.ttf"};
    private static final Map<String, Typeface> CACHE = new HashMap<>();
    static Typeface face(Context c, int index, String imported) {
        int n = Math.max(0, Math.min(NAMES.length - 1, index));
        if (c == null && (n >= 3 && n <= 8 || !imported.isEmpty())) return Typeface.DEFAULT;
        String key = imported.isEmpty() ? "builtin-" + n : imported;
        synchronized (CACHE) {
            Typeface cached = CACHE.get(key); if (cached != null) return cached;
            Typeface result = null;
            try {
                if (!imported.isEmpty() && imported.matches("[a-f0-9]{64}\\.font")) {
                    File f = new File(directory(c), imported);
                    if (f.isFile()) result = new Typeface.Builder(f).build();
                } else if (n >= 3 && n <= 8 && c != null) result = Typeface.createFromAsset(c.getAssets(), "fonts/" + ASSETS[n - 3]);
                else result = switch (n) {
                    case 0 -> Typeface.create("sans-serif-condensed", Typeface.BOLD);
                    case 1 -> Typeface.create("sans-serif", Typeface.BOLD);
                    case 2 -> Typeface.create("serif", Typeface.NORMAL);
                    case 9 -> Typeface.create("monospace", Typeface.NORMAL);
                    case 10 -> Typeface.create("sans-serif-light", Typeface.NORMAL);
                    case 11 -> Typeface.create("serif", Typeface.ITALIC);
                    default -> Typeface.DEFAULT;
                };
            } catch (RuntimeException ignored) { /* A removed/unsupported import falls back safely. */ }
            if (result == null) return Typeface.DEFAULT;
            CACHE.put(key, result); return result;
        }
    }
    static File directory(Context c) { return new File(c.getFilesDir(), "fonts"); }
    static String label(Context c, String id) {
        return c.getSharedPreferences("font_labels", Context.MODE_PRIVATE).getString(id, "Imported font");
    }
    static List<String> imported(Context c) {
        String[] files = directory(c).list((d, n) -> n.matches("[a-f0-9]{64}\\.font"));
        List<String> result = new ArrayList<>(files == null ? List.of() : Arrays.asList(files));
        result.sort(Comparator.comparing(n -> label(c, n))); return result;
    }
    static String importFont(Context c, Uri uri) throws Exception {
        File dir = directory(c);
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Could not create font library");
        if (imported(c).size() >= 20) throw new IOException("Your library has 20 imported fonts. Use an existing font.");
        String name = "Imported font";
        try (Cursor cursor = c.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) name = cursor.getString(0);
        }
        if (name == null || name.isBlank()) name = "Imported font";
        name = name.replaceAll("[\\p{Cntrl}]", ""); name = name.substring(0, Math.min(80, name.length()));
        File temp = File.createTempFile("incoming-", ".tmp", dir);
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream in = c.getContentResolver().openInputStream(uri); OutputStream out = new FileOutputStream(temp)) {
                if (in == null) throw new IOException("Could not open font");
                byte[] buffer = new byte[8192]; int count, total = 0;
                while ((count = in.read(buffer)) != -1) {
                    total += count; if (total > 12 * 1024 * 1024) throw new IOException("Choose a font smaller than 12 MB");
                    digest.update(buffer, 0, count); out.write(buffer, 0, count);
                }
            }
            try (DataInputStream input = new DataInputStream(new FileInputStream(temp))) {
                int magic = input.readInt();
                if (magic != 0x00010000 && magic != 0x4f54544f && magic != 0x74746366) throw new IOException("Choose a TTF or OTF font file");
            }
            Typeface type = new Typeface.Builder(temp).build();
            if (type == null) throw new IOException("Android could not load this font");
            Paint p = new Paint(); p.setTypeface(type);
            for (char digit : "0123456789:".toCharArray()) if (!p.hasGlyph(String.valueOf(digit))) throw new IOException("This font needs digits 0–9 and a colon");
            StringBuilder id = new StringBuilder(); for (byte value : digest.digest()) id.append(String.format(Locale.ROOT, "%02x", value & 255));
            id.append(".font"); File destination = new File(dir, id.toString());
            Files.move(temp.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING);
            c.getSharedPreferences("font_labels", Context.MODE_PRIVATE).edit().putString(id.toString(), name).apply();
            return id.toString();
        } finally { if (temp.exists() && !temp.delete()) temp.deleteOnExit(); }
    }
}
