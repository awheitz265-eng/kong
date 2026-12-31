package uhrwerk.core;

/** Draws a World in world units (the caller sets up translate/scale). All art is built from simple shapes. */
final class Draw {
    private Draw() {}

    private static final float[] P = new float[16];
    private static final int[] TINT = {Pal.BLUE, Pal.TEAL, 0xFF14505A, Pal.BLUE, 0xFF1D4654, Pal.TEAL};

    static void world(Gfx g, World w, float camY, float visH, boolean showPlayer) {
        Level lv = w.lv;
        int r0 = Math.max(0, (int) Math.floor(camY) - 1), r1 = Math.min(lv.rows - 1, (int) Math.ceil(camY + visH) + 1);
        background(g, w, camY, visH);
        spawners(g, w);
        goal(g, w);
        ladders(g, lv, r0, r1);
        platforms(g, lv, r0, r1);
        lifts(g, w);
        checks(g, w);
        vents(g, w);
        pickups(g, w);
        pendulums(g, w);
        cogs(g, w);
        if (showPlayer) player(g, w);
        particles(g, w);
    }

    // ------------------------------------------------------------ backdrop

    private static void background(Gfx g, World w, float camY, float visH) {
        int tint = TINT[w.lv.index % TINT.length];
        g.vgrad(0, camY - 1, Level.W, visH + 2, Pal.mix(Pal.INK, tint, 0.25f), Pal.mix(Pal.SLATE, tint, 0.45f));
        // masonry
        int lineCol = Pal.a(Pal.CYAN, 0.05f);
        for (int r = (int) Math.floor(camY); r <= camY + visH; r++) {
            g.rect(0, r, Level.W, 0.035f, lineCol);
            float off = (r & 1) == 0 ? 0f : 1f;
            for (float x = off; x < Level.W; x += 2f) g.rect(x, r, 0.035f, 1f, lineCol);
        }
        // big slow wheels of the movement, half a storey behind
        float par = camY * 0.45f;
        for (int k = -1; k < w.lv.rows / 7 + 2; k++) {
            float cy = k * 7.5f + 2f + par, cx = (k & 1) == 0 ? 3.2f : 10.8f, rad = (k % 3 == 0) ? 3.4f : 2.6f;
            if (cy + rad + 1 < camY || cy - rad - 1 > camY + visH) continue;
            float rot = w.hazT * ((k & 1) == 0 ? 7f : -9f);
            int c = Pal.a(Pal.CYAN, 0.07f);
            g.save();
            g.translate(cx, cy);
            g.rotate(rot);
            g.ring(0, 0, rad, 0.3f, c);
            g.ring(0, 0, rad * 0.3f, 0.2f, c);
            for (int s = 0; s < 6; s++) {
                g.rotate(60);
                g.line(0, rad * 0.3f, 0, rad - 0.15f, 0.22f, c);
            }
            for (int s = 0; s < 18; s++) {
                g.rotate(20);
                g.rect(-0.18f, rad, 0.36f, 0.34f, c);
            }
            g.restore();
        }
        // arched windows with evening light
        for (int k = 0; k < w.lv.rows / 8 + 1; k++) {
            float wy = k * 8f + 1.2f, wx = (k & 1) == 0 ? 10.2f : 2.2f;
            if (wy + 3 < camY || wy - 1 > camY + visH) continue;
            g.glow(wx + 0.8f, wy + 1.2f, 3.2f, Pal.a(Pal.ORANGE, 0.16f));
            g.rrect(wx, wy, 1.6f, 2.4f, 0.8f, Pal.a(Pal.ORANGE, 0.22f));
            g.rect(wx + 0.77f, wy + 0.1f, 0.06f, 2.3f, Pal.a(Pal.INK, 0.5f));
            g.rect(wx, wy + 1.15f, 1.6f, 0.06f, Pal.a(Pal.INK, 0.5f));
        }
        // tower walls
        g.rect(0, camY - 1, 0.12f, visH + 2, Pal.a(Pal.INK, 0.6f));
        g.rect(Level.W - 0.12f, camY - 1, 0.12f, visH + 2, Pal.a(Pal.INK, 0.6f));
    }

    // -------------------------------------------------------------- level

    private static void platforms(Gfx g, Level lv, int r0, int r1) {
        int body = Pal.mix(Pal.BLUE, Pal.WHITE, 0.10f), under = Pal.mix(Pal.BLUE, Pal.INK, 0.45f);
        for (int r = r0; r <= r1; r++) {
            int c = 0;
            while (c < Level.W) {
                if (!lv.plat(c, r)) { c++; continue; }
                int s = c;
                while (c < Level.W && lv.plat(c, r)) c++;
                float x = s + 0.03f, len = c - s - 0.06f;
                g.rrect(x, r + 0.06f, len, 0.40f, 0.10f, under);
                g.rrect(x, r, len, 0.36f, 0.10f, body);
                g.rrect(x + 0.05f, r + 0.035f, len - 0.1f, 0.075f, 0.03f, Pal.CYAN);
                for (int k = s; k < c; k++) g.circle(k + 0.5f, r + 0.235f, 0.045f, Pal.a(Pal.INK, 0.55f));
            }
        }
    }

    private static void ladders(Gfx g, Level lv, int r0, int r1) {
        int rail = Pal.mix(Pal.TAUPE, Pal.WHITE, 0.25f), rung = Pal.mix(Pal.TAUPE, Pal.WHITE, 0.05f);
        for (int r = r0; r <= r1; r++) {
            for (int c = 0; c < Level.W; c++) {
                if (!lv.ladder(c, r)) continue;
                boolean top = lv.ladderTop(c, r);
                float y0 = top ? r - 0.35f : r;
                g.line(c + 0.22f, y0, c + 0.22f, r + 1, 0.075f, rail);
                g.line(c + 0.78f, y0, c + 0.78f, r + 1, 0.075f, rail);
                if (!top) {
                    g.line(c + 0.22f, r + 0.25f, c + 0.78f, r + 0.25f, 0.06f, rung);
                    g.line(c + 0.22f, r + 0.75f, c + 0.78f, r + 0.75f, 0.06f, rung);
                } else {
                    g.line(c + 0.22f, r + 0.75f, c + 0.78f, r + 0.75f, 0.06f, rung);
                }
            }
        }
    }

    private static void lifts(Gfx g, World w) {
        for (int i = 0; i < w.liftY.length; i++) {
            float[] l = w.lv.lifts.get(i);
            float x = l[0], y = w.liftY[i];
            int chain = Pal.a(Pal.TAUPE, 0.55f);
            g.line(x + 0.3f, l[1] - 2.2f, x + 0.3f, y, 0.05f, chain);
            g.line(x + 1.7f, l[1] - 2.2f, x + 1.7f, y, 0.05f, chain);
            g.rrect(x + 0.05f, y + 0.05f, 1.9f, 0.34f, 0.1f, Pal.mix(Pal.SLATE, Pal.INK, 0.4f));
            g.rrect(x + 0.05f, y, 1.9f, 0.3f, 0.1f, Pal.mix(Pal.SLATE, Pal.WHITE, 0.22f));
            g.rrect(x + 0.1f, y + 0.035f, 1.8f, 0.075f, 0.03f, Pal.ORANGE);
            g.circle(x + 0.3f, y + 0.19f, 0.05f, Pal.INK);
            g.circle(x + 1.7f, y + 0.19f, 0.05f, Pal.INK);
        }
    }

    private static void spawners(Gfx g, World w) {
        for (int i = 0; i < w.lv.spawners.size(); i++) {
            float[] s = w.lv.spawners.get(i);
            boolean soon = w.spawnT[i] < 0.6f;
            g.rrect(s[0] - 0.75f, s[1] - 1.0f, 1.5f, 1.1f, 0.2f, Pal.mix(Pal.SLATE, Pal.INK, 0.5f));
            g.rrect(s[0] - 0.55f, s[1] - 0.15f, 1.1f, 0.42f, 0.12f, Pal.INK);
            g.rrect(s[0] - 0.75f, s[1] - 1.0f, 1.5f, 0.12f, 0.05f, Pal.TAUPE);
            g.circle(s[0], s[1] - 0.55f, 0.13f, soon ? Pal.ORANGE : Pal.a(Pal.TAUPE, 0.6f));
            if (soon) g.glow(s[0], s[1] - 0.55f, 0.7f, Pal.a(Pal.ORANGE, 0.5f));
        }
    }

    private static void goal(Gfx g, World w) {
        float x = w.lv.goalX, y = w.lv.goalY - 0.95f;
        float pulse = 0.5f + 0.5f * (float) Math.sin(w.time * 3f);
        float spin = w.won ? w.winT * 300f : w.time * 12f;
        g.glow(x, y, 1.8f + 0.3f * pulse, Pal.a(Pal.CYAN, 0.28f));
        g.save();
        g.translate(x, y);
        g.rotate(spin);
        for (int k = 0; k < 12; k++) {
            g.rotate(30);
            g.rrect(-0.09f, 0.66f, 0.18f, 0.24f, 0.04f, Pal.TAUPE);
        }
        g.restore();
        g.circle(x, y, 0.72f, Pal.mix(Pal.TAUPE, Pal.INK, 0.15f));
        g.circle(x, y, 0.58f, Pal.mix(Pal.TEAL, Pal.INK, 0.25f));
        g.ring(x, y, 0.58f, 0.06f, Pal.CYAN);
        g.circle(x, y - 0.08f, 0.15f, Pal.INK);
        P[0] = x - 0.07f; P[1] = y; P[2] = x + 0.07f; P[3] = y; P[4] = x + 0.14f; P[5] = y + 0.33f; P[6] = x - 0.14f; P[7] = y + 0.33f;
        g.poly(P, 4, Pal.INK);
        if (w.won) g.glow(x, y, 2.6f, Pal.a(Pal.ORANGE, Math.min(0.6f, w.winT * 0.5f)));
    }

    private static void checks(Gfx g, World w) {
        for (int i = 0; i < w.checkLit.length; i++) {
            float[] c = w.lv.checks.get(i);
            boolean lit = w.checkLit[i];
            g.line(c[0], c[1], c[0], c[1] - 0.95f, 0.08f, Pal.TAUPE);
            g.rrect(c[0] - 0.2f, c[1] - 1.4f, 0.4f, 0.48f, 0.08f, Pal.mix(Pal.SLATE, Pal.INK, 0.3f));
            if (lit) {
                g.glow(c[0], c[1] - 1.16f, 1.5f + 0.1f * (float) Math.sin(w.time * 9f), Pal.a(Pal.ORANGE, 0.45f));
                g.circle(c[0], c[1] - 1.14f, 0.12f, Pal.ORANGE);
                g.circle(c[0], c[1] - 1.12f, 0.06f, Pal.CREAM);
            } else {
                g.circle(c[0], c[1] - 1.14f, 0.08f, Pal.a(Pal.TAUPE, 0.7f));
            }
            g.rrect(c[0] - 0.24f, c[1] - 1.48f, 0.48f, 0.1f, 0.04f, Pal.TAUPE);
        }
    }

    private static void vents(Gfx g, World w) {
        for (int i = 0; i < w.lv.vents.size(); i++) {
            float[] v = w.lv.vents.get(i);
            int st = w.ventState(i);
            if (st == 2) {
                float wob = 0.05f * (float) Math.sin(w.time * 40f + i);
                g.vgrad(v[0] - 0.34f + wob, v[1] - World.VENT_H, 0.68f, World.VENT_H, Pal.a(Pal.WHITE, 0.0f), Pal.a(Pal.WHITE, 0.8f));
                g.vgrad(v[0] - 0.16f - wob, v[1] - World.VENT_H * 0.8f, 0.32f, World.VENT_H * 0.8f, Pal.a(Pal.CYAN, 0.0f), Pal.a(Pal.CYAN, 0.6f));
            }
            g.rrect(v[0] - 0.36f, v[1] - 0.2f, 0.72f, 0.2f, 0.06f, Pal.TAUPE);
            g.rrect(v[0] - 0.24f, v[1] - 0.3f, 0.48f, 0.14f, 0.05f, Pal.mix(Pal.TAUPE, Pal.INK, 0.35f));
            if (st == 1) g.circle(v[0], v[1] - 0.24f, 0.07f + 0.03f * (float) Math.sin(w.time * 25f), Pal.ORANGE);
        }
    }

    private static void pickups(Gfx g, World w) {
        for (int i = 0; i < w.gemGot.length; i++) {
            if (w.gemGot[i]) continue;
            float[] p = w.lv.gems.get(i);
            float x = p[0], y = p[1] + 0.08f * (float) Math.sin(w.time * 3f + i);
            g.glow(x, y, 0.6f, Pal.a(Pal.CYAN, 0.35f));
            P[0] = x; P[1] = y - 0.26f; P[2] = x + 0.2f; P[3] = y; P[4] = x; P[5] = y + 0.26f; P[6] = x - 0.2f; P[7] = y;
            g.poly(P, 4, Pal.CYAN);
            P[0] = x; P[1] = y - 0.26f; P[2] = x + 0.2f; P[3] = y; P[4] = x; P[5] = y; P[6] = x - 0.09f; P[7] = y - 0.06f;
            g.poly(P, 4, Pal.mix(Pal.CYAN, Pal.WHITE, 0.6f));
        }
        for (int i = 0; i < w.unruhGot.length; i++) {
            if (w.unruhGot[i]) continue;
            float[] u = w.lv.unruhs.get(i);
            float rot = 70f * (float) Math.sin(w.time * 5f);
            g.glow(u[0], u[1], 0.95f, Pal.a(Pal.ORANGE, 0.45f));
            g.save();
            g.translate(u[0], u[1]);
            g.rotate(rot);
            g.ring(0, 0, 0.3f, 0.08f, Pal.ORANGE);
            g.line(-0.3f, 0, 0.3f, 0, 0.06f, Pal.ORANGE);
            g.line(0, -0.3f, 0, 0.3f, 0.06f, Pal.ORANGE);
            g.circle(0, 0, 0.08f, Pal.CREAM);
            g.restore();
        }
    }

    private static void pendulums(Gfx g, World w) {
        for (int i = 0; i < w.lv.pendulums.size(); i++) {
            float[] p = w.lv.pendulums.get(i);
            float a = w.pendAngle(i);
            float bx = p[0] + World.PEND_LEN * (float) Math.sin(a), by = p[1] + World.PEND_LEN * (float) Math.cos(a);
            g.line(p[0], p[1], bx, by, 0.09f, Pal.mix(Pal.TAUPE, Pal.WHITE, 0.15f));
            g.circle(p[0], p[1], 0.14f, Pal.TAUPE);
            g.circle(bx, by, World.PEND_R, Pal.mix(Pal.TAUPE, Pal.INK, 0.2f));
            g.ring(bx, by, World.PEND_R - 0.04f, 0.08f, Pal.ORANGE);
            g.circle(bx - 0.12f, by - 0.12f, 0.08f, Pal.a(Pal.WHITE, 0.5f));
        }
    }

    private static void cogs(Gfx g, World w) {
        for (int i = 0; i < World.MAXC; i++) {
            if (!w.con[i]) continue;
            float r = w.crad[i];
            int body = w.cfast[i] ? Pal.mix(Pal.ORANGE, Pal.TAUPE, 0.3f) : Pal.mix(Pal.TAUPE, Pal.WHITE, 0.12f);
            int dark = Pal.mix(body, Pal.INK, 0.5f);
            g.save();
            g.translate(w.cx[i], w.cy[i]);
            g.rotate(w.crot[i]);
            for (int k = 0; k < 8; k++) {
                g.rotate(45);
                g.rrect(-r * 0.2f, -r * 1.12f, r * 0.4f, r * 0.4f, r * 0.08f, body);
            }
            g.circle(0, 0, r * 0.9f, body);
            g.ring(0, 0, r * 0.55f, r * 0.16f, dark);
            g.line(-r * 0.5f, 0, r * 0.5f, 0, r * 0.14f, dark);
            g.circle(0, 0, r * 0.2f, Pal.INK);
            g.restore();
        }
    }

    // ------------------------------------------------------------- climber

    static void player(Gfx g, World w) {
        if (w.inv > 0 && !w.dead && ((int) (w.time * 14f) & 1) == 0) g.alpha(0.45f);
        g.glow(w.px, w.py - 0.5f, 1.3f, Pal.a(Pal.ORANGE, 0.16f));
        float sy = 1f + w.squash * -0.18f, sx = 1f + w.squash * 0.14f;
        g.save();
        g.translate(w.px, w.py);
        if (w.dead) {
            g.translate(0, -0.45f);
            g.rotate(w.hurtT * 420f * -w.face);
            g.translate(0, 0.45f);
        }
        g.scale(w.face * sx, sy);
        figure(g, w.climbing, w.ground, w.climbing ? w.climbAnim : w.walkAnim, Math.abs(w.pvx) > 0.3f, w.pvy);
        g.restore();
        g.alpha(1f);
    }

    /** The climber, feet at the origin, facing right, about 1 unit tall. */
    static void figure(Gfx g, boolean climbing, boolean ground, float anim, boolean moving, float vy) {
        int coat = Pal.ORANGE, coatDark = Pal.mix(Pal.ORANGE, Pal.INK, 0.3f), key = Pal.mix(Pal.TAUPE, Pal.WHITE, 0.3f);
        float sw;
        if (climbing) sw = 0.1f * (float) Math.sin(anim * 5f);
        else if (!ground) sw = vy < 0 ? 0.14f : -0.1f;
        else sw = moving ? 0.17f * (float) Math.sin(anim * 4.6f) : 0f;
        // winding key carried on the back
        g.ring(-0.3f, -0.62f, 0.1f, 0.05f, key);
        g.line(-0.3f, -0.52f, -0.3f, -0.26f, 0.05f, key);
        g.line(-0.3f, -0.3f, -0.22f, -0.3f, 0.05f, key);
        // legs
        if (climbing) {
            g.line(-0.1f, -0.3f, -0.12f, -0.02f - sw, 0.12f, Pal.INK);
            g.line(0.1f, -0.3f, 0.12f, -0.02f + sw, 0.12f, Pal.INK);
        } else {
            g.line(-0.09f, -0.3f, -0.09f - sw, 0f, 0.12f, Pal.INK);
            g.line(0.09f, -0.3f, 0.09f + sw, 0f, 0.12f, Pal.INK);
        }
        // coat
        g.rrect(-0.24f, -0.68f, 0.48f, 0.44f, 0.17f, coat);
        g.rrect(-0.24f, -0.36f, 0.48f, 0.12f, 0.05f, coatDark);
        // head and pointed hood
        g.circle(0.03f, -0.76f, 0.21f, Pal.CREAM);
        P[0] = -0.23f; P[1] = -0.72f; P[2] = -0.2f; P[3] = -0.96f; P[4] = -0.34f; P[5] = -1.1f; P[6] = 0.02f; P[7] = -1.02f;
        P[8] = 0.22f; P[9] = -0.9f; P[10] = 0.1f; P[11] = -0.86f; P[12] = -0.08f; P[13] = -0.8f;
        g.poly(P, 7, coat);
        // goggle
        g.circle(0.12f, -0.76f, 0.095f, Pal.INK);
        g.circle(0.12f, -0.76f, 0.06f, Pal.CYAN);
        g.circle(0.14f, -0.78f, 0.02f, Pal.WHITE);
        // arm
        if (climbing) {
            g.line(0.02f, -0.56f, 0.2f, -0.82f - sw * 1.6f, 0.1f, coatDark);
            g.line(-0.06f, -0.56f, -0.2f, -0.82f + sw * 1.6f, 0.1f, coatDark);
        } else if (!ground) {
            g.line(0.02f, -0.56f, 0.24f, -0.72f, 0.1f, coatDark);
        } else {
            g.line(0.02f, -0.56f, 0.12f - sw * 0.8f, -0.36f, 0.1f, coatDark);
        }
    }

    private static void particles(Gfx g, World w) {
        for (int i = 0; i < World.MAXP; i++) {
            if (w.ptl[i] <= 0) continue;
            float k = w.ptl[i] / w.ptm[i];
            g.circle(w.ptx[i], w.pty[i], w.pts[i] * (0.5f + 0.5f * k), Pal.a(w.ptc[i], k * 0.9f));
        }
    }
}
