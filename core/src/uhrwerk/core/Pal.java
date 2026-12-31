package uhrwerk.core;

/** Colour palette (PVCOMP corporate colours plus neutrals). */
final class Pal {
    static final int BLUE = 0xFF005064, ORANGE = 0xFFF07C01, SLATE = 0xFF253C48, TAUPE = 0xFF918277,
            TEAL = 0xFF027987, CYAN = 0xFF46BDCF, WHITE = 0xFFFFFFFF, INK = 0xFF0B1820, CREAM = 0xFFF6EEE4,
            BLACK = 0xFF000000;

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
