package uhrwerk.core;

import java.util.Random;

/** Simulation of one tower section: the climber, loose cogs, pendulums, steam vents, lifts and pickups. */
final class World {
    static final float G = 30f, WALK = 4.3f, JUMP = 9.7f, CLIMB = 3.4f;
    static final float PEND_LEN = 2.8f, PEND_AMP = 0.698f, PEND_R = 0.42f, PEND_W = 1.9f;
    static final float VENT_PERIOD = 3.8f, VENT_IDLE = 1.8f, VENT_WARN = 2.6f, VENT_H = 2.2f;
    static final float LIFT_PERIOD = 5.2f;
    static final int MAXC = 16, MAXP = 180, MAXPOP = 10;

    final Level lv;
    final Synth snd;
    final Host host;
    final int loop;
    final Random rnd = new Random(7);
    /** Attract mode: no climber, hazards just run (title screen backdrop). */
    boolean attract;

    // climber
    float px, py, pvx, pvy;
    boolean ground, climbing, dead;
    int face = 1, liftIdx = -1, ladderCol;
    float ladTop, ladBot;
    boolean ladTopStand, ladBotStand;
    float coyote, buffer, inv, hurtT, walkAnim, climbAnim, squash, respawnX, respawnY;
    boolean jumpHeld;

    // run state
    int lives = 3, score, gemsGot, gemsTotal;
    float time, hazT, slow, slowBlend, bonus = 3000, shake, winT;
    boolean slowOn, won, gameOver;

    // cogs
    final boolean[] con = new boolean[MAXC], cground = new boolean[MAXC], cfast = new boolean[MAXC], cscored = new boolean[MAXC];
    final float[] cx = new float[MAXC], cy = new float[MAXC], cvy = new float[MAXC], crot = new float[MAXC],
            cspeed = new float[MAXC], crad = new float[MAXC];
    final int[] cdir = new int[MAXC], crow = new int[MAXC], cbounce = new int[MAXC];
    final float[] spawnT;
    final int[] spawnN;

    // level objects
    final boolean[] gemGot, unruhGot, checkLit;
    final float[] liftY, liftPrev;

    // particles and score popups
    final float[] ptx = new float[MAXP], pty = new float[MAXP], ptvx = new float[MAXP], ptvy = new float[MAXP],
            ptl = new float[MAXP], ptm = new float[MAXP], pts = new float[MAXP];
    final int[] ptc = new int[MAXP];
    final boolean[] ptg = new boolean[MAXP];
    int pNext;
    final String[] popText = new String[MAXPOP];
    final float[] popX = new float[MAXPOP], popY = new float[MAXPOP], popL = new float[MAXPOP];
    int popNext;

    World(Level lv, Synth snd, Host host, int loop) {
        this.lv = lv;
        this.snd = snd;
        this.host = host;
        this.loop = loop;
        gemGot = new boolean[lv.gems.size()];
        unruhGot = new boolean[lv.unruhs.size()];
        checkLit = new boolean[lv.checks.size()];
        liftY = new float[lv.lifts.size()];
        liftPrev = new float[lv.lifts.size()];
        spawnT = new float[lv.spawners.size()];
        spawnN = new int[lv.spawners.size()];
        for (int i = 0; i < spawnT.length; i++) spawnT[i] = 1.2f + i * 2.2f;
        gemsTotal = lv.gems.size();
        px = respawnX = lv.startX;
        py = respawnY = lv.startY;
        ground = true;
        inv = 1.5f;
        updateLifts();
        System.arraycopy(liftY, 0, liftPrev, 0, liftY.length);
    }

    // ------------------------------------------------------------------ step

    void step(float dt, Input in) {
        time += dt;
        if (in.slowPressed && !attract && !dead && !won) {
            if (slowOn) { slowOn = false; snd.play(Synth.SLOW_OFF); }
            else if (slow >= 0.2f) { slowOn = true; snd.play(Synth.SLOW_ON); host.haptic(1); }
            else snd.play(Synth.CLICK);
        }
        if (slowOn) {
            slow -= dt / 5f;
            if (slow <= 0) { slow = 0; slowOn = false; snd.play(Synth.SLOW_OFF); }
        }
        slowBlend += ((slowOn ? 1f : 0f) - slowBlend) * Math.min(1f, dt * 8f);
        float hdt = dt * (1f - 0.7f * slowBlend);
        hazT += hdt;
        updateLifts();
        if (attract) {
            updateSpawners(hdt);
            updateCogs(hdt);
            updateParticles(dt);
            return;
        }
        if (won) {
            winT += dt;
        } else if (dead) {
            hurtT += dt;
            pvy += G * dt;
            py += pvy * dt;
            px += pvx * dt;
            if (hurtT > 1.2f) {
                if (lives <= 0) gameOver = true;
                else respawn();
            }
        } else {
            bonus = Math.max(0, bonus - dt * 12f);
            updatePlayer(dt, in);
        }
        updateSpawners(hdt);
        updateCogs(hdt);
        if (!dead && !won) {
            hazards();
            pickups();
        }
        updateParticles(dt);
        if (shake > 0) shake = Math.max(0, shake - dt * 2.5f);
        if (inv > 0) inv -= dt;
    }

    private void updateLifts() {
        for (int i = 0; i < liftY.length; i++) {
            float[] l = lv.lifts.get(i);
            liftPrev[i] = liftY[i];
            float s = 0.5f - 0.5f * (float) Math.cos(hazT * 6.2831853f / LIFT_PERIOD + l[3]);
            // dwell a little at both ends
            s = Math.max(0f, Math.min(1f, (s - 0.08f) / 0.84f));
            liftY[i] = l[2] + (l[1] - l[2]) * s;
        }
    }

    boolean support(float x, int r) {
        return lv.plat((int) Math.floor(x - 0.18f), r) || lv.plat((int) Math.floor(x + 0.18f), r);
    }

    private int liftUnder(float x, float y, float tol) {
        for (int i = 0; i < liftY.length; i++) {
            float lx = lv.lifts.get(i)[0];
            if (x > lx - 0.15f && x < lx + 2.15f && Math.abs(liftY[i] - y) <= tol) return i;
        }
        return -1;
    }

    private void startClimb(int c, int r0) {
        int top = r0, bot = r0;
        while (lv.ladder(c, top - 1)) top--;
        while (lv.ladder(c, bot + 1)) bot++;
        ladTop = top;
        ladBot = bot + 1;
        ladTopStand = lv.ladderTop(c, top);
        ladBotStand = lv.plat(c, bot + 1);
        ladderCol = c;
        climbing = true;
        ground = false;
        liftIdx = -1;
        px = c + 0.5f;
        pvx = 0;
        pvy = 0;
    }

    private void updatePlayer(float dt, Input in) {
        float ax = (in.right ? 1 : 0) - (in.left ? 1 : 0);
        if (in.jumpPressed) buffer = 0.13f;
        else if (buffer > 0) buffer -= dt;
        if (squash > 0) squash = Math.max(0, squash - dt * 5f);

        if (climbing) {
            float dy = (in.down ? 1 : 0) - (in.up ? 1 : 0);
            py += dy * CLIMB * dt;
            climbAnim += Math.abs(dy) * CLIMB * dt;
            if (dy < 0 && py <= ladTop) {
                py = ladTop;
                if (ladTopStand) { climbing = false; ground = true; }
            } else if (dy > 0 && py >= ladBot) {
                py = ladBot;
                climbing = false;
                ground = ladBotStand;
            } else if (buffer > 0) {
                climbing = false;
                buffer = 0;
                pvy = -JUMP * 0.55f;
                pvx = ax * WALK;
                if (ax != 0) face = ax > 0 ? 1 : -1;
                snd.play(Synth.JUMP);
            } else if (ax != 0 && dy == 0 && ladBotStand && Math.abs(py - ladBot) < 0.06f) {
                py = ladBot;
                climbing = false;
                ground = true;
            }
            return;
        }

        // horizontal
        float target = ax * WALK;
        float acc = (ground ? 46f : 28f) * dt;
        if (pvx < target) pvx = Math.min(target, pvx + acc);
        else if (pvx > target) pvx = Math.max(target, pvx - acc);
        if (ax != 0) face = ax > 0 ? 1 : -1;
        px += pvx * dt;
        if (px < 0.3f) { px = 0.3f; pvx = 0; }
        if (px > Level.W - 0.3f) { px = Level.W - 0.3f; pvx = 0; }
        if (ground) walkAnim += Math.abs(pvx) * dt;

        // ladders
        int c = (int) Math.floor(px);
        boolean near = Math.abs(px - (c + 0.5f)) < 0.42f;
        if (near && in.up && lv.ladder(c, (int) Math.floor(py - 0.05f))) {
            startClimb(c, (int) Math.floor(py - 0.05f));
            return;
        }
        if (near && in.down && ground && liftIdx < 0 && lv.ladderTop(c, Math.round(py))) {
            startClimb(c, Math.round(py));
            py += 0.06f;
            return;
        }

        // ground / air
        if (ground) {
            if (liftIdx >= 0) {
                float lx = lv.lifts.get(liftIdx)[0];
                if (px < lx - 0.18f || px > lx + 2.18f) {
                    liftIdx = -1;
                    int r = Math.round(py);
                    if (support(px, r) && Math.abs(py - r) <= 0.32f) py = r;
                    else { ground = false; coyote = 0.09f; }
                } else {
                    py = liftY[liftIdx];
                }
            } else {
                int r = Math.round(py);
                if (!support(px, r)) {
                    int li = liftUnder(px, py, 0.32f);
                    if (li >= 0) { liftIdx = li; py = liftY[li]; }
                    else { ground = false; coyote = 0.09f; }
                }
            }
        }
        if (buffer > 0 && (ground || coyote > 0)) {
            pvy = -JUMP;
            ground = false;
            liftIdx = -1;
            coyote = 0;
            buffer = 0;
            jumpHeld = true;
            squash = -0.6f;
            snd.play(Synth.JUMP);
        }
        if (!ground) {
            if (coyote > 0) coyote -= dt;
            if (jumpHeld && !in.jump) {
                jumpHeld = false;
                if (pvy < -3f) pvy *= 0.5f;
            }
            float prev = py;
            pvy = Math.min(22f, pvy + G * dt);
            py += pvy * dt;
            if (pvy >= 0) {
                boolean landed = false;
                for (int r = (int) Math.ceil(prev - 1e-3f); r <= (int) Math.floor(py); r++) {
                    if (support(px, r)) { py = r; landed = true; break; }
                }
                if (!landed) {
                    for (int i = 0; i < liftY.length; i++) {
                        float lx = lv.lifts.get(i)[0];
                        if (px > lx - 0.15f && px < lx + 2.15f && prev - liftPrev[i] <= 0.06f && py - liftY[i] >= 0) {
                            py = liftY[i];
                            liftIdx = i;
                            landed = true;
                            break;
                        }
                    }
                }
                if (landed) {
                    if (pvy > 6f) { snd.play(Synth.LAND); squash = 0.7f; dust(px, py, 5); }
                    pvy = 0;
                    ground = true;
                    jumpHeld = false;
                }
            }
            if (py > lv.rows + 3) { py = lv.rows + 3; hit(true); }
        }
    }

    // --------------------------------------------------------------- hazards

    private void updateSpawners(float hdt) {
        for (int i = 0; i < spawnT.length; i++) {
            spawnT[i] -= hdt;
            if (spawnT[i] > 0) continue;
            float every = Math.max(1.9f, Levels.COG_EVERY[lv.index] - loop * 0.3f);
            spawnT[i] = every * (0.85f + rnd.nextFloat() * 0.3f);
            float[] s = lv.spawners.get(i);
            spawnN[i]++;
            boolean fast = lv.index >= 3 && spawnN[i] % 3 == 0;
            for (int k = 0; k < MAXC; k++) {
                if (con[k]) continue;
                con[k] = true;
                cx[k] = s[0];
                cy[k] = s[1];
                cvy[k] = 0;
                cdir[k] = (int) s[2];
                cground[k] = false;
                cfast[k] = fast;
                crad[k] = fast ? 0.3f : 0.42f;
                cspeed[k] = (Levels.COG_SPEED[lv.index] + loop * 0.35f) * (fast ? 1.5f : 1f) + rnd.nextFloat() * 0.3f;
                crot[k] = 0;
                cbounce[k] = 0;
                cscored[k] = false;
                crow[k] = -1;
                break;
            }
        }
    }

    private void updateCogs(float hdt) {
        for (int i = 0; i < MAXC; i++) {
            if (!con[i]) continue;
            float r = crad[i];
            if (cground[i]) {
                float d = cdir[i] * cspeed[i] * hdt;
                cx[i] += d;
                crot[i] += d / r * 57.3f;
                if (cx[i] < r) { cx[i] = r; cdir[i] = 1; bounce(i); }
                else if (cx[i] > Level.W - r) { cx[i] = Level.W - r; cdir[i] = -1; bounce(i); }
                if (con[i] && !lv.plat((int) Math.floor(cx[i]), crow[i])) { cground[i] = false; cvy[i] = 0; }
            } else {
                float prevB = cy[i] + r;
                cvy[i] = Math.min(16f, cvy[i] + G * hdt);
                cy[i] += cvy[i] * hdt;
                cx[i] += cdir[i] * cspeed[i] * 0.2f * hdt;
                crot[i] += cdir[i] * cspeed[i] * 0.2f * hdt / r * 57.3f;
                if (cx[i] < r) cx[i] = r;
                if (cx[i] > Level.W - r) cx[i] = Level.W - r;
                float newB = cy[i] + r;
                for (int rr = (int) Math.ceil(prevB - 1e-3f); rr <= (int) Math.floor(newB); rr++) {
                    if (lv.plat((int) Math.floor(cx[i]), rr)) {
                        cy[i] = rr - r;
                        cground[i] = true;
                        crow[i] = rr;
                        cvy[i] = 0;
                        cbounce[i] = 0;
                        cscored[i] = false;
                        if (lv.index >= 2 && rnd.nextFloat() < 0.2f) cdir[i] = -cdir[i];
                        spark(cx[i], rr, 3);
                        break;
                    }
                }
                if (cy[i] > lv.rows + 2) con[i] = false;
            }
        }
    }

    private void bounce(int i) {
        cbounce[i]++;
        if (crow[i] == lv.rows - 1 || cbounce[i] >= 3) breakCog(i);
    }

    private void breakCog(int i) {
        con[i] = false;
        for (int k = 0; k < 7; k++) {
            particle(cx[i], cy[i], (rnd.nextFloat() - 0.5f) * 5f, -rnd.nextFloat() * 4f, 0.5f, 0.09f, Pal.TAUPE, true);
        }
        if (!attract && Math.abs(cy[i] - py) < 7f) snd.play(Synth.BREAK);
    }

    float pendAngle(int i) {
        return PEND_AMP * (float) Math.sin(hazT * PEND_W + lv.pendulums.get(i)[2]);
    }

    /** 0 idle, 1 warning, 2 blowing. */
    int ventState(int i) {
        float ph = (hazT + lv.vents.get(i)[2]) % VENT_PERIOD;
        return ph < VENT_IDLE ? 0 : ph < VENT_WARN ? 1 : 2;
    }

    private boolean circleHitsPlayer(float ox, float oy, float r) {
        float nx = Math.max(px - 0.24f, Math.min(ox, px + 0.24f));
        float ny = Math.max(py - 0.84f, Math.min(oy, py - 0.04f));
        float dx = ox - nx, dy = oy - ny;
        return dx * dx + dy * dy < r * r;
    }

    private void hazards() {
        for (int i = 0; i < MAXC; i++) {
            if (!con[i]) continue;
            if (circleHitsPlayer(cx[i], cy[i], crad[i] * 0.88f)) { hit(false); return; }
            if (!cscored[i] && cground[i] && !ground && !climbing && Math.abs(px - cx[i]) < 0.35f
                    && py < cy[i] - crad[i] * 0.5f && cy[i] - py < 2.4f) {
                cscored[i] = true;
                addScore(100, cx[i], cy[i] - 1.2f);
                snd.play(Synth.NEAR);
            }
        }
        for (int i = 0; i < lv.pendulums.size(); i++) {
            float[] p = lv.pendulums.get(i);
            float a = pendAngle(i);
            float bx = p[0] + PEND_LEN * (float) Math.sin(a), by = p[1] + PEND_LEN * (float) Math.cos(a);
            if (circleHitsPlayer(bx, by, PEND_R * 0.9f)) { hit(false); return; }
        }
        for (int i = 0; i < lv.vents.size(); i++) {
            float[] v = lv.vents.get(i);
            int st = ventState(i);
            if (st == 2) {
                if (Math.abs(px - v[0]) < 0.5f && py > v[1] - VENT_H && py - 0.84f < v[1]) { hit(false); return; }
                if (rnd.nextFloat() < 0.5f) {
                    particle(v[0] + (rnd.nextFloat() - 0.5f) * 0.3f, v[1] - 0.2f, (rnd.nextFloat() - 0.5f) * 0.8f,
                            -6f - rnd.nextFloat() * 3f, 0.38f, 0.16f, Pal.WHITE, false);
                }
            } else if (st == 1 && rnd.nextFloat() < 0.08f) {
                particle(v[0], v[1] - 0.2f, (rnd.nextFloat() - 0.5f) * 0.6f, -1.5f, 0.4f, 0.08f, Pal.WHITE, false);
            }
        }
    }

    private void pickups() {
        for (int i = 0; i < gemGot.length; i++) {
            if (gemGot[i]) continue;
            float[] g = lv.gems.get(i);
            if (Math.abs(px - g[0]) < 0.5f && Math.abs(py - 0.45f - g[1]) < 0.65f) {
                gemGot[i] = true;
                gemsGot++;
                slow = Math.min(1f, slow + 0.12f);
                addScore(100, g[0], g[1] - 0.4f);
                snd.play(Synth.GEM);
                host.haptic(0);
                for (int k = 0; k < 8; k++) {
                    particle(g[0], g[1], (rnd.nextFloat() - 0.5f) * 4f, (rnd.nextFloat() - 0.7f) * 4f, 0.45f, 0.07f, Pal.CYAN, false);
                }
            }
        }
        for (int i = 0; i < unruhGot.length; i++) {
            if (unruhGot[i]) continue;
            float[] u = lv.unruhs.get(i);
            if (Math.abs(px - u[0]) < 0.55f && Math.abs(py - 0.45f - u[1]) < 0.7f) {
                unruhGot[i] = true;
                slow = 1f;
                addScore(250, u[0], u[1] - 0.4f);
                snd.play(Synth.POWER);
                host.haptic(1);
                for (int k = 0; k < 14; k++) {
                    particle(u[0], u[1], (rnd.nextFloat() - 0.5f) * 5f, (rnd.nextFloat() - 0.6f) * 5f, 0.6f, 0.08f, Pal.ORANGE, false);
                }
            }
        }
        for (int i = 0; i < checkLit.length; i++) {
            if (checkLit[i]) continue;
            float[] c = lv.checks.get(i);
            if (Math.abs(px - c[0]) < 0.6f && Math.abs(py - c[1]) < 0.6f) {
                checkLit[i] = true;
                respawnX = c[0];
                respawnY = c[1];
                snd.play(Synth.CHECK);
                host.haptic(0);
                popup("Laterne an", c[0], c[1] - 1.6f);
            }
        }
        if (Math.abs(px - lv.goalX) < 0.7f && Math.abs(py - lv.goalY) < 0.8f && (ground || climbing)) {
            won = true;
            winT = 0;
            slowOn = false;
            pvx = 0;
            snd.play(Synth.CLEAR);
            host.haptic(1);
            for (int k = 0; k < 30; k++) {
                particle(lv.goalX, lv.goalY - 0.9f, (rnd.nextFloat() - 0.5f) * 8f, (rnd.nextFloat() - 0.7f) * 8f, 1.1f, 0.09f,
                        k % 2 == 0 ? Pal.ORANGE : Pal.CYAN, true);
            }
        }
    }

    private void hit(boolean fell) {
        if (inv > 0 && !fell) return;
        lives--;
        dead = true;
        hurtT = 0;
        climbing = false;
        ground = false;
        liftIdx = -1;
        pvy = fell ? 0 : -8f;
        pvx = -face * 1.5f;
        slowOn = false;
        shake = 0.6f;
        snd.play(lives <= 0 ? Synth.OVER : Synth.HIT);
        host.haptic(2);
        for (int k = 0; k < 14; k++) {
            particle(px, py - 0.5f, (rnd.nextFloat() - 0.5f) * 6f, (rnd.nextFloat() - 0.8f) * 6f, 0.6f, 0.08f, Pal.CREAM, true);
        }
    }

    private void respawn() {
        dead = false;
        px = respawnX;
        py = respawnY;
        pvx = pvy = 0;
        ground = true;
        climbing = false;
        liftIdx = -1;
        inv = 2.6f;
        buffer = 0;
        for (int i = 0; i < MAXC; i++) {
            if (con[i] && Math.abs(cy[i] - py) < 5f) con[i] = false;
        }
    }

    // ------------------------------------------------------------- particles

    private void addScore(int n, float x, float y) {
        score += n;
        popup("+" + n, x, y);
    }

    void popup(String text, float x, float y) {
        popText[popNext] = text;
        popX[popNext] = x;
        popY[popNext] = y;
        popL[popNext] = 1f;
        popNext = (popNext + 1) % MAXPOP;
    }

    void particle(float x, float y, float vx, float vy, float life, float size, int color, boolean gravity) {
        int i = pNext;
        pNext = (pNext + 1) % MAXP;
        ptx[i] = x; pty[i] = y; ptvx[i] = vx; ptvy[i] = vy; ptl[i] = life; ptm[i] = life; pts[i] = size; ptc[i] = color; ptg[i] = gravity;
    }

    private void dust(float x, float y, int n) {
        for (int k = 0; k < n; k++) {
            particle(x, y - 0.05f, (rnd.nextFloat() - 0.5f) * 3f, -rnd.nextFloat() * 1.2f, 0.35f, 0.08f, Pal.CREAM, false);
        }
    }

    private void spark(float x, float y, int n) {
        for (int k = 0; k < n; k++) {
            particle(x, y - 0.05f, (rnd.nextFloat() - 0.5f) * 4f, -rnd.nextFloat() * 2.5f, 0.3f, 0.05f, Pal.ORANGE, true);
        }
    }

    private void updateParticles(float dt) {
        for (int i = 0; i < MAXP; i++) {
            if (ptl[i] <= 0) continue;
            ptl[i] -= dt;
            if (ptg[i]) ptvy[i] += 14f * dt;
            ptx[i] += ptvx[i] * dt;
            pty[i] += ptvy[i] * dt;
        }
        for (int i = 0; i < MAXPOP; i++) {
            if (popL[i] > 0) { popL[i] -= dt; popY[i] -= dt * 0.9f; }
        }
    }
}
