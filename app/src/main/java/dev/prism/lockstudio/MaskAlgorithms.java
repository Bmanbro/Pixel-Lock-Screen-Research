package dev.prism.lockstudio;

import java.nio.FloatBuffer;

/** Image-independent mask operations; no model or Android runtime needed for these checks. */
final class MaskAlgorithms {
    private MaskAlgorithms() {}

    static byte[] confidenceAlpha(FloatBuffer confidence, int width, int height) {
        int count = Math.multiplyExact(width, height);
        if (width <= 0 || height <= 0 || confidence == null || confidence.remaining() != count) {
            throw new IllegalArgumentException("The foreground result does not match the photo");
        }
        FloatBuffer input = confidence.duplicate();
        byte[] alpha = new byte[count];
        for (int i = 0; i < count; i++) {
            float value = input.get();
            // Preserve soft edges, but remove weak background confidence instead of a hazy full mask.
            value = Float.isFinite(value) ? Math.max(0, Math.min(1, (value - .15f) / .7f)) : 0;
            alpha[i] = (byte) Math.round(value * 255);
        }
        return alpha;
    }

    /** Four-connected selection. Matching the seed avoids gradual color drift across the photo. */
    static byte[] colorRegion(int[] colors, int width, int height, int x, int y, int tolerance) {
        int count = Math.multiplyExact(width, height);
        if (width <= 0 || height <= 0 || colors.length != count || x < 0 || y < 0 || x >= width || y >= height) {
            throw new IllegalArgumentException("Invalid photo or selection point");
        }
        byte[] selected = new byte[count];
        boolean[] visited = new boolean[count];
        int[] queue = new int[count];
        int seed = y * width + x, reference = colors[seed];
        int limit = Math.max(0, Math.min(255, tolerance));
        int head = 0, tail = 1; queue[0] = seed; visited[seed] = true;
        while (head < tail) {
            int index = queue[head++], color = colors[index];
            int r = Math.abs((color >> 16 & 255) - (reference >> 16 & 255));
            int g = Math.abs((color >> 8 & 255) - (reference >> 8 & 255));
            int b = Math.abs((color & 255) - (reference & 255));
            if (Math.max(r, Math.max(g, b)) > limit) continue;
            selected[index] = (byte) 255;
            int ix = index % width;
            if (ix > 0 && !visited[index - 1]) { visited[index - 1] = true; queue[tail++] = index - 1; }
            if (ix + 1 < width && !visited[index + 1]) { visited[index + 1] = true; queue[tail++] = index + 1; }
            if (index >= width && !visited[index - width]) { visited[index - width] = true; queue[tail++] = index - width; }
            if (index + width < count && !visited[index + width]) { visited[index + width] = true; queue[tail++] = index + width; }
        }
        return selected;
    }
}
