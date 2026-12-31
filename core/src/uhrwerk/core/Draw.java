package uhrwerk.core;

/**
 * Composes one frame from the sprites in Art: sky, distant mountains and river, far jungle, light shafts,
 * mighty trunks, hanging vines, the playfield with its river reflection, foreground leaves and fireflies.
 * The caller scales the canvas to world units; this class handles camera and parallax.
 */
final class Draw {
    private Draw() {}

    private static float baseA = 1f;
    private static final float K = 0.96f; // size of Nuri's rig

    private static void al(Gfx g, float a) { g.alpha(a * baseA); }
    private static float fm(float a, float b) { float m = a % b; return m < 0 ? m + b : m; }
    private static float hash(int k) { float s = (float) Math.sin(k * 12.9898 + 4.1) * 43758.547f; return s - (float) Math.floor(s); }

    static void world(Gfx g, Art art, World w, float camX, float camY, float vw, float vh, boolean showPlayer) {
        Level lv = w.lv;
        float t = w.time;
        baseA = 1f;
        g.alpha(1f);
        float depth = Math.max(0f, (lv.rows - vh) - camY);

        // sky, far mountains with their river, far jungle
        g.sprite(Art.SKY, 0, 0, vw, vh);
        // sun or moon, kept round whatever the screen shape
        int li = lv.index % 6;
        if (li == 0 || li == 5) {
            float sx = li == 0 ? vw * 0.27f : vw * 0.55f, sy = vh * (li == 0 ? 0.52f : 0.43f) + depth * 0.03f, sr = li == 0 ? 0.8f : 1f;
            g.glow(sx, sy, sr * 4f, Pal.a(Pal.CREAM, 0.55f));
            g.circle(sx, sy, sr, li == 0 ? Pal.mix(Pal.CREAM, Pal.YELLOW, 0.4f) : Pal.WHITE);
        } else if (li <= 3) {
            float mx = li == 2 ? vw * 0.28f : vw * 0.73f, my = vh * (0.11f + li * 0.025f), mr = 0.62f;
            g.glow(mx, my, mr * 3.2f, Pal.a(Pal.CREAM, 0.4f));
            g.circle(mx, my, mr, Pal.CREAM);
            g.circle(mx - 0.2f, my - 0.12f, 0.12f, Pal.a(Pal.STONE, 0.3f));
            g.circle(mx + 0.18f, my + 0.2f, 0.16f, Pal.a(Pal.STONE, 0.25f));
            g.circle(mx + 0.22f, my - 0.24f, 0.07f, Pal.a(Pal.STONE, 0.25f));
        }
        // far mountains with their river, far jungle
        float rw = 17f, rh = 5.3f, ry = vh * 0.5f + depth * 0.05f;
        for (float x = -fm(camX * 0.05f, rw); x < vw; x += rw) g.sprite(Art.RIDGE, x, ry, rw + 0.03f, rh);
        float fw = 19f, fh = 9.5f, fy = vh * 0.47f + depth * 0.13f;
        for (float x = -fm(camX * 0.13f, fw); x < vw; x += fw) g.sprite(Art.FAR, x, fy, fw + 0.03f, fh);
        if (fy + fh < vh) g.rect(0, fy + fh - 0.05f, vw, vh - fy - fh + 0.1f, art.farDark);

        // light falling through the canopy
        for (int k = 0; k < 4; k++) {
            float x = fm(k * 5.3f + 2f - camX * 0.3f, vw + 8f) - 4f;
            al(g, 0.55f + 0.2f * (float) Math.sin(t * 0.5f + k * 1.9f));
            g.save();
            g.translate(x, -0.6f);
            g.rotate(16f);
            g.sprite(Art.SHAFT, -1.3f, 0, 2.6f + k * 0.5f, vh * 1.15f);
            g.restore();
        }
        al(g, 1f);

        // trunks of the giant trees, half-way back
        float p = 0.55f;
        int k0 = (int) Math.floor((camX * p - 4f) / 7.5f), k1 = (int) Math.ceil((camX * p + vw) / 7.5f);
        for (int k = k0; k <= k1; k++) {
            float sx = k * 7.5f + 1.2f + hash(k) * 2.4f - camX * p;
            if ((lv.index == 2 || lv.index == 3) && fm(k, 3) == 1) waterfall(g, sx + 4.2f, vw, vh, t, k);
            for (float y = -fm(camY * p, 8f); y < vh; y += 8f) art.draw(g, Art.TRUNK, sx, y - 0.01f);
            int j0 = (int) Math.floor((camY * p - 4f) / 6.5f), j1 = (int) Math.ceil((camY * p + vh) / 6.5f);
            for (int j = j0; j <= j1; j++) {
                float h1 = hash(k * 17 + j * 5);
                float sy = j * 6.5f + h1 * 2.5f - camY * p;
                float sway = 0.05f * (float) Math.sin(t * 0.7f + k + j);
                if (h1 > 0.3f) g.sprite(Art.CANOPY, sx - 2.2f + sway + (h1 - 0.5f) * 2f, sy, 6f, 3.2f);
                else g.sprite(Art.BUSH, sx - 0.4f + sway, sy + 0.4f, 3.2f, 1.9f);
            }
        }

        // loose vines a little behind the playfield
        float pn = 0.8f;
        int vineCol = Art.dk(Pal.mix(Art.MOSS, art.amb, 0.4f), 0.35f);
        k0 = (int) Math.floor((camX * pn - 2f) / 4.6f);
        k1 = (int) Math.ceil((camX * pn + vw) / 4.6f);
        for (int k = k0; k <= k1; k++) {
            float sx = k * 4.6f + hash(k * 3 + 1) * 3f - camX * pn;
            float len = 3f + hash(k * 7 + 2) * 5f;
            float top = fm(hash(k * 5) * 20f - camY * pn, vh + 14f) - 9f;
            float px = sx, py = top;
            for (int sgm = 1; sgm <= 7; sgm++) {
                float f = sgm / 7f;
                float nx = sx + (float) Math.sin(t * 0.8f + k * 1.3f + f * 2f) * 0.22f * f, ny = top + len * f;
                g.line(px, py, nx, ny, 0.07f, vineCol);
                if ((sgm & 1) == 0) {
                    g.save();
                    g.translate(nx, ny);
                    g.rotate(sgm % 4 == 0 ? 35f : 145f);
                    g.scale(0.34f, 0.34f);
                    art.pivot(g, Art.LEAF_A);
                    g.restore();
                }
                px = nx; py = ny;
            }
        }

        // playfield
        float river = w.riverY();
        int r0 = Math.max(0, (int) Math.floor(camY) - 2), r1 = Math.min(lv.rows - 1, (int) Math.ceil(camY + vh) + 1);
        g.save();
        g.translate(-camX, -camY);
        boolean riverSeen = camY + vh > river - 0.2f;
        if (riverSeen) {
            g.vgrad(camX, river, vw, 4.5f, Pal.mix(art.pale, Pal.WATER, 0.5f), Art.dk(Pal.NIGHT, 0.45f));
            al(g, 0.5f);
            g.sprite(Art.SKY, camX, river, vw, 3.6f);
            al(g, 1f);
            // everything above, mirrored and squashed into the water
            g.save();
            g.clipRect(camX, river, vw, 4.5f);
            g.translate(0, river);
            g.scale(1f, -0.62f);
            g.translate(0, -river);
            baseA = 0.55f;
            g.alpha(baseA);
            layer(g, art, w, Math.max(0, (int) river - 7), (int) river, showPlayer, true);
            baseA = 1f;
            g.alpha(1f);
            g.restore();
            g.vgrad(camX, river, vw, 4.5f, Pal.a(Art.dk(Pal.NIGHT, 0.3f), 0.05f), Pal.a(Art.dk(Pal.NIGHT, 0.6f), 0.9f));
        }
        layer(g, art, w, r0, r1, showPlayer, false);
        if (riverSeen) {
            g.rect(camX, river - 0.01f, vw, 0.1f, Pal.a(Art.lit(Pal.SKY, 0.5f), 0.4f));
            g.rect(camX, river - 0.01f, vw, 0.025f, Pal.a(Pal.WHITE, 0.55f));
            for (int k = 0; k < 9; k++) {
                float y = river + 0.2f + k * 0.3f;
                float x = camX + fm(k * 3.7f + t * (0.35f + 0.09f * k), vw + 5f) - 2.5f;
                g.rrect(x, y, 1.1f + 0.3f * k, 0.03f, 0.015f, Pal.a(Pal.WHITE, 0.16f));
                g.rrect(camX + fm(x - camX + vw * 0.55f, vw + 5f) - 2.5f, y + 0.12f, 0.8f + 0.2f * k, 0.025f, 0.012f, Pal.a(Pal.WHITE, 0.1f));
            }
            for (int i = 0; i < World.MAXRING; i++) {
                if (w.ringL[i] <= 0) continue;
                float life = w.ringL[i];
                g.save();
                g.translate(w.ringX[i], river + 0.05f);
                g.scale(1f, 0.28f);
                g.ring(0, 0, 0.2f + (1f - life) * 0.9f, 0.05f, Pal.a(Pal.WHITE, 0.6f * life));
                g.ring(0, 0, 0.1f + (1f - life) * 0.55f, 0.04f, Pal.a(Pal.WHITE, 0.4f * life));
                g.restore();
            }
        }
        particles(g, w);
        g.restore();

        // big leaves in front of everything
        float pf = 1.35f;
        k0 = (int) Math.floor((camX * pf - 4f) / 15f);
        k1 = (int) Math.ceil((camX * pf + vw + 4f) / 15f);
        int j0 = (int) Math.floor((camY * pf - 4f) / 9f), j1 = (int) Math.ceil((camY * pf + vh + 4f) / 9f);
        for (int k = k0; k <= k1; k++) {
            for (int j = j0; j <= j1; j++) {
                float h1 = hash(k * 13 + j * 29), h2 = hash(k * 7 + j * 3 + 5);
                float sx = k * 15f + h1 * 6f - camX * pf, sy = j * 9f + h2 * 5f - camY * pf;
                // keep the middle of the screen clear
                float edge = (Math.abs(sx - vw / 2f) / (vw / 2f) - 0.5f) / 0.25f;
                if (edge <= 0f) continue;
                al(g, Math.min(1f, edge));
                for (int n = 0; n < 2; n++) {
                    g.save();
                    g.translate(sx + n * 0.5f, sy);
                    g.rotate(60f + n * 55f + h1 * 40f + 5f * (float) Math.sin(t * 0.9f + k + n));
                    g.scale(0.62f, 0.62f);
                    art.pivot(g, Art.LEAF_FG);
                    g.restore();
                }
            }
        }

        al(g, 1f);

        // butterflies
        for (int i = 0; i < 6; i++) {
            float bx = fm(hash(i + 90) * 60f + t * (0.5f + hash(i + 7) * 0.5f) + (float) Math.sin(t * 0.9f + i * 2f) * 0.8f - camX * 0.9f, vw + 3f) - 1.5f;
            float by = fm(hash(i + 120) * 40f + (float) Math.sin(t * 1.3f + i * 1.1f) * 0.9f - camY * 0.9f, vh + 3f) - 1.5f;
            float flap = Math.abs((float) Math.sin(t * 9f + i * 1.3f));
            int c = i % 3 == 0 ? Pal.YELLOW : i % 3 == 1 ? 0xFF3D8BFF : Pal.PINK;
            g.save();
            g.translate(bx, by);
            g.rotate(-12f);
            g.ellipse(-0.09f * flap - 0.02f, -0.05f, 0.1f * flap + 0.02f, 0.11f, c);
            g.ellipse(0.09f * flap + 0.02f, -0.05f, 0.1f * flap + 0.02f, 0.11f, c);
            g.ellipse(-0.06f * flap - 0.015f, 0.07f, 0.07f * flap + 0.015f, 0.07f, Art.dk(c, 0.2f));
            g.ellipse(0.06f * flap + 0.015f, 0.07f, 0.07f * flap + 0.015f, 0.07f, Art.dk(c, 0.2f));
            g.line(0, -0.1f, 0, 0.1f, 0.03f, Pal.INK);
            g.restore();
        }

        // fireflies
        for (int i = 0; i < 26; i++) {
            float x = fm(hash(i) * 40f + (float) Math.sin(t * 0.3f + i) * 1.5f - camX * 1.1f, vw + 2f) - 1f;
            float y = fm(hash(i + 50) * 30f + (float) Math.cos(t * 0.25f + i * 2f) * 1.2f - camY * 1.1f, vh + 2f) - 1f;
            float a = 0.25f + 0.75f * Math.max(0f, (float) Math.sin(t * 2f + i * 1.7f));
            g.glow(x, y, 0.3f, Pal.a(i % 3 == 0 ? Pal.YELLOW : 0xFFD8FF8A, 0.6f * a));
            g.circle(x, y, 0.035f, Pal.a(Pal.WHITE, a));
        }
        g.sprite(Art.VIGN, -vw * 0.12f, -vh * 0.12f, vw * 1.24f, vh * 1.24f);
    }

    private static void waterfall(Gfx g, float x, float vw, float vh, float t, int k) {
        if (x < -3f || x > vw + 1f) return;
        g.vgrad(x, 0, 1.7f, vh, Pal.a(Pal.WHITE, 0.5f), Pal.a(Pal.SKY, 0.32f));
        g.rect(x + 0.1f, 0, 0.3f, vh, Pal.a(Pal.WHITE, 0.25f));
        for (int i = 0; i < 12; i++) {
            float y = fm(i * 1.9f + t * (8f + hash(i + k) * 4f), vh + 2f) - 1.5f;
            g.rrect(x + 0.1f + hash(i * 3 + k) * 1.4f, y, 0.06f, 1f + hash(i) * 0.8f, 0.03f, Pal.a(Pal.WHITE, 0.55f));
        }
        g.glow(x + 0.85f, vh, 3.2f, Pal.a(Pal.WHITE, 0.3f));
    }

    // ------------------------------------------------------------ playfield

    private static void layer(Gfx g, Art art, World w, int r0, int r1, boolean showPlayer, boolean mirror) {
        Level lv = w.lv;
        float t = w.time;
        spawners(g, art, w);
        goal(g, art, w);
        for (int r = r0; r <= r1; r++) {
            for (int c = 0; c < lv.w; c++) {
                if (!lv.ladder(c, r)) continue;
                if (lv.ladderTop(c, r)) g.sprite(Art.LADDER, c, r - 0.5f, 1f, 1f);
                else art.draw(g, Art.LADDER, c, r);
            }
        }
        for (int r = r0; r <= r1; r++) {
            if (r == lv.rows - 1) continue; // the lowest floor is the riverbed
            for (int c = 0; c < lv.w; c++) {
                if (!lv.plat(c, r)) continue;
                boolean l = !lv.plat(c - 1, r), rt = !lv.plat(c + 1, r);
                int id = l && rt ? Art.PLAT_S : l ? Art.PLAT_L : rt ? Art.PLAT_R : ((c * 7 + r * 3) & 1) == 0 ? Art.PLAT_M : Art.PLAT_M2;
                art.draw(g, id, c, r - 0.035f);
            }
        }
        // rope lifts
        for (int i = 0; i < w.liftY.length; i++) {
            float[] l = lv.lifts.get(i);
            float x = l[0], y = w.liftY[i];
            int rope = Art.dk(Art.BAMBOO, 0.3f);
            g.line(x + 0.2f, l[1] - 2.6f, x + 0.2f, y + 0.05f, 0.05f, rope);
            g.line(x + 1.8f, l[1] - 2.6f, x + 1.8f, y + 0.05f, 0.05f, rope);
            for (float yy = l[1] - 2.4f + fm(y * 1.5f, 0.3f); yy < y; yy += 0.3f) {
                g.circle(x + 0.2f, yy, 0.035f, Art.lit(Art.BAMBOO, 0.2f));
                g.circle(x + 1.8f, yy, 0.035f, Art.lit(Art.BAMBOO, 0.2f));
            }
            art.draw(g, Art.LIFT, x, y - 0.05f);
        }
        // bouncy mushrooms
        for (int i = 0; i < w.sprT.length; i++) {
            float[] s = lv.springs.get(i);
            float k = w.sprT[i] > 0 ? (float) Math.sin((0.6f - w.sprT[i]) * 22f) * w.sprT[i] / 0.6f : 0.04f * (float) Math.sin(t * 2f + i);
            g.save();
            g.translate(s[0], s[1]);
            g.ellipse(0, 0.02f, 0.5f, 0.07f, Pal.a(Pal.INK, 0.25f * baseA));
            g.save();
            g.scale(1f, 1f + k * 0.5f);
            art.pivot(g, Art.STEM);
            g.restore();
            g.translate(0, -0.4f - k * 0.22f);
            g.scale(1f - k * 0.12f, 1f + k * 0.25f);
            art.pivot(g, Art.CAP);
            g.restore();
        }
        // glow mushrooms (checkpoints)
        for (int i = 0; i < w.checkLit.length; i++) {
            float[] c = lv.checks.get(i);
            boolean lit = w.checkLit[i];
            if (lit) g.glow(c[0], c[1] - 0.8f, 2.1f + 0.12f * (float) Math.sin(t * 6f), Pal.a(Pal.GLOW, 0.5f));
            g.save();
            g.translate(c[0], c[1]);
            art.pivot(g, lit ? Art.SHROOM_ON : Art.SHROOM_OFF);
            g.restore();
            if (lit) g.glow(c[0], c[1] - 0.75f, 0.8f, Pal.a(Pal.WHITE, 0.4f));
        }
        // spitting flowers
        for (int i = 0; i < lv.vents.size(); i++) {
            float[] v = lv.vents.get(i);
            int st = w.ventState(i);
            float sx = 1f, sy = 1f;
            if (st == 1) { sx = 1.08f + 0.1f * (float) Math.sin(t * 28f); sy = 1.12f; }
            else if (st == 2) { sx = 1.1f; sy = 0.88f; }
            if (st == 2) {
                float wob = 0.05f * (float) Math.sin(t * 40f + i);
                g.vgrad(v[0] - 0.3f + wob, v[1] - World.VENT_H, 0.6f, World.VENT_H - 0.6f, Pal.a(Pal.WHITE, 0f), Pal.a(Pal.SKY, 0.8f));
                g.vgrad(v[0] - 0.13f - wob, v[1] - World.VENT_H * 0.85f, 0.26f, World.VENT_H * 0.85f - 0.6f, Pal.a(Pal.WHITE, 0f), Pal.a(Pal.WHITE, 0.9f));
                g.glow(v[0], v[1] - World.VENT_H + 0.2f, 0.8f, Pal.a(Pal.WHITE, 0.5f));
            }
            g.save();
            g.translate(v[0], v[1]);
            g.scale(sx, sy);
            g.sprite(Art.SPIT, -0.6f, -0.98f, 1.2f, 1f);
            g.restore();
        }
        // pickups
        for (int i = 0; i < w.gemGot.length; i++) {
            if (w.gemGot[i]) continue;
            float[] q = lv.gems.get(i);
            float y = q[1] - 0.05f + 0.07f * (float) Math.sin(t * 3f + i);
            g.glow(q[0], y, 0.75f, Pal.a(Pal.SKY, 0.45f));
            art.centre(g, Art.DROP, q[0], y);
        }
        for (int i = 0; i < w.unruhGot.length; i++) {
            if (w.unruhGot[i]) continue;
            float[] u = lv.unruhs.get(i);
            g.glow(u[0], u[1] - 0.1f, 1.25f, Pal.a(Pal.PINK, 0.5f));
            art.centre(g, Art.ORCHID, u[0], u[1] + 0.02f);
            hummingbird(g, u[0] + 0.62f + 0.1f * (float) Math.sin(t * 2f), u[1] - 0.35f + 0.07f * (float) Math.sin(t * 3.1f), t);
        }
        // swing vines
        for (int i = 0; i < w.vA.length; i++) {
            float[] v = lv.vines.get(i);
            vine(g, art, v[0], v[1], w.vA[i], World.VINE_LEN, 0.1f, true);
        }
        // spiky fruit on vines
        for (int i = 0; i < lv.pendulums.size(); i++) {
            float[] pd = lv.pendulums.get(i);
            float a = w.pendAngle(i);
            vine(g, art, pd[0], pd[1], a, World.PEND_LEN - 0.3f, 0.065f, false);
            float bx = pd[0] + World.PEND_LEN * (float) Math.sin(a), by = pd[1] + World.PEND_LEN * (float) Math.cos(a);
            g.save();
            g.translate(bx, by);
            g.rotate(-a * 57.3f);
            art.centre(g, Art.FRUIT, 0, 0);
            g.restore();
        }
        // horn beetles
        for (int i = 0; i < w.beX.length; i++) {
            float by = lv.beetles.get(i)[1];
            if (!w.beAlive[i] && w.beDead[i] <= 0) continue;
            float ph = w.hazT * 9f + i * 2f;
            g.save();
            g.translate(w.beX[i], by);
            g.scale(w.beDir[i] >= 0 ? 1f : -1f, 1f);
            if (!w.beAlive[i]) {
                al(g, w.beDead[i] / 0.6f);
                g.scale(1.25f, 0.35f);
            } else {
                g.ellipse(0, 0.02f, 0.45f, 0.06f, Pal.a(Pal.INK, 0.28f * baseA));
                for (int j = 0; j < 3; j++) {
                    float bxj = -0.26f + j * 0.24f, foot = bxj + 0.07f * (float) Math.sin(ph + j * 2.1f);
                    float lift = Math.max(0f, (float) Math.cos(ph + j * 2.1f)) * 0.05f;
                    g.line(bxj, -0.16f, bxj + 0.1f, -0.24f, 0.045f, Pal.INK);
                    g.line(bxj + 0.1f, -0.24f, foot + 0.12f, -lift, 0.04f, Pal.INK);
                }
                g.translate(0, -0.03f - 0.012f * (float) Math.sin(ph * 2f));
            }
            art.pivot(g, Art.BEETLE);
            g.restore();
            al(g, 1f);
        }
        // rolling pill bugs
        for (int i = 0; i < World.MAXC; i++) {
            if (!w.con[i]) continue;
            float r = w.crad[i], k = r / 0.42f;
            if (w.cground[i]) g.ellipse(w.cx[i], w.crow[i] + 0.02f, r * 0.95f, 0.06f, Pal.a(Pal.INK, 0.3f * baseA));
            if (w.cfast[i]) g.glow(w.cx[i], w.cy[i], r * 2.4f, Pal.a(Pal.RED, 0.45f));
            g.save();
            g.translate(w.cx[i], w.cy[i]);
            g.rotate(w.crot[i]);
            g.scale(k, k);
            art.centre(g, w.cfast[i] ? Art.ROLL_HOT : Art.ROLL, 0, 0);
            g.restore();
        }
        if (showPlayer) nuri(g, art, w);
    }

    private static void vine(Gfx g, Art art, float x, float y, float a, float len, float width, boolean tuft) {
        float sn = (float) Math.sin(a), cs = (float) Math.cos(a);
        float ex = x + len * sn, ey = y + len * cs;
        int dark = Art.dk(Art.MOSS, 0.55f), mid = Art.dk(Art.MOSS, 0.25f);
        g.line(x, y - 0.3f, x, y, width, dark);
        g.line(x, y, ex, ey, width + 0.03f, Art.OUT);
        g.line(x, y, ex, ey, width, mid);
        g.line(x - cs * width * 0.2f, y + sn * width * 0.2f, ex - cs * width * 0.2f, ey + sn * width * 0.2f, width * 0.3f, Art.lit(Art.MOSS, 0.25f));
        g.circle(x, y, width * 0.9f, dark);
        int n = (int) (len / 0.62f);
        for (int i = 1; i <= n; i++) {
            float d = i * 0.62f - 0.2f;
            g.save();
            g.translate(x + d * sn, y + d * cs);
            g.rotate(-a * 57.3f + ((i & 1) == 0 ? 25f : 155f));
            g.scale(0.26f, 0.26f);
            art.pivot(g, Art.LEAF_A);
            g.restore();
        }
        if (tuft) {
            for (int i = 0; i < 3; i++) {
                g.save();
                g.translate(ex, ey);
                g.rotate(-a * 57.3f + 50f + i * 40f);
                g.scale(0.3f, 0.3f);
                art.pivot(g, Art.LEAF_A);
                g.restore();
            }
        }
    }

    private static void hummingbird(Gfx g, float x, float y, float t) {
        float flap = (float) Math.sin(t * 46f);
        g.line(x - 0.02f, y - 0.02f, x - 0.1f - 0.05f * flap, y - 0.2f * flap - 0.04f, 0.05f, Pal.a(Pal.WHITE, 0.6f * baseA));
        g.ellipse(x, y, 0.1f, 0.06f, Pal.EMERALD);
        g.ellipse(x + 0.01f, y + 0.02f, 0.06f, 0.035f, Pal.CREAM);
        g.circle(x - 0.09f, y - 0.04f, 0.048f, 0xFF3D8BFF);
        g.line(x - 0.12f, y - 0.04f, x - 0.26f, y - 0.01f, 0.018f, Pal.INK);
        g.circle(x - 0.1f, y - 0.05f, 0.012f, Pal.INK);
        g.line(x + 0.08f, y, x + 0.2f, y + 0.05f, 0.035f, Pal.EMERALD);
    }

    private static void spawners(Gfx g, Art art, World w) {
        for (int i = 0; i < w.lv.spawners.size(); i++) {
            float[] s = w.lv.spawners.get(i);
            art.draw(g, Art.LOG, s[0] - 1.1f, s[1] - 1.02f);
            if (w.spawnT[i] < 0.8f) {
                float blink = w.spawnT[i] < 0.3f ? 1f : 0.6f;
                g.circle(s[0] - 0.12f, s[1] - 0.16f, 0.05f, Pal.a(Pal.CREAM, blink));
                g.circle(s[0] + 0.12f, s[1] - 0.16f, 0.05f, Pal.a(Pal.CREAM, blink));
                g.circle(s[0] - 0.11f, s[1] - 0.15f, 0.02f, Pal.INK);
                g.circle(s[0] + 0.13f, s[1] - 0.15f, 0.02f, Pal.INK);
            }
        }
    }

    /** The goal: a huge bud that opens into a glowing blossom when Nuri arrives. */
    private static void goal(Gfx g, Art art, World w) {
        float x = w.lv.goalX, y = w.lv.goalY, t = w.time;
        float open = w.won ? Math.min(1f, w.winT * 1.1f) : 0.1f + 0.04f * (float) Math.sin(t * 2f);
        g.glow(x, y - 1f, 2.2f + open * 1.8f, Pal.a(Pal.YELLOW, 0.3f + open * 0.35f));
        g.line(x, y, x, y - 0.5f, 0.12f, Art.dk(Art.MOSS, 0.5f));
        for (int s = -1; s <= 1; s += 2) {
            g.save();
            g.translate(x, y - 0.1f);
            g.rotate(s < 0 ? -160f : -20f);
            g.scale(0.55f, 0.55f);
            art.pivot(g, Art.LEAF_A);
            g.restore();
        }
        for (int pass = 0; pass < 2; pass++) {
            for (int k = 0; k < 7; k++) {
                if ((k % 2 == 0) != (pass == 0)) continue;
                g.save();
                g.translate(x, y - 0.42f);
                g.rotate((k - 3) * (7f + open * 27f));
                g.scale(0.9f, 0.9f);
                art.pivot(g, Art.PETAL);
                g.restore();
            }
            if (pass == 0 && open > 0.3f) {
                float cs = 0.5f + open * 0.5f;
                al(g, Math.min(1f, (open - 0.3f) * 2.5f));
                g.sprite(Art.CORE, x - cs / 2f, y - 0.95f - cs / 2f, cs, cs);
                al(g, 1f);
            }
        }
        if (w.won) g.glow(x, y - 1f, 1.2f + open, Pal.a(Pal.WHITE, 0.5f * open));
    }

    // ----------------------------------------------------------------- Nuri

    private static void limb(Gfx g, Art art, int upper, int lower, float jx, float jy, float a1, float a2, float len) {
        g.save();
        g.translate(jx, jy);
        g.rotate(-a1);
        art.pivot(g, upper);
        g.translate(0, len);
        g.rotate(a2);
        art.pivot(g, lower);
        g.restore();
    }

    static void nuri(Gfx g, Art art, World w) {
        if (w.inv > 0 && !w.dead && ((int) (w.time * 14f) & 1) == 0) al(g, 0.5f);
        float x = w.px, y = w.py, t = w.time;
        int f = w.face;
        if (w.ground && !w.dead) g.ellipse(x, y + 0.03f, 0.34f, 0.07f, Pal.a(Pal.INK, 0.3f * baseA));
        // ringed tail
        for (int i = World.TAIL - 1; i >= 1; i--) g.circle(w.tx[i], w.ty[i], 0.118f - i * 0.006f, Art.OUT);
        for (int i = World.TAIL - 1; i >= 1; i--) {
            float r = 0.1f - i * 0.006f;
            g.circle(w.tx[i], w.ty[i], r, ((i + 1) / 2) % 2 == 0 ? Art.FUR : Art.FUR_D);
            g.circle(w.tx[i] - r * 0.25f, w.ty[i] - r * 0.35f, r * 0.4f, Pal.a(Pal.WHITE, 0.16f));
        }
        float s = Math.min(1f, Math.abs(w.pvx) / World.WALK);
        float thA, knA, thB, knB, shA, elA, shB, elB, bob = 0, head, lean = w.lean * f * 9f;
        g.save();
        g.translate(x, y);
        if (w.dead) {
            g.translate(0, -0.45f);
            g.rotate(w.hurtT * 420f * -f);
            g.translate(0, 0.45f);
        }
        float sq = w.squash;
        g.scale(f * K * (1f + sq * 0.14f), K * (1f - sq * 0.18f));
        if (w.onVine >= 0) {
            float a = w.vA[w.onVine], om = w.vW[w.onVine];
            g.translate(0, -0.95f);
            g.rotate(-a * 57.3f * f * 0.85f);
            g.translate(0, 0.95f);
            float trail = Math.max(-40f, Math.min(40f, -om * f * 16f));
            thA = 12f + trail; knA = 25f; thB = -8f + trail; knB = 40f;
            shA = 176f; elA = 4f; shB = 170f; elB = 8f;
            head = -8f; lean = 0;
        } else if (w.climbing) {
            float c = w.climbAnim * 4.2f, sn = (float) Math.sin(c);
            thA = 38f + 26f * sn; knA = 62f - 20f * sn; thB = 38f - 26f * sn; knB = 62f + 20f * sn;
            shA = 160f + 20f * sn; elA = 12f; shB = 160f - 20f * sn; elB = 12f;
            head = -14f; lean = 0;
            bob = 0.012f * (float) Math.sin(c * 2f);
        } else if (!w.ground) {
            if (w.pvy < 0) { thA = 58f; knA = 88f; thB = 4f; knB = 58f; shA = 150f; elA = 14f; shB = -35f; elB = 30f; head = -12f; }
            else { thA = 28f; knA = 28f; thB = -26f; knB = 44f; shA = 118f; elA = 8f; shB = -75f; elB = 10f; head = 8f; }
        } else {
            float ph = w.walkAnim * 3.6f;
            float sa = (float) Math.sin(ph), ca = (float) Math.cos(ph);
            thA = 38f * s * sa; knA = 8f + 56f * s * Math.max(0f, ca);
            thB = -38f * s * sa; knB = 8f + 56f * s * Math.max(0f, -ca);
            float idle = 4f * (float) Math.sin(t * 2.2f) * (1f - s);
            shA = -36f * s * sa + idle; elA = 16f + 26f * s;
            shB = 36f * s * sa - idle; elB = 16f + 26f * s;
            bob = -Math.abs(sa) * 0.04f * s + 0.008f * (float) Math.sin(t * 2.2f) * (1f - s);
            head = -4f * s + 3f * (float) Math.sin(t * 1.3f) * (1f - s);
        }
        float hipY = -0.44f + bob;
        limb(g, art, Art.LEG_U, Art.LEG_L, -0.05f, hipY, thB, knB, 0.2f);
        g.save();
        g.translate(0, hipY);
        g.rotate(lean);
        g.translate(0, -hipY);
        // far arm
        limbArm(g, art, 0.0f, hipY - 0.3f, shB, elB);
        g.save();
        g.translate(0, hipY);
        art.pivot(g, Art.TORSO);
        g.restore();
        g.restore();
        limb(g, art, Art.LEG_U, Art.LEG_L, 0.03f, hipY, thA, knA, 0.2f);
        g.save();
        g.translate(0, hipY);
        g.rotate(lean);
        g.translate(0, -hipY);
        g.save();
        g.translate(0.05f, hipY - 0.36f);
        g.rotate(head);
        art.pivot(g, Art.HEAD);
        if (fm(t, 3.4f) < 0.12f && !w.dead) {
            g.ellipse(0.13f, -0.25f, 0.066f, 0.062f, Art.FUR_D);
            g.line(0.085f, -0.243f, 0.175f, -0.243f, 0.016f, Pal.INK);
        }
        g.restore();
        limbArm(g, art, 0.06f, hipY - 0.3f, shA, elA);
        g.restore();
        g.restore();
        al(g, 1f);
    }

    private static void limbArm(Gfx g, Art art, float jx, float jy, float sh, float el) {
        g.save();
        g.translate(jx, jy);
        g.rotate(-sh);
        art.pivot(g, Art.ARM_U);
        g.translate(0, 0.19f);
        g.rotate(-el);
        art.pivot(g, Art.ARM_L);
        g.restore();
    }

    /** Nuri standing still, feet at the origin, about one unit tall (title screen). */
    static void portrait(Gfx g, Art art, float t) {
        float idle = 4f * (float) Math.sin(t * 2.2f);
        g.save();
        g.scale(K, K);
        for (int i = 8; i >= 1; i--) {
            double ang = 0.25 + i * 0.27;
            float bx = -0.15f / K, by = -0.40f / K;
            float tx = bx, ty = by;
            for (int j = 1; j <= i; j++) { double aj = 0.25 + j * 0.27 + 0.1 * Math.sin(t * 1.5 + j * 0.4); tx -= 0.125f * (float) Math.cos(aj); ty -= 0.125f * (float) Math.sin(aj); }
            float r = (0.1f - i * 0.006f) / K;
            g.circle(tx, ty, r + 0.02f, Art.OUT);
            g.circle(tx, ty, r, ((i + 1) / 2) % 2 == 0 ? Art.FUR : Art.FUR_D);
        }
        limb(g, art, Art.LEG_U, Art.LEG_L, -0.05f, -0.44f, -4f, 10f, 0.2f);
        limbArm(g, art, 0.0f, -0.74f, -idle, 18f);
        g.save(); g.translate(0, -0.44f); art.pivot(g, Art.TORSO); g.restore();
        limb(g, art, Art.LEG_U, Art.LEG_L, 0.03f, -0.44f, 6f, 10f, 0.2f);
        g.save(); g.translate(0.05f, -0.8f); g.rotate(3f * (float) Math.sin(t * 1.3f)); art.pivot(g, Art.HEAD); g.restore();
        limbArm(g, art, 0.06f, -0.74f, idle, 18f);
        g.restore();
    }

    private static void particles(Gfx g, World w) {
        for (int i = 0; i < World.MAXP; i++) {
            if (w.ptl[i] <= 0) continue;
            float k = w.ptl[i] / w.ptm[i];
            g.circle(w.ptx[i], w.pty[i], w.pts[i] * (0.5f + 0.5f * k), Pal.a(w.ptc[i], k * 0.9f));
        }
    }
}
