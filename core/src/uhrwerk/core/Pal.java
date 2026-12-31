package uhrwerk.core;

/** Natural jungle palette: greens for foliage, blues for water and sky, warm accents for animals, fruit and flowers. */
final class Pal {
    static final int INK = 0xFF0A1712, DEEP = 0xFF0F3B2A, LEAF = 0xFF2F8F46, LIME = 0xFFA6DC4E,
            WATER = 0xFF2B9CC4, SKY = 0xFF6FD3F2, NIGHT = 0xFF1B2A4A, STONE = 0xFF4D5B66,
            ORANGE = 0xFFFF9A2E, RED = 0xFFE2472F, PINK = 0xFFE85A9B, PURPLE = 0xFF8E3FA8, YELLOW = 0xFFFFD84A,
            BARK = 0xFF7B5A40, GLOW = 0xFF7CF5C8, EMERALD = 0xFF1FB38A,
            WHITE = 0xFFFFFFFF, CREAM = 0xFFFFF3DC, BLACK = 0xFF000000;

    private Pal() {}

    static int mix(int a, int b, float t) {
        float s = 1f - t;
        int aa = (int) (((a >>> 24) & 255) * s + ((b >>> 24) & 255) * t);
        int r = (int) (((a >> 16) & 255) * s + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * s + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * s + (b & 255) * t);
        return (aa << 24) | (r << 16) | (g << 8) | bl;
    }

    /** Same colour with the given opacity 0..1. */
    static int a(int c, float alpha) {
        int aa = Math.max(0, Math.min(255, (int) (alpha * 255f)));
        return (aa << 24) | (c & 0xFFFFFF);
    }
}
