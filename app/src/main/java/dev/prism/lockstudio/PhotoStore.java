package dev.prism.lockstudio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.util.AtomicFile;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

final class PhotoStore {
    private PhotoStore() {}
    static File photoFile(Context c) { return new File(c.getFilesDir(), "photo.png"); }
    static File maskFile(Context c) { return new File(c.getFilesDir(), "mask.png"); }
    static Bitmap load(File f) { return f.isFile() ? BitmapFactory.decodeFile(f.getPath()) : null; }
    static void importPhoto(Context c, Uri uri) throws IOException {
        Bitmap bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(), uri),
            (decoder, info, source) -> {
                int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                float scale = Math.min(1f, 1600f / Math.max(w, h));
                decoder.setTargetSize(Math.max(1, Math.round(w * scale)), Math.max(1, Math.round(h * scale)));
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            });
        // Delete the old mask before replacing its source image; never apply it to a different photo.
        if (maskFile(c).exists() && !maskFile(c).delete()) throw new IOException("Could not clear previous depth mask");
        try { save(photoFile(c), bitmap); } finally { bitmap.recycle(); }
    }
    static void save(File path, Bitmap bitmap) throws IOException {
        AtomicFile file = new AtomicFile(path);
        FileOutputStream out = null;
        try {
            out = file.startWrite();
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) throw new IOException("Image encoding failed");
            file.finishWrite(out);
        } catch (IOException e) {
            file.failWrite(out);
            throw e;
        }
    }
    static void reset(Context c) throws IOException {
        for (File f : new File[]{maskFile(c), photoFile(c)}) {
            if (f.exists() && !f.delete()) throw new IOException("Could not remove saved image");
        }
    }
}
