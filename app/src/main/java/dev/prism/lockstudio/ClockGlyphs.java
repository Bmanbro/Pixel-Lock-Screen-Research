package dev.prism.lockstudio;

import android.graphics.*;

/** Fixed digit cells prevent changing times from stretching the face; path union removes internal seams. */
final class ClockGlyphs {
    static Path outline(Typeface face, String text, float spacing, RectF destination) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setTypeface(face); p.setTextSize(200);
        float digitWidth = 0;
        for (char digit : "0123456789".toCharArray()) digitWidth = Math.max(digitWidth, p.measureText(String.valueOf(digit)));
        Path reference = new Path(); p.getTextPath("0123456789", 0, 10, 0, 0, reference);
        RectF metrics = new RectF(); reference.computeBounds(metrics, true);
        if (metrics.height() <= 0 || digitWidth <= 0) return new Path();
        float gap = spacing * 200, cursor = 0;
        Path raw = new Path();
        for (int i = 0; i < text.length(); i++) {
            String glyph = text.substring(i, i + 1);
            float advance = p.measureText(glyph), cell = glyph.equals(":") ? advance : digitWidth;
            Path part = new Path(); p.getTextPath(glyph, 0, 1, cursor + (cell - advance) / 2, 0, part);
            raw.addPath(part); cursor += cell + (i + 1 < text.length() ? gap : 0);
        }
        Path clean = new Path();
        if (!clean.op(raw, new Path(), Path.Op.UNION)) clean.set(raw);
        float sx = destination.width() / Math.max(1, cursor), sy = destination.height() / metrics.height();
        Matrix m = new Matrix(); m.setScale(sx, sy); m.postTranslate(destination.left, destination.top - metrics.top * sy);
        clean.transform(m); return clean;
    }
}
