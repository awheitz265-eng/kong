package uhrwerk.core;

import java.util.Random;

/**
 * Paints every sprite of the game once (shaded, with gradients and outlines) into offscreen bitmaps.
 * Each frame then only places those bitmaps, which keeps detailed art cheap at 120 Hz.
 * Sizes and pivots are in world units.
 */
final class Art {
    static final int SKY = 0, RIDGE = 1, FAR = 2, TRUNK = 3, LEAF_A = 4, LEAF_B = 5, LEAF_FG = 6, SHAFT = 7, VIGN = 8,
            PLAT_L = 9, PLAT_M = 10, PLAT_R = 11, PLAT_S = 12, LADDER = 13, ROLL = 14, ROLL_HOT = 15, FRUIT = 16, DROP = 17,
            ORCHID = 18, SHROOM_OFF = 19, SHROOM_ON = 20, SPIT = 21, LOG = 22, PETAL = 23, CORE = 24, LIFT = 25,
            CAP = 26, STEM = 27, BEETLE = 28, HEAD = 29, TORSO = 30, ARM_U = 31, ARM_L = 32, LEG_U = 33, LEG_L = 34,
            BUSH = 35, CANOPY = 36, PLAT_M2 = 37, COUNT = 38;

    static final int WOOD = Pal.mix(Pal.mix(Pal.TAUPE, Pal.ORANGE, 0.4f), Pal.CREAM, 0.12f), MOSS = Pal.mix(Pal.CYAN, Pal.TEAL, 0.22f),
            FUR = Pal.mix(Pal.ORANGE, Pal.TAUPE, 0.22f), FUR_D = Pal.mix(Pal.mix(Pal.ORANGE, Pal.TAUPE, 0.5f), Pal.INK, 0.5f),
            BAMBOO = Pal.mix(Pal.TAUPE, Pal.CREAM, 0.45f), SHELL = Pal.mix(Pal.SLATE, Pal.CYAN, 0.38f),
            OUT = Pal.a(Pal.INK, 0.92f);

    private static final int[] SKY_TOP = {
        Pal.mix(Pal.SLATE, Pal.BLUE, 0.6f), Pal.mix(Pal.INK, Pal.BLUE, 0.55f), Pal.mix(Pal.INK, Pal.BLUE, 0.3f),
        Pal.mix(Pal.INK, Pal.SLATE, 0.6f), Pal.mix(Pal.SLATE, Pal.BLUE, 0.7f), Pal.TEAL};
    private static final int[] SKY_MID = {
        Pal.TEAL, Pal.BLUE, Pal.mix(Pal.INK, Pal.BLUE, 0.7f), Pal.mix(Pal.SLATE, Pal.BLUE, 0.6f), Pal.TEAL,
        Pal.mix(Pal.CYAN, Pal.WHITE, 0.2f)};
    private static final int[] SKY_PALE = {
        Pal.mix(Pal.CYAN, Pal.CREAM, 0.55f), Pal.TEAL, Pal.BLUE, Pal.mix(Pal.BLUE, Pal.TEAL, 0.7f),
        Pal.mix(Pal.CYAN, Pal.CREAM, 0.35f), Pal.mix(Pal.CREAM, Pal.ORANGE, 0.2f)};
    private static final int[] SKY_HOR = {
        Pal.mix(Pal.ORANGE, Pal.CREAM, 0.2f), Pal.mix(Pal.TEAL, Pal.CYAN, 0.55f), Pal.TEAL, Pal.mix(Pal.TEAL, Pal.CYAN, 0.45f),
        Pal.mix(Pal.ORANGE, Pal.CREAM, 0.45f), Pal.mix(Pal.ORANGE, Pal.CREAM, 0.15f)};

    final float[] w = new float[COUNT], h = new float[COUNT], pvx = new float[COUNT], pvy = new float[COUNT];
    private final float[] q = new float[200];
    private int builtS = -1, bgLevel = -1;
    /** Ambient colour of the current backdrop, used to tint distant things. */
    int amb = Pal.TEAL, pale = Pal.CYAN, farDark = Pal.INK;

    static int lit(int c, float t) { return Pal.mix(c, Pal.WHITE, t); }
    static int dk(int c, float t) { return Pal.mix(c, Pal.INK, t); }

    void ensure(Gfx g, float scale, int level) {
        int s = Math.max(48, Math.min(176, ((int) Math.ceil(scale / 16f)) * 16));
        if (s != builtS) {
            builtS = s;
            bgLevel = -1;
            buildWorld(g, s);
            buildNuri(g, s * 1.6f);
        }
        if (level != bgLevel) {
            bgLevel = level;
            buildBackdrop(g, s, level);
        }
    }

    void draw(Gfx g, int id, float x, float y) { g.sprite(id, x, y, w[id], h[id]); }
    void centre(Gfx g, int id, float cx, float cy) { g.sprite(id, cx - w[id] / 2f, cy - h[id] / 2f, w[id], h[id]); }
    /** Draws the sprite so that its pivot lies on the current origin. */
    void pivot(Gfx g, int id) { g.sprite(id, -pvx[id], -pvy[id], w[id], h[id]); }

    private void begin(Gfx g, int id, float wu, float hu, float ppu) {
        w[id] = wu; h[id] = hu;
        g.spriteBegin(id, (int) Math.ceil(wu * ppu), (int) Math.ceil(hu * ppu));
        g.alpha(1f);
        g.save();
        g.scale(ppu, ppu);
    }

    private void end(Gfx g) {
        g.gradOff();
        g.restore();
        g.spriteEnd();
    }

    private void piv(int id, float x, float y) { pvx[id] = x; pvy[id] = y; }

    // --------------------------------------------------------------- helpers

    /** A pointed leaf lying along +x from the origin. */
    private void leaf(Gfx g, float len, float wid, int top, int bottom, int rib) {
        int n = 0;
        for (int i = 0; i <= 9; i++) {
            float t = i / 9f;
            q[n++] = len * t; q[n++] = -wid * (float) Math.sin(Math.PI * Math.pow(t, 0.62));
        }
        for (int i = 8; i >= 1; i--) {
            float t = i / 9f;
            q[n++] = len * t; q[n++] = wid * (float) Math.sin(Math.PI * Math.pow(t, 0.62));
        }
        g.gradLinear(0, -wid, 0, wid, top, bottom);
        g.poly(q, n / 2, 0);
        g.gradOff();
        g.line(0, 0, len * 0.94f, 0, wid * 0.09f, rib);
        for (int k = 1; k <= 4; k++) {
            float x = len * k / 5.4f, s = wid * 0.62f * (float) Math.sin(Math.PI * Math.pow(k / 5.4f, 0.62));
            g.line(x, 0, x + len * 0.09f, -s, wid * 0.045f, rib);
            g.line(x, 0, x + len * 0.09f, s, wid * 0.045f, rib);
        }
    }

    private void leafAt(Gfx g, float x, float y, float deg, float len, float wid, int top, int bottom, int rib) {
        g.save();
        g.translate(x, y);
        g.rotate(deg);
        leaf(g, len, wid, top, bottom, rib);
        g.restore();
    }

    /** Upper half of an ellipse with a flat base at cy. */
    private void dome(Gfx g, float cx, float cy, float rx, float ry, int c) {
        int n = 0;
        for (int i = 0; i <= 18; i++) {
            double a = Math.PI + i * Math.PI / 18;
            q[n++] = cx + rx * (float) Math.cos(a); q[n++] = cy + ry * (float) Math.sin(a);
        }
        g.poly(q, n / 2, c);
    }

    private void ball(Gfx g, float cx, float cy, float r, int light, int dark) {
        g.circle(cx, cy, r + r * 0.07f, OUT);
        g.gradRadial(cx - r * 0.3f, cy - r * 0.35f, r * 1.35f, light, dark);
        g.circle(cx, cy, r, 0);
        g.gradOff();
    }

    // -------------------------------------------------------------- backdrop

    private void buildBackdrop(Gfx g, int s, int lv) {
        lv = lv % 6;
        int top = SKY_TOP[lv], mid = SKY_MID[lv], pal = SKY_PALE[lv], hor = SKY_HOR[lv];
        amb = mid;
        pale = pal;
        Random r = new Random(11 + lv);

        begin(g, SKY, 128, 256, 1);
        g.gradLinear(0, 0, 0, 70, top, mid); g.rect(0, 0, 128, 71, 0);
        g.gradLinear(0, 70, 0, 112, mid, pal); g.rect(0, 70, 128, 43, 0);
        g.gradLinear(0, 112, 0, 138, pal, hor); g.rect(0, 112, 128, 27, 0);
        g.gradOff();
        g.rect(0, 138, 128, 118, hor);
        if (lv >= 1 && lv <= 4) {
            for (int i = 0; i < 46; i++) g.circle(r.nextFloat() * 128, r.nextFloat() * 95, 0.3f + r.nextFloat() * 0.6f, Pal.a(Pal.CREAM, 0.25f + r.nextFloat() * 0.65f));
        }
        if (lv >= 1 && lv <= 3) {
            float mx = lv == 2 ? 36 : 94, my = 30 + lv * 6;
            g.glow(mx, my, 46, Pal.a(Pal.CREAM, 0.4f));
        }
        if (lv == 0) { g.glow(34, 134, 90, Pal.a(Pal.ORANGE, 0.75f)); g.glow(34, 136, 34, Pal.a(Pal.CREAM, 0.9f)); }
        if (lv == 4) g.glow(96, 140, 90, Pal.a(Pal.ORANGE, 0.6f));
        if (lv == 5) {
            g.glow(70, 110, 120, Pal.a(Pal.CREAM, 0.75f));
            g.glow(70, 110, 46, Pal.WHITE);
        }
        for (int i = 0; i < 7; i++) {
            float cy = 30 + r.nextFloat() * 100;
            g.ellipse(r.nextFloat() * 128, cy, 26 + r.nextFloat() * 30, 2.5f + r.nextFloat() * 3f, Pal.a(cy > 95 ? Pal.CREAM : pal, 0.2f));
        }
        end(g);

        // distant table mountains above a river that mirrors them
        begin(g, RIDGE, 512, 160, 1);
        int farC = Pal.mix(pal, mid, 0.55f), nearC = Pal.mix(mid, top, 0.5f);
        for (int pass = 0; pass < 2; pass++) {
            int n = 0;
            float base = pass == 0 ? 64 : 84;
            q[n++] = 0; q[n++] = 112;
            for (int i = 0; i <= 64; i++) {
                double a = i / 64.0 * Math.PI * 2;
                float hgt = (float) (22 * Math.sin(a * 2 + 1 + pass * 2) + 12 * Math.sin(a * 5 + 2 + pass) + 5 * Math.sin(a * 11 + pass * 3));
                if (pass == 0) hgt = Math.round(hgt / 9f) * 9f;
                q[n++] = i * 8; q[n++] = base - hgt * (pass == 0 ? 1f : 0.6f);
            }
            q[n++] = 512; q[n++] = 112;
            g.gradLinear(0, 30, 0, 112, pass == 0 ? farC : nearC, Pal.mix(pass == 0 ? farC : nearC, pal, 0.5f));
            g.poly(q, n / 2, 0);
            g.gradOff();
        }
        g.gradLinear(0, 112, 0, 160, Pal.mix(pal, Pal.WHITE, 0.25f), Pal.mix(mid, top, 0.4f));
        g.rect(0, 112, 512, 48, 0);
        g.gradOff();
        for (int i = 0; i < 26; i++) {
            float y = 114 + r.nextFloat() * 44;
            g.rect(r.nextFloat() * 512, y, 14 + r.nextFloat() * 40, 0.8f, Pal.a(Pal.WHITE, 0.10f + 0.25f * (y - 114) / 44f * r.nextFloat()));
        }
        g.rect(0, 111, 512, 1.6f, Pal.a(Pal.WHITE, 0.35f));
        end(g);

        // silhouettes of the far jungle
        begin(g, FAR, 512, 256, 1);
        int f1 = Pal.mix(Pal.mix(mid, top, 0.45f), Pal.INK, 0.12f), f2 = Pal.mix(f1, pal, 0.28f);
        for (int layer = 0; layer < 2; layer++) {
            for (int k = 0; k < 9; k++) {
                float cx = k * 57f + r.nextFloat() * 30f, topY = 60 + r.nextFloat() * 60 + layer * 40;
                for (int rep = -1; rep <= 1; rep++) {
                    float x = cx + rep * 512f;
                    g.rect(x - 4, topY + 10, 8 + layer * 3, 256, layer == 0 ? f2 : f1);
                    Random rr = new Random(k * 31 + layer * 7 + lv);
                    for (int b = 0; b < 16; b++) {
                        float bx = x + (rr.nextFloat() - 0.5f) * 86, by = topY + (rr.nextFloat() - 0.5f) * 44, br = 8 + rr.nextFloat() * 15;
                        g.circle(bx, by, br, layer == 0 ? f2 : f1);
                        if (b % 3 == 0) g.rect(bx - 1, by, 2, 30 + rr.nextFloat() * 50, layer == 0 ? f2 : f1);
                    }
                }
            }
        }
        farDark = Pal.mix(f1, Pal.INK, 0.35f);
        g.gradLinear(0, 150, 0, 256, f1, farDark);
        g.rect(0, 158, 512, 98, 0);
        g.gradOff();
        for (int i = 0; i < 60; i++) g.circle(i * 8.8f, 158 + r.nextFloat() * 8, 7 + r.nextFloat() * 10, f1);
        end(g);

        // a mighty trunk for the middle distance, tiles vertically
        float ppu = s * 0.5f;
        int bark = Pal.mix(Pal.mix(Pal.TAUPE, Pal.SLATE, 0.45f), mid, 0.3f);
        begin(g, TRUNK, 2.6f, 8f, ppu);
        g.gradLinear(0.2f, 0, 1.6f, 0, dk(bark, 0.5f), lit(bark, 0.16f)); g.rect(0.2f, 0, 1.4f, 8, 0);
        g.gradLinear(1.6f, 0, 2.4f, 0, lit(bark, 0.16f), dk(bark, 0.42f)); g.rect(1.6f, 0, 0.8f, 8, 0);
        g.gradOff();
        for (int i = 0; i < 70; i++) {
            float x = 0.3f + r.nextFloat() * 2f, y = r.nextFloat() * 8f, len = 0.25f + r.nextFloat() * 0.7f;
            int c = Pal.a(r.nextInt(3) == 0 ? lit(bark, 0.3f) : dk(bark, 0.6f), 0.5f);
            g.rrect(x, y, 0.045f, len, 0.02f, c);
            if (y + len > 8f) g.rrect(x, y - 8f, 0.045f, len, 0.02f, c);
        }
        for (int i = 0; i < 3; i++) {
            float x = 0.7f + r.nextFloat() * 1.2f, y = 1f + i * 2.4f + r.nextFloat();
            g.ellipse(x, y, 0.22f, 0.3f, dk(bark, 0.6f));
            g.ellipse(x, y, 0.13f, 0.2f, dk(bark, 0.3f));
        }
        int mossC = Pal.mix(MOSS, mid, 0.35f);
        for (int i = 0; i < 9; i++) {
            float y = 0.6f + r.nextFloat() * 6.8f;
            g.ellipse(0.42f + r.nextFloat() * 0.5f, y, 0.3f + r.nextFloat() * 0.25f, 0.16f + r.nextFloat() * 0.15f, Pal.a(mossC, 0.75f));
        }
        for (int i = 0; i < 16; i++) {
            float t = i / 16f, x = 0.25f + 2.1f * (0.5f + 0.5f * (float) Math.sin(t * 6.283f)), y = t * 8f;
            float t2 = (i + 1) / 16f, x2 = 0.25f + 2.1f * (0.5f + 0.5f * (float) Math.sin(t2 * 6.283f));
            g.line(x, y, x2, t2 * 8f, 0.09f, dk(mossC, 0.35f));
            if (i % 2 == 0) leafAt(g, x, y, i * 50, 0.42f, 0.13f, lit(mossC, 0.2f), dk(mossC, 0.25f), dk(mossC, 0.45f));
        }
        end(g);

        int la = Pal.mix(Pal.mix(Pal.TEAL, Pal.CYAN, 0.45f), mid, 0.3f), lb = Pal.mix(Pal.mix(Pal.TEAL, Pal.BLUE, 0.4f), mid, 0.3f);
        begin(g, LEAF_A, 1.7f, 0.9f, s * 0.7f);
        g.translate(0.04f, 0.45f);
        leaf(g, 1.6f, 0.4f, lit(la, 0.3f), dk(la, 0.28f), dk(la, 0.5f));
        end(g);
        piv(LEAF_A, 0.04f, 0.45f);

        begin(g, LEAF_B, 1.8f, 0.9f, s * 0.7f);
        g.line(0.05f, 0.45f, 1.7f, 0.45f, 0.04f, dk(lb, 0.4f));
        for (int i = 0; i < 9; i++) {
            float x = 0.15f + i * 0.17f, len = 0.42f * (1f - i / 11f);
            leafAt(g, x, 0.45f, -62, len, 0.09f, lit(lb, 0.25f), dk(lb, 0.2f), dk(lb, 0.45f));
            leafAt(g, x, 0.45f, 62, len, 0.09f, lb, dk(lb, 0.35f), dk(lb, 0.45f));
        }
        end(g);
        piv(LEAF_B, 0.05f, 0.45f);

        int fg = Pal.mix(Pal.mix(Pal.INK, Pal.BLUE, 0.4f), mid, 0.12f);
        begin(g, LEAF_FG, 3.3f, 1.7f, s * 0.35f);
        g.translate(0.06f, 0.85f);
        leaf(g, 3.2f, 0.8f, Pal.mix(fg, pal, 0.18f), fg, Pal.mix(fg, pal, 0.3f));
        end(g);
        piv(LEAF_FG, 0.06f, 0.85f);

        begin(g, BUSH, 3.2f, 1.9f, s * 0.5f);
        for (int i = 0; i < 15; i++) {
            float a = -170 + i * 11.5f + r.nextFloat() * 8f, len = 0.9f + r.nextFloat() * 0.65f;
            int c = i % 3 == 0 ? lb : la;
            leafAt(g, 1.6f + (r.nextFloat() - 0.5f) * 0.5f, 1.75f, a, len, 0.2f + r.nextFloat() * 0.08f, lit(c, 0.22f), dk(c, 0.3f), dk(c, 0.5f));
        }
        for (int i = 0; i < 3; i++) {
            float fx = 0.9f + i * 0.7f, fy = 1.0f + r.nextFloat() * 0.4f;
            for (int p = 0; p < 5; p++) {
                double an = p * 1.2566;
                g.circle(fx + 0.07f * (float) Math.cos(an), fy + 0.07f * (float) Math.sin(an), 0.06f, Pal.mix(Pal.ORANGE, Pal.CREAM, 0.25f));
            }
            g.circle(fx, fy, 0.04f, Pal.CREAM);
        }
        end(g);

        begin(g, CANOPY, 6f, 3.2f, s * 0.45f);
        for (int i = 0; i < 16; i++) g.circle(1.2f + r.nextFloat() * 3.6f, 1f + r.nextFloat() * 1.0f, 0.5f + r.nextFloat() * 0.4f, dk(lb, 0.5f));
        for (int i = 0; i < 90; i++) {
            float cx = 0.8f + r.nextFloat() * 4.4f, cy = 0.6f + r.nextFloat() * 1.7f;
            int c = i % 4 == 0 ? la : i % 4 == 1 ? lb : Pal.mix(la, lb, 0.5f);
            float shade = 0.35f - 0.4f * (i / 90f);
            c = shade > 0 ? dk(c, shade) : lit(c, -shade);
            leafAt(g, cx, cy, 20 + r.nextFloat() * 140, 0.55f + r.nextFloat() * 0.45f, 0.13f + r.nextFloat() * 0.07f, lit(c, 0.18f), dk(c, 0.25f), dk(c, 0.45f));
        }
        for (int i = 0; i < 4; i++) {
            float fx = 1.3f + r.nextFloat() * 3.4f, fy = 0.9f + r.nextFloat() * 1.0f;
            for (int pp = 0; pp < 5; pp++) {
                double an = pp * 1.2566;
                g.circle(fx + 0.08f * (float) Math.cos(an), fy + 0.08f * (float) Math.sin(an), 0.065f, Pal.mix(Pal.ORANGE, Pal.CREAM, 0.2f));
            }
            g.circle(fx, fy, 0.045f, Pal.CREAM);
        }
        end(g);
    }

    // ----------------------------------------------------------------- world

    private void plat(Gfx g, int id, int kind, float ppu, int seed) {
        Random r = new Random(seed);
        begin(g, id, 1f, 1f, ppu);
        boolean left = kind == 0 || kind == 3, right = kind == 2 || kind == 3;
        float x0 = left ? 0.04f : -0.4f, x1 = right ? 0.96f : 1.4f;
        // shadow below the branch
        g.gradLinear(0, 0.42f, 0, 0.8f, Pal.a(Pal.INK, 0.4f), Pal.a(Pal.INK, 0f));
        g.rect(left ? 0.1f : 0, 0.42f, 1f - (left ? 0.1f : 0) - (right ? 0.1f : 0), 0.38f, 0);
        g.gradOff();
        // log
        g.rrect(x0 - 0.02f, 0.05f, x1 - x0 + 0.04f, 0.45f, 0.2f, OUT);
        g.gradLinear(0, 0.06f, 0, 0.48f, lit(WOOD, 0.42f), dk(WOOD, 0.32f));
        g.rrect(x0, 0.07f, x1 - x0, 0.41f, 0.19f, 0);
        g.gradOff();
        for (int i = 0; i < 5; i++) {
            float y = 0.2f + r.nextFloat() * 0.24f, x = r.nextFloat() * 0.8f;
            g.rrect(x, y, 0.15f + r.nextFloat() * 0.3f, 0.018f, 0.009f, Pal.a(dk(WOOD, 0.65f), 0.55f));
        }
        g.rrect(left ? 0.14f : 0f, 0.19f, 1f - (left ? 0.14f : 0) - (right ? 0.14f : 0), 0.03f, 0.015f, Pal.a(Pal.WHITE, 0.22f));
        if (kind == 1 && seed % 2 == 0) {
            g.ellipse(0.62f, 0.33f, 0.07f, 0.05f, dk(WOOD, 0.6f));
            g.ellipse(0.62f, 0.33f, 0.035f, 0.025f, dk(WOOD, 0.25f));
        }
        // cut end with growth rings
        if (left) rings(g, 0.13f);
        if (right) rings(g, 0.87f);
        // roots and a leaf hanging below
        if (kind == 1) {
            float rx = 0.2f + r.nextFloat() * 0.6f;
            g.line(rx, 0.46f, rx + 0.03f, 0.7f + r.nextFloat() * 0.15f, 0.025f, Pal.a(dk(WOOD, 0.4f), 0.8f));
            if (seed % 2 == 1) leafAt(g, rx + 0.03f, 0.72f, 70, 0.2f, 0.06f, lit(MOSS, 0.1f), dk(MOSS, 0.3f), dk(MOSS, 0.5f));
        }
        // moss carpet
        float m0 = left ? 0.07f : 0f, m1 = right ? 0.93f : 1f;
        for (int i = 0; i < 4; i++) {
            float dx = m0 + 0.1f + r.nextFloat() * (m1 - m0 - 0.2f);
            g.rrect(dx - 0.05f, 0.08f, 0.1f, 0.14f + r.nextFloat() * 0.14f, 0.05f, dk(MOSS, 0.3f));
        }
        g.rrect(m0 - (left ? 0 : 0.3f), 0.035f, m1 - m0 + (left ? 0 : 0.3f) + (right ? 0 : 0.3f), 0.16f, 0.07f, dk(MOSS, 0.42f));
        g.gradLinear(0, 0, 0, 0.16f, lit(MOSS, 0.6f), MOSS);
        g.rrect(m0 - (left ? 0 : 0.3f), 0f, m1 - m0 + (left ? 0 : 0.3f) + (right ? 0 : 0.3f), 0.15f, 0.07f, 0);
        g.gradOff();
        for (int i = 0; i < 7; i++) {
            float bx = m0 + 0.06f + i * (m1 - m0 - 0.12f) / 6f;
            g.circle(bx, 0.035f + r.nextFloat() * 0.02f, 0.05f + r.nextFloat() * 0.025f, lit(MOSS, 0.4f));
        }
        for (int i = 0; i < 5; i++) g.circle(m0 + 0.05f + r.nextFloat() * (m1 - m0 - 0.1f), 0.07f + r.nextFloat() * 0.05f, 0.012f, Pal.a(Pal.WHITE, 0.75f));
        if (kind == 1) {
            float fx = 0.3f + r.nextFloat() * 0.4f;
            g.line(fx, 0.04f, fx, -0.0f, 0.02f, dk(MOSS, 0.3f));
            for (int p = 0; p < 5; p++) {
                double an = p * 1.2566;
                g.circle(fx + 0.035f * (float) Math.cos(an), 0.035f + 0.035f * (float) Math.sin(an), 0.028f, Pal.CREAM);
            }
            g.circle(fx, 0.035f, 0.02f, Pal.ORANGE);
            if (seed % 2 == 0) { g.circle(fx + 0.25f, 0.05f, 0.03f, Pal.ORANGE); g.circle(fx + 0.25f, 0.05f, 0.013f, Pal.CREAM); }
        }
        end(g);
    }

    private void rings(Gfx g, float x) {
        g.ellipse(x, 0.275f, 0.105f, 0.19f, OUT);
        g.ellipse(x, 0.275f, 0.09f, 0.175f, lit(WOOD, 0.55f));
        g.ellipse(x, 0.275f, 0.06f, 0.12f, lit(WOOD, 0.3f));
        g.ellipse(x, 0.275f, 0.035f, 0.07f, lit(WOOD, 0.55f));
        g.ellipse(x, 0.275f, 0.012f, 0.025f, dk(WOOD, 0.3f));
    }

    private void roller(Gfx g, int id, float ppu, int shell) {
        begin(g, id, 1f, 1f, ppu);
        ball(g, 0.5f, 0.5f, 0.42f, lit(shell, 0.6f), dk(shell, 0.55f));
        // armour plates run from the tucked-in head to the far rim
        float hx = 0.16f, hy = 0.52f;
        for (int i = 0; i < 7; i++) {
            double a = Math.toRadians(-66 + i * 22);
            float ex = 0.5f + 0.4f * (float) Math.cos(a), ey = 0.5f + 0.4f * (float) Math.sin(a);
            g.line(hx, hy, ex, ey, 0.032f, Pal.a(dk(shell, 0.75f), 0.75f));
            g.line(hx + 0.01f, hy + 0.022f, ex - 0.01f, ey + 0.022f, 0.014f, Pal.a(lit(shell, 0.6f), 0.55f));
        }
        g.circle(hx + 0.03f, hy, 0.085f, dk(shell, 0.7f));
        g.circle(hx + 0.035f, hy - 0.02f, 0.03f, Pal.CREAM);
        g.circle(hx + 0.04f, hy - 0.02f, 0.014f, Pal.INK);
        g.line(hx, hy - 0.06f, hx - 0.06f, hy - 0.17f, 0.02f, dk(shell, 0.7f));
        g.line(hx + 0.03f, hy - 0.07f, hx + 0.0f, hy - 0.2f, 0.02f, dk(shell, 0.7f));
        g.ellipse(0.37f, 0.3f, 0.13f, 0.07f, Pal.a(Pal.WHITE, 0.42f));
        g.arc(0.5f, 0.5f, 0.38f, 20, 80, 0.03f, Pal.a(lit(shell, 0.5f), 0.5f));
        end(g);
    }

    private void buildWorld(Gfx g, int s) {
        plat(g, PLAT_L, 0, s, 3);
        plat(g, PLAT_M, 1, s, 4);
        plat(g, PLAT_M2, 1, s, 7);
        plat(g, PLAT_R, 2, s, 5);
        plat(g, PLAT_S, 3, s, 6);

        // bamboo ladder
        begin(g, LADDER, 1f, 1f, s);
        for (int k = 0; k < 2; k++) {
            float y = 0.22f + k * 0.5f;
            g.rrect(0.2f, y + 0.02f, 0.6f, 0.075f, 0.035f, Pal.a(Pal.INK, 0.35f));
            g.gradLinear(0, y - 0.02f, 0, y + 0.06f, lit(BAMBOO, 0.35f), dk(BAMBOO, 0.35f));
            g.rrect(0.2f, y - 0.02f, 0.6f, 0.075f, 0.035f, 0);
            g.gradOff();
        }
        for (int k = 0; k < 2; k++) {
            float x = 0.17f + k * 0.56f;
            g.rect(x - 0.012f, 0, 0.124f, 1f, OUT);
            g.gradLinear(x, 0, x + 0.1f, 0, lit(BAMBOO, 0.45f), dk(BAMBOO, 0.4f));
            g.rect(x, 0, 0.1f, 1f, 0);
            g.gradOff();
            g.rect(x, 0.48f, 0.1f, 0.03f, dk(BAMBOO, 0.55f));
            g.rect(x, 0.985f, 0.1f, 0.03f, dk(BAMBOO, 0.55f));
            for (int j = 0; j < 2; j++) {
                float y = 0.2f + j * 0.5f;
                g.rrect(x - 0.02f, y, 0.14f, 0.035f, 0.015f, Pal.mix(Pal.ORANGE, Pal.INK, 0.35f));
                g.rrect(x - 0.02f, y + 0.045f, 0.14f, 0.035f, 0.015f, Pal.mix(Pal.ORANGE, Pal.INK, 0.2f));
            }
        }
        end(g);

        roller(g, ROLL, s * 1.2f, SHELL);
        roller(g, ROLL_HOT, s * 1.2f, Pal.mix(Pal.ORANGE, Pal.TAUPE, 0.15f));

        // spiky fruit
        begin(g, FRUIT, 1.2f, 1.2f, s * 1.2f);
        for (int i = 0; i < 14; i++) {
            double a = i * Math.PI * 2 / 14;
            float cs = (float) Math.cos(a), sn = (float) Math.sin(a);
            q[0] = 0.6f + cs * 0.58f; q[1] = 0.6f + sn * 0.58f;
            q[2] = 0.6f + (float) Math.cos(a + 0.2) * 0.38f; q[3] = 0.6f + (float) Math.sin(a + 0.2) * 0.38f;
            q[4] = 0.6f + (float) Math.cos(a - 0.2) * 0.38f; q[5] = 0.6f + (float) Math.sin(a - 0.2) * 0.38f;
            g.poly(q, 3, sn < 0 ? lit(Pal.ORANGE, 0.35f) : dk(Pal.ORANGE, 0.35f));
        }
        ball(g, 0.6f, 0.6f, 0.42f, lit(Pal.ORANGE, 0.55f), dk(Pal.ORANGE, 0.45f));
        for (int i = 0; i < 9; i++) {
            double a = i * 2.4;
            float rr = 0.1f + 0.03f * i;
            g.circle(0.6f + rr * (float) Math.cos(a), 0.62f + rr * (float) Math.sin(a), 0.035f, Pal.a(dk(Pal.ORANGE, 0.5f), 0.55f));
            g.circle(0.59f + rr * (float) Math.cos(a), 0.61f + rr * (float) Math.sin(a), 0.016f, Pal.a(Pal.CREAM, 0.6f));
        }
        g.ellipse(0.46f, 0.42f, 0.12f, 0.07f, Pal.a(Pal.WHITE, 0.45f));
        end(g);

        // dew drop
        begin(g, DROP, 0.6f, 0.74f, s * 1.5f);
        q[0] = 0.3f; q[1] = 0.03f; q[2] = 0.49f; q[3] = 0.4f; q[4] = 0.11f; q[5] = 0.4f;
        g.poly(q, 3, dk(Pal.TEAL, 0.5f));
        g.circle(0.3f, 0.46f, 0.215f, dk(Pal.TEAL, 0.5f));
        g.gradRadial(0.26f, 0.5f, 0.3f, lit(Pal.CYAN, 0.75f), Pal.mix(Pal.TEAL, Pal.CYAN, 0.35f));
        q[0] = 0.3f; q[1] = 0.08f; q[2] = 0.46f; q[3] = 0.4f; q[4] = 0.14f; q[5] = 0.4f;
        g.poly(q, 3, 0);
        g.circle(0.3f, 0.46f, 0.19f, 0);
        g.gradOff();
        g.ellipse(0.23f, 0.4f, 0.045f, 0.075f, Pal.a(Pal.WHITE, 0.9f));
        g.circle(0.37f, 0.55f, 0.025f, Pal.a(Pal.WHITE, 0.6f));
        end(g);

        // hummingbird orchid
        begin(g, ORCHID, 1f, 1f, s * 1.3f);
        leafAt(g, 0.5f, 0.9f, -150, 0.4f, 0.1f, lit(MOSS, 0.1f), dk(MOSS, 0.35f), dk(MOSS, 0.55f));
        leafAt(g, 0.5f, 0.9f, -30, 0.4f, 0.1f, lit(MOSS, 0.1f), dk(MOSS, 0.35f), dk(MOSS, 0.55f));
        g.line(0.5f, 0.92f, 0.5f, 0.55f, 0.035f, dk(MOSS, 0.45f));
        for (int p = 0; p < 5; p++) {
            g.save();
            g.translate(0.5f, 0.46f);
            g.rotate(p * 72 - 90);
            g.ellipse(0.2f, 0, 0.2f, 0.115f, dk(Pal.ORANGE, 0.45f));
            g.gradLinear(0, 0, 0.38f, 0, Pal.CREAM, Pal.ORANGE);
            g.ellipse(0.2f, 0, 0.18f, 0.095f, 0);
            g.gradOff();
            g.line(0.06f, 0, 0.32f, 0, 0.012f, Pal.a(dk(Pal.ORANGE, 0.3f), 0.6f));
            g.restore();
        }
        g.circle(0.5f, 0.46f, 0.09f, Pal.CREAM);
        g.circle(0.5f, 0.46f, 0.045f, Pal.TEAL);
        end(g);

        mushroom(g, SHROOM_OFF, s, Pal.mix(Pal.SLATE, Pal.TEAL, 0.4f), Pal.mix(Pal.TAUPE, Pal.CREAM, 0.3f));
        mushroom(g, SHROOM_ON, s, Pal.CYAN, Pal.CREAM);

        // spitting flower
        begin(g, SPIT, 1.2f, 1f, s * 1.2f);
        leafAt(g, 0.6f, 0.96f, -165, 0.55f, 0.14f, lit(MOSS, 0.15f), dk(MOSS, 0.35f), dk(MOSS, 0.55f));
        leafAt(g, 0.6f, 0.96f, -15, 0.55f, 0.14f, lit(MOSS, 0.15f), dk(MOSS, 0.35f), dk(MOSS, 0.55f));
        g.ellipse(0.6f, 0.62f, 0.3f, 0.36f, OUT);
        g.gradRadial(0.5f, 0.5f, 0.5f, lit(Pal.ORANGE, 0.4f), dk(Pal.ORANGE, 0.45f));
        g.ellipse(0.6f, 0.62f, 0.27f, 0.33f, 0);
        g.gradOff();
        g.line(0.5f, 0.36f, 0.44f, 0.88f, 0.03f, Pal.a(dk(Pal.TEAL, 0.2f), 0.5f));
        g.line(0.7f, 0.36f, 0.76f, 0.88f, 0.03f, Pal.a(dk(Pal.TEAL, 0.2f), 0.5f));
        g.ellipse(0.6f, 0.3f, 0.19f, 0.09f, OUT);
        g.ellipse(0.6f, 0.3f, 0.16f, 0.065f, Pal.CREAM);
        g.ellipse(0.6f, 0.3f, 0.1f, 0.035f, dk(Pal.ORANGE, 0.7f));
        g.ellipse(0.5f, 0.5f, 0.07f, 0.11f, Pal.a(Pal.WHITE, 0.4f));
        end(g);

        // hollow log the rollers come out of
        begin(g, LOG, 2.2f, 1.5f, s);
        g.rrect(0.08f, 0.18f, 2.04f, 1.0f, 0.4f, OUT);
        g.gradLinear(0, 0.2f, 0, 1.2f, lit(WOOD, 0.25f), dk(WOOD, 0.55f));
        g.rrect(0.1f, 0.2f, 2.0f, 0.96f, 0.38f, 0);
        g.gradOff();
        Random r = new Random(9);
        for (int i = 0; i < 12; i++) g.rrect(0.2f + r.nextFloat() * 1.6f, 0.4f + r.nextFloat() * 0.6f, 0.2f + r.nextFloat() * 0.3f, 0.025f, 0.012f, Pal.a(dk(WOOD, 0.7f), 0.5f));
        g.ellipse(1.1f, 0.86f, 0.52f, 0.4f, OUT);
        g.ellipse(1.1f, 0.86f, 0.48f, 0.36f, lit(WOOD, 0.4f));
        g.gradRadial(1.1f, 0.95f, 0.5f, Pal.INK, dk(WOOD, 0.75f));
        g.ellipse(1.1f, 0.88f, 0.4f, 0.3f, 0);
        g.gradOff();
        g.rrect(0.1f, 0.12f, 2.0f, 0.22f, 0.1f, dk(MOSS, 0.4f));
        g.gradLinear(0, 0.08f, 0, 0.3f, lit(MOSS, 0.45f), MOSS);
        g.rrect(0.1f, 0.08f, 2.0f, 0.2f, 0.1f, 0);
        g.gradOff();
        for (int i = 0; i < 12; i++) g.circle(0.2f + i * 0.165f, 0.1f, 0.06f + r.nextFloat() * 0.03f, lit(MOSS, 0.4f));
        leafAt(g, 0.3f, 0.25f, -140, 0.5f, 0.13f, lit(MOSS, 0.2f), dk(MOSS, 0.3f), dk(MOSS, 0.5f));
        leafAt(g, 1.9f, 0.25f, -40, 0.5f, 0.13f, lit(MOSS, 0.2f), dk(MOSS, 0.3f), dk(MOSS, 0.5f));
        end(g);

        // petal and glowing heart of the goal blossom
        begin(g, PETAL, 0.6f, 1.2f, s * 1.2f);
        q[0] = 0.3f; q[1] = 1.18f; q[2] = 0.08f; q[3] = 0.8f; q[4] = 0.05f; q[5] = 0.45f; q[6] = 0.3f; q[7] = 0.02f;
        q[8] = 0.55f; q[9] = 0.45f; q[10] = 0.52f; q[11] = 0.8f;
        g.poly(q, 6, dk(Pal.ORANGE, 0.5f));
        q[0] = 0.3f; q[1] = 1.14f; q[2] = 0.11f; q[3] = 0.8f; q[4] = 0.09f; q[5] = 0.46f; q[6] = 0.3f; q[7] = 0.08f;
        q[8] = 0.51f; q[9] = 0.46f; q[10] = 0.49f; q[11] = 0.8f;
        g.gradLinear(0, 0.05f, 0, 1.15f, Pal.CREAM, Pal.ORANGE);
        g.poly(q, 6, 0);
        g.gradOff();
        g.line(0.3f, 1.05f, 0.3f, 0.3f, 0.02f, Pal.a(dk(Pal.ORANGE, 0.3f), 0.6f));
        g.ellipse(0.22f, 0.45f, 0.05f, 0.16f, Pal.a(Pal.WHITE, 0.35f));
        end(g);
        piv(PETAL, 0.3f, 1.14f);

        begin(g, CORE, 1f, 1f, s);
        g.gradRadial(0.5f, 0.5f, 0.48f, Pal.WHITE, Pal.a(Pal.ORANGE, 0.9f));
        g.circle(0.5f, 0.5f, 0.46f, 0);
        g.gradOff();
        for (int i = 0; i < 16; i++) {
            double a = i * 2.4;
            float rr = 0.06f + 0.022f * i;
            g.circle(0.5f + rr * (float) Math.cos(a), 0.5f + rr * (float) Math.sin(a), 0.028f, Pal.a(dk(Pal.ORANGE, 0.35f), 0.7f));
        }
        end(g);

        // rope lift
        begin(g, LIFT, 2f, 0.6f, s);
        g.rrect(0.03f, 0.03f, 1.94f, 0.4f, 0.09f, OUT);
        for (int i = 0; i < 4; i++) {
            float x = 0.05f + i * 0.475f;
            g.gradLinear(0, 0.05f, 0, 0.42f, lit(WOOD, 0.4f - i % 2 * 0.1f), dk(WOOD, 0.4f));
            g.rrect(x, 0.05f, 0.45f, 0.36f, 0.06f, 0);
            g.gradOff();
            g.circle(x + 0.08f, 0.2f, 0.022f, dk(WOOD, 0.7f));
            g.circle(x + 0.37f, 0.2f, 0.022f, dk(WOOD, 0.7f));
        }
        g.rect(0.05f, 0.05f, 1.9f, 0.05f, Pal.a(Pal.WHITE, 0.3f));
        g.rrect(0.05f, 0.3f, 1.9f, 0.07f, 0.03f, Pal.ORANGE);
        g.circle(0.2f, 0.09f, 0.09f, OUT); g.circle(0.2f, 0.09f, 0.07f, BAMBOO);
        g.circle(1.8f, 0.09f, 0.09f, OUT); g.circle(1.8f, 0.09f, 0.07f, BAMBOO);
        end(g);

        // bouncy mushroom: cap and stem are separate so the cap can spring
        begin(g, CAP, 1.3f, 0.7f, s * 1.2f);
        dome(g, 0.65f, 0.6f, 0.63f, 0.53f, OUT);
        g.gradRadial(0.45f, 0.2f, 0.8f, lit(Pal.ORANGE, 0.45f), dk(Pal.ORANGE, 0.4f));
        dome(g, 0.65f, 0.6f, 0.6f, 0.5f, 0);
        g.gradOff();
        g.ellipse(0.65f, 0.6f, 0.62f, 0.09f, OUT);
        g.ellipse(0.65f, 0.595f, 0.59f, 0.07f, lit(Pal.CREAM, 0.2f));
        g.ellipse(0.4f, 0.3f, 0.11f, 0.08f, Pal.CREAM);
        g.ellipse(0.75f, 0.22f, 0.09f, 0.06f, Pal.CREAM);
        g.ellipse(0.98f, 0.38f, 0.07f, 0.05f, Pal.CREAM);
        g.ellipse(0.2f, 0.44f, 0.05f, 0.035f, Pal.CREAM);
        g.ellipse(0.5f, 0.17f, 0.16f, 0.05f, Pal.a(Pal.WHITE, 0.4f));
        end(g);
        piv(CAP, 0.65f, 0.62f);

        begin(g, STEM, 0.6f, 0.5f, s * 1.2f);
        g.rrect(0.1f, 0f, 0.4f, 0.5f, 0.14f, OUT);
        g.gradLinear(0.12f, 0, 0.48f, 0, lit(Pal.CREAM, 0.3f), Pal.mix(Pal.CREAM, Pal.TAUPE, 0.45f));
        g.rrect(0.125f, 0f, 0.35f, 0.48f, 0.12f, 0);
        g.gradOff();
        end(g);
        piv(STEM, 0.3f, 0.48f);

        // horn beetle, facing right, feet on the bottom edge
        begin(g, BEETLE, 1.1f, 0.7f, s * 1.3f);
        g.circle(0.8f, 0.44f, 0.15f, OUT);
        g.circle(0.8f, 0.44f, 0.13f, dk(Pal.BLUE, 0.55f));
        q[0] = 0.84f; q[1] = 0.4f; q[2] = 0.98f; q[3] = 0.3f; q[4] = 1.06f; q[5] = 0.08f; q[6] = 1.0f; q[7] = 0.1f;
        q[8] = 0.93f; q[9] = 0.24f; q[10] = 0.8f; q[11] = 0.3f;
        g.poly(q, 6, OUT);
        q[0] = 0.85f; q[1] = 0.38f; q[2] = 0.97f; q[3] = 0.28f; q[4] = 1.04f; q[5] = 0.11f; q[6] = 1.01f; q[7] = 0.12f;
        q[8] = 0.93f; q[9] = 0.26f; q[10] = 0.82f; q[11] = 0.32f;
        g.poly(q, 6, Pal.mix(Pal.TAUPE, Pal.CREAM, 0.4f));
        dome(g, 0.44f, 0.58f, 0.41f, 0.46f, OUT);
        g.gradRadial(0.34f, 0.2f, 0.6f, lit(Pal.CYAN, 0.35f), dk(Pal.BLUE, 0.35f));
        dome(g, 0.44f, 0.58f, 0.38f, 0.43f, 0);
        g.gradOff();
        g.line(0.42f, 0.14f, 0.5f, 0.6f, 0.02f, Pal.a(Pal.INK, 0.45f));
        g.ellipse(0.3f, 0.25f, 0.14f, 0.06f, Pal.a(Pal.WHITE, 0.5f));
        g.ellipse(0.58f, 0.3f, 0.06f, 0.03f, Pal.a(Pal.WHITE, 0.3f));
        g.rrect(0.04f, 0.52f, 0.8f, 0.1f, 0.05f, dk(Pal.BLUE, 0.65f));
        g.circle(0.86f, 0.42f, 0.04f, Pal.ORANGE);
        g.circle(0.87f, 0.41f, 0.015f, Pal.CREAM);
        end(g);
        piv(BEETLE, 0.48f, 0.7f);

        begin(g, SHAFT, 64, 256, 1);
        g.gradLinear(0, 0, 0, 256, Pal.a(Pal.CREAM, 0.5f), Pal.a(Pal.CREAM, 0f));
        q[0] = 22; q[1] = 0; q[2] = 42; q[3] = 0; q[4] = 64; q[5] = 256; q[6] = 0; q[7] = 256;
        g.poly(q, 4, 0);
        end(g);

        begin(g, VIGN, 128, 128, 1);
        g.gradRadial(64, 64, 94, Pal.a(Pal.INK, 0f), Pal.a(Pal.INK, 0.6f));
        g.rect(0, 0, 128, 128, 0);
        end(g);
    }

    private void mushroom(Gfx g, int id, int s, int cap, int spots) {
        begin(g, id, 1f, 1.2f, s * 1.3f);
        g.rrect(0.37f, 0.5f, 0.26f, 0.7f, 0.1f, OUT);
        g.gradLinear(0.39f, 0, 0.61f, 0, lit(Pal.CREAM, 0.2f), Pal.mix(Pal.CREAM, Pal.TAUPE, 0.5f));
        g.rrect(0.39f, 0.5f, 0.22f, 0.68f, 0.09f, 0);
        g.gradOff();
        dome(g, 0.5f, 0.62f, 0.45f, 0.5f, OUT);
        g.gradRadial(0.38f, 0.28f, 0.6f, lit(cap, 0.45f), dk(cap, 0.35f));
        dome(g, 0.5f, 0.62f, 0.42f, 0.47f, 0);
        g.gradOff();
        g.ellipse(0.5f, 0.62f, 0.44f, 0.085f, OUT);
        g.ellipse(0.5f, 0.615f, 0.41f, 0.065f, Pal.mix(Pal.CREAM, Pal.TAUPE, 0.3f));
        g.ellipse(0.34f, 0.32f, 0.09f, 0.06f, spots);
        g.ellipse(0.6f, 0.26f, 0.07f, 0.05f, spots);
        g.ellipse(0.72f, 0.42f, 0.05f, 0.035f, spots);
        g.ellipse(0.42f, 0.22f, 0.1f, 0.035f, Pal.a(Pal.WHITE, 0.4f));
        end(g);
        piv(id, 0.5f, 1.18f);
    }

    // ------------------------------------------------------------------ Nuri

    /** Body parts of Nuri the coati, facing right. Assembled and animated in Draw. */
    private void buildNuri(Gfx g, float ppu) {
        int cream = Pal.CREAM, furL = lit(FUR, 0.35f), furS = dk(FUR, 0.3f);

        begin(g, HEAD, 0.86f, 0.64f, ppu);
        // ears
        g.circle(0.2f, 0.12f, 0.095f, OUT); g.circle(0.2f, 0.12f, 0.075f, FUR_D); g.circle(0.21f, 0.13f, 0.04f, Pal.mix(cream, FUR, 0.4f));
        // long, slightly upturned snout
        q[0] = 0.4f; q[1] = 0.2f; q[2] = 0.66f; q[3] = 0.27f; q[4] = 0.8f; q[5] = 0.3f; q[6] = 0.83f; q[7] = 0.38f;
        q[8] = 0.78f; q[9] = 0.45f; q[10] = 0.6f; q[11] = 0.5f; q[12] = 0.4f; q[13] = 0.52f;
        g.poly(q, 7, OUT);
        // skull
        ball(g, 0.32f, 0.32f, 0.215f, furL, furS);
        q[0] = 0.42f; q[1] = 0.225f; q[2] = 0.66f; q[3] = 0.295f; q[4] = 0.79f; q[5] = 0.325f; q[6] = 0.805f; q[7] = 0.38f;
        q[8] = 0.77f; q[9] = 0.43f; q[10] = 0.6f; q[11] = 0.475f; q[12] = 0.42f; q[13] = 0.5f;
        g.gradLinear(0, 0.22f, 0, 0.5f, FUR_D, Pal.mix(FUR_D, cream, 0.35f));
        g.poly(q, 7, 0);
        g.gradOff();
        q[0] = 0.44f; q[1] = 0.4f; q[2] = 0.78f; q[3] = 0.405f; q[4] = 0.765f; q[5] = 0.435f; q[6] = 0.6f; q[7] = 0.475f; q[8] = 0.42f; q[9] = 0.5f;
        g.poly(q, 5, cream);
        g.ellipse(0.36f, 0.45f, 0.14f, 0.085f, cream);
        // nose
        g.circle(0.795f, 0.345f, 0.052f, Pal.INK);
        g.circle(0.785f, 0.33f, 0.016f, Pal.a(Pal.WHITE, 0.8f));
        g.line(0.62f, 0.455f, 0.74f, 0.44f, 0.014f, Pal.a(Pal.INK, 0.75f));
        // mask, eye and the white brow spots
        g.ellipse(0.42f, 0.29f, 0.115f, 0.085f, FUR_D);
        g.ellipse(0.42f, 0.195f, 0.05f, 0.022f, cream);
        g.ellipse(0.5f, 0.345f, 0.04f, 0.02f, cream);
        g.circle(0.43f, 0.29f, 0.058f, Pal.INK);
        g.circle(0.435f, 0.29f, 0.04f, Pal.mix(Pal.ORANGE, Pal.INK, 0.65f));
        g.circle(0.45f, 0.272f, 0.02f, Pal.WHITE);
        g.circle(0.418f, 0.305f, 0.009f, Pal.a(Pal.WHITE, 0.7f));
        // front ear over the skull
        g.circle(0.33f, 0.1f, 0.095f, OUT); g.circle(0.33f, 0.1f, 0.075f, FUR); g.circle(0.34f, 0.115f, 0.042f, Pal.mix(cream, FUR, 0.3f));
        g.ellipse(0.24f, 0.2f, 0.08f, 0.04f, Pal.a(Pal.WHITE, 0.28f));
        end(g);
        piv(HEAD, 0.3f, 0.54f);

        begin(g, TORSO, 0.5f, 0.52f, ppu);
        g.ellipse(0.25f, 0.26f, 0.2f, 0.24f, OUT);
        g.gradRadial(0.2f, 0.16f, 0.36f, furL, furS);
        g.ellipse(0.25f, 0.26f, 0.18f, 0.22f, 0);
        g.gradOff();
        g.ellipse(0.32f, 0.3f, 0.095f, 0.16f, Pal.a(cream, 0.95f));
        g.ellipse(0.31f, 0.13f, 0.1f, 0.06f, cream);
        for (int i = 0; i < 4; i++) g.line(0.12f + i * 0.02f, 0.2f + i * 0.07f, 0.09f + i * 0.02f, 0.25f + i * 0.07f, 0.014f, Pal.a(furS, 0.8f));
        end(g);
        piv(TORSO, 0.25f, 0.44f);

        begin(g, ARM_U, 0.2f, 0.28f, ppu);
        g.rrect(0.03f, 0.0f, 0.14f, 0.27f, 0.07f, OUT);
        g.gradLinear(0.04f, 0, 0.16f, 0, furL, furS);
        g.rrect(0.045f, 0.012f, 0.11f, 0.245f, 0.055f, 0);
        g.gradOff();
        end(g);
        piv(ARM_U, 0.1f, 0.05f);

        begin(g, ARM_L, 0.2f, 0.3f, ppu);
        g.rrect(0.035f, 0.0f, 0.13f, 0.26f, 0.065f, OUT);
        g.gradLinear(0.04f, 0, 0.16f, 0, Pal.mix(FUR_D, FUR, 0.25f), FUR_D);
        g.rrect(0.05f, 0.01f, 0.1f, 0.24f, 0.05f, 0);
        g.gradOff();
        g.circle(0.1f, 0.235f, 0.065f, OUT);
        g.circle(0.1f, 0.235f, 0.05f, FUR_D);
        for (int i = 0; i < 3; i++) g.circle(0.065f + i * 0.035f, 0.275f, 0.014f, cream);
        end(g);
        piv(ARM_L, 0.1f, 0.04f);

        begin(g, LEG_U, 0.24f, 0.3f, ppu);
        g.ellipse(0.12f, 0.14f, 0.1f, 0.14f, OUT);
        g.gradRadial(0.09f, 0.08f, 0.22f, furL, furS);
        g.ellipse(0.12f, 0.14f, 0.083f, 0.123f, 0);
        g.gradOff();
        end(g);
        piv(LEG_U, 0.12f, 0.06f);

        begin(g, LEG_L, 0.36f, 0.3f, ppu);
        g.rrect(0.03f, 0.0f, 0.13f, 0.24f, 0.06f, OUT);
        g.rrect(0.045f, 0.01f, 0.1f, 0.22f, 0.05f, FUR_D);
        g.rrect(0.03f, 0.17f, 0.3f, 0.115f, 0.055f, OUT);
        g.gradLinear(0, 0.18f, 0, 0.28f, Pal.mix(FUR_D, FUR, 0.3f), dk(FUR_D, 0.3f));
        g.rrect(0.045f, 0.182f, 0.27f, 0.09f, 0.045f, 0);
        g.gradOff();
        for (int i = 0; i < 3; i++) g.circle(0.25f + i * 0.028f, 0.262f, 0.012f, cream);
        end(g);
        piv(LEG_L, 0.095f, 0.03f);
    }
}
