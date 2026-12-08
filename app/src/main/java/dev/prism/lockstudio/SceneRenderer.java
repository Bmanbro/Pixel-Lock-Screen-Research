package dev.prism.lockstudio;

import android.content.Context;
import android.graphics.*;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** One compositing pipeline for editor, preview and wallpaper: background -> clock -> subject. */
final class SceneRenderer {
    // wallpaper, overlay and editor share one decoded copy per photo and mask version
    private static final class Images {
        final String key; final Bitmap photo, foreground; int users;
        Images(String key, Bitmap photo, Bitmap foreground) { this.key = key; this.photo = photo; this.foreground = foreground; }
    }
    private static Images shared;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private Images images;
    private Bitmap photo, foreground;
    private Context context;
    private static String key(Context c) {
        java.io.File p=PhotoStore.photoFile(c),m=PhotoStore.maskFile(c);
        return p.getPath()+"/"+p.lastModified()+"/"+p.length()+"/"+m.lastModified()+"/"+m.length();
    }
    boolean loadIfChanged(Context c) {
        if(images!=null && images.key.equals(key(c)))return false;
        load(c);return true;
    }

    void load(Context c) {
        String key = key(c); Images next;
        synchronized (SceneRenderer.class) {
            if (shared == null || !shared.key.equals(key)) shared = decode(c, key);
            next = shared; next.users++;
        }
        release(); context = c.getApplicationContext();
        images = next; photo = next.photo; foreground = next.foreground;
    }
    private static Images decode(Context c, String key) {
        Bitmap photo = PhotoStore.load(PhotoStore.photoFile(c)), foreground = null;
        Bitmap mask = PhotoStore.load(PhotoStore.maskFile(c));
        if (photo != null && mask != null && photo.getWidth() == mask.getWidth() && photo.getHeight() == mask.getHeight()) {
            foreground = Bitmap.createBitmap(photo.getWidth(), photo.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(foreground);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            canvas.drawBitmap(photo, 0, 0, p);
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            canvas.drawBitmap(mask, 0, 0, p);
        }
        if (mask != null) mask.recycle();
        return new Images(key, photo, foreground);
    }
    void release() {
        if (images != null) synchronized (SceneRenderer.class) {
            if (--images.users == 0) {
                if (images.photo != null) images.photo.recycle();
                if (images.foreground != null) images.foreground.recycle();
                if (shared == images) shared = null;
            }
        }
        images = null; photo = null; foreground = null;
    }
    boolean hasPhoto() { return photo != null; }
    boolean hasDepthMask() { return foreground != null; }
    private Matrix crop(int w, int h) {
        float[] v = ClockMath.crop(photo.getWidth(), photo.getHeight(), w, h);
        Matrix m = new Matrix(); m.setScale(v[0], v[0]); m.postTranslate(v[1], v[2]); return m;
    }
    void draw(Canvas c, int w, int h, SceneSettings s, ZonedDateTime now, boolean clock) {
        draw(c, w, h, s, now, clock, true);
    }
    void draw(Canvas c, int w, int h, SceneSettings s, ZonedDateTime now, boolean clock, boolean date) {
        if (w <= 0 || h <= 0) return;
        paint.reset(); paint.setAntiAlias(true); paint.setFilterBitmap(true);
        if (photo != null) c.drawBitmap(photo, crop(w, h), paint); else backdrop(c, w, h);
        if (clock) drawClock(c, w, h, s, now, date);
        if (s.depth) {
            if (photo == null) ridge(c, w, h);
            else if (foreground != null) c.drawBitmap(foreground, crop(w, h), paint);
        }
        // A subtle bottom scrim keeps preview controls readable without altering the image itself.
        paint.setShader(new LinearGradient(0, h * .75f, 0, h, 0x00091419, 0x99101a1c, Shader.TileMode.CLAMP));
        c.drawRect(0, h * .75f, w, h, paint); paint.setShader(null);
    }
    private void backdrop(Canvas c, int w, int h) {
        paint.setShader(new LinearGradient(0, 0, w * .5f, h,
            new int[]{0xff102c3c, 0xff526f79, 0xffcfbfa4, 0xffddb391}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, paint); paint.setShader(null);
        paint.setColor(0xffffdfb0); c.drawCircle(w * .74f, h * .27f, w * .15f, paint);
        Path distant = new Path();
        distant.moveTo(0, h * .61f); distant.lineTo(w * .31f, h * .43f);
        distant.lineTo(w * .57f, h * .61f); distant.lineTo(w * .81f, h * .46f);
        distant.lineTo(w, h * .59f); distant.lineTo(w, h); distant.lineTo(0, h); distant.close();
        paint.setColor(0xff697b78); c.drawPath(distant, paint);
        ridge(c, w, h);
    }
    private void ridge(Canvas c, int w, int h) {
        Path p = new Path();
        p.moveTo(-w * .08f, h * .82f); p.lineTo(w * .19f, h * .57f);
        p.lineTo(w * .33f, h * .60f); p.lineTo(w * .60f, h * .395f);
        p.lineTo(w * .67f, h * .465f); p.lineTo(w * .73f, h * .445f);
        p.lineTo(w * 1.1f, h * .85f); p.lineTo(w * 1.1f, h); p.lineTo(0, h); p.close();
        paint.setShader(new LinearGradient(0, h * .4f, w, h,
            new int[]{0xffa1b9ad, 0xff345861, 0xff112e3c}, null, Shader.TileMode.CLAMP));
        c.drawPath(p, paint); paint.setShader(null);
        Path face = new Path(); face.moveTo(w * .60f, h * .395f);
        face.lineTo(w * .50f, h * .72f); face.lineTo(w * .27f, h * .89f);
        face.lineTo(w, h); face.lineTo(w, h * .75f); face.lineTo(w * .73f, h * .445f);
        face.lineTo(w * .67f, h * .465f); face.close();
        paint.setShader(new LinearGradient(w * .5f, h * .4f, w, h, 0xff446878, 0xff102737, Shader.TileMode.CLAMP));
        c.drawPath(face, paint); paint.setShader(null);
        // Contour strokes are original artwork and remain aligned in the foreground pass.
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(w * .0015f); paint.setColor(0x256f9797);
        for (int i = 0; i < 13; i++) {
            Path line = new Path(); line.moveTo(w * (.63f + i * .011f), h * (.48f + i * .018f));
            line.cubicTo(w * .6f, h * .70f, w * .83f, h * .81f, w * 1.08f, h * (.87f + i * .016f));
            c.drawPath(line, paint);
        }
        paint.setStyle(Paint.Style.FILL);
    }
    private void drawClock(Canvas c, int w, int h, SceneSettings s, ZonedDateTime now, boolean date) {
        int tint = s.clockColor();
        float width = w * s.size, height = h * s.height;
        float left = (w - width) * s.horizontal, top = Math.min(h * s.position, h - height);
        float dateY = Math.max(h * .10f, h * s.position - w * .055f), pad = w * .05f;
        // opacity layer covers only the date and clock band
        int layer = s.opacity >= 1 ? c.save()
            : c.saveLayerAlpha(0, Math.min(top, date ? dateY - w * .043f : top) - pad, w, top + height + pad, Math.round(s.opacity * 255));
        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        paint.setTextAlign(Paint.Align.CENTER); paint.setTextSize(w * .043f); paint.setColor(tint);
        paint.setShadowLayer(w * .009f, 0, 1, 0x77000000);
        if (date) c.drawText(now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault())), w / 2f, dateY, paint);
        paint.clearShadowLayer();
        Path glyph = ClockGlyphs.outline(FontCatalog.face(context, s.font, s.customFont),
            ClockMath.time(now, s.twentyFour), s.spacing, new RectF(left, top, left + width, top + height));
        drawMaterial(c, w, h, s, glyph, new RectF(left, top, left + width, top + height));
        c.restoreToCount(layer);
    }
    /** Shared finish for clocks and the optional native-control artwork. */
    void drawMaterial(Canvas c, int w, int h, SceneSettings s, Path glyph, RectF bounds) {
        paint.reset(); paint.setAntiAlias(true); paint.setFilterBitmap(true);
        int tint = s.clockColor();
        if (s.style == 0) {
            // Photo refraction is clipped to the glyph, with a translucent tint and lit edges.
            if (photo != null) {
                BitmapShader image = new BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                Matrix m = crop(w, h); m.postTranslate(w * .008f, h * .003f); image.setLocalMatrix(m);
                paint.setShader(image); paint.setAlpha(200); c.drawPath(glyph, paint);
                paint.setAlpha(255); paint.setShader(null);
            }
            paint.setShader(new LinearGradient(0, bounds.top, w, bounds.bottom,
                new int[]{withAlpha(tint, 210), withAlpha(tint, 75), withAlpha(s.gradient ? s.endColor : tint, 140)},
                new float[]{0, .52f, 1}, Shader.TileMode.CLAMP));
            c.drawPath(glyph, paint); paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1, w * .0023f));
            paint.setShader(new LinearGradient(0, bounds.top, w, bounds.bottom,
                new int[]{0xf5ffffff, withAlpha(tint, 100), 0xc5ffffff}, null, Shader.TileMode.CLAMP));
            c.drawPath(glyph, paint); paint.setShader(null); paint.setStyle(Paint.Style.FILL);
        } else if (s.style == 1) {
            paint.setColor(tint); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(w * .0035f);
            if (s.gradient) paint.setShader(new LinearGradient(bounds.left, bounds.top, bounds.right, bounds.bottom, tint, s.endColor, Shader.TileMode.CLAMP));
            c.drawPath(glyph, paint); paint.setShader(null); paint.setStyle(Paint.Style.FILL);
        } else {
            paint.setColor(tint);
            if (s.gradient) paint.setShader(new LinearGradient(bounds.left, bounds.top, bounds.right, bounds.bottom, tint, s.endColor, Shader.TileMode.CLAMP));
            c.drawPath(glyph, paint); paint.setShader(null);
        }
    }
    private static int withAlpha(int color, int alpha) { return (color & 0xffffff) | (alpha << 24); }
}
