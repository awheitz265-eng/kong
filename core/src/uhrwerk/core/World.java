package uhrwerk.core;

import java.util.Random;

/**
 * Simulation of one section of the jungle tree: Nuri the coati, rolling pill bugs, spiky fruit on vines,
 * spitting flowers, horn beetles, rope lifts, swing vines, bouncy mushrooms and pickups.
 */
final class World {
    static final float G = 30f, WALK = 4.4f, JUMP = 9.7f, CLIMB = 3.4f;
    static final float PEND_LEN = 2.8f, PEND_AMP = 0.698f, PEND_R = 0.42f, PEND_W = 1.9f;
    static final float VENT_PERIOD = 3.8f, VENT_IDLE = 1.8f, VENT_WARN = 2.6f, VENT_H = 2.2f;
    static final float LIFT_PERIOD = 5.2f, VINE_LEN = 3.1f, VINE_G = 22f, SPRING_V = 16.8f;
    static final int MAXC = 16, MAXP = 220, MAXPOP = 10, TAIL = 9, MAXRING = 14;

    final Level lv;
    final Synth snd;
    final Host host;
    final int loop;
    final Random rnd = new Random(7);
    /** Attract mode: no player, hazards just run (title screen backdrop). */
    boolean attract;

    // Nuri
    float px, py, pvx, pvy;
    boolean ground, climbing, dead;
    int face = 1, liftIdx = -1, ladderCol, onVine = -1;
    float ladTop, ladBot, vineD, grabCd;
    boolean ladTopStand, ladBotStand;
    float coyote, buffer, inv, hurtT, walkAnim, climbAnim, squash, respawnX, respawnY, lean, idleT, stepT;
    boolean jumpHeld;
    final float[] tx = new float[TAIL], ty = new float[TAIL], tpx = new float[TAIL], tpy = new float[TAIL];

    // run state
    int lives = 3, score, gemsGot, gemsTotal;
    float time, hazT, slow, slowBlend, bonus = 3000, shake, winT;
    boolean slowOn, won, gameOver;

    // rollers (pill bugs)
    final boolean[] con = new boolean[MAXC], cground = new boolean[MAXC], cfast = new boolean[MAXC], cscored = new boolean[MAXC];
    final float[] cx = new float[MAXC], cy = new float[MAXC], cvy = new float[MAXC], crot = new float[MAXC],
            cspeed = new float[MAXC], crad = new float[MAXC];
    final int[] cdir = new int[MAXC], crow = new int[MAXC], cbounce = new int[MAXC], chops = new int[MAXC];
    final float[] spawnT;
    final int[] spawnN;

    // level objects
    final boolean[] gemGot, unruhGot, checkLit, beAlive;
    final float[] liftY, liftPrev, vA, vW, sprT, beX, beDir, beDead;

    // particles, score popups, water rings
    final float[] ptx = new float[MAXP], pty = new float[MAXP], ptvx = new float[MAXP], ptvy = new float[MAXP],
            ptl = new float[MAXP], ptm = new float[MAXP], pts = new float[MAXP];
    final int[] ptc = new int[MAXP];
    final boolean[] ptg = new boolean[MAXP];
    int pNext;
    final String[] popText = new String[MAXPOP];
    final float[] popX = new float[MAXPOP], popY = new float[MAXPOP], popL = new float[MAXPOP];
    int popNext;
    final float[] ringX = new float[MAXRING], ringL = new float[MAXRING];
    int ringNext;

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
        vA = new float[lv.vines.size()];
        vW = new float[lv.vines.size()];
        sprT = new float[lv.springs.size()];
        beX = new float[lv.beetles.size()];
        beDir = new float[lv.beetles.size()];
        beDead = new float[lv.beetles.size()];
        beAlive = new boolean[lv.beetles.size()];
        for (int i = 0; i < beX.length; i++) { beX[i] = lv.beetles.get(i)[0]; beDir[i] = (i & 1) == 0 ? 1 : -1; beAlive[i] = true; }
        spawnT = new float[lv.spawners.size()];
        spawnN = new int[lv.spawners.size()];
        for (int i = 0; i < spawnT.length; i++) spawnT[i] = 1.2f + i * 2.2f;
        gemsTotal = lv.gems.size();
        px = respawnX = lv.startX;
        py = respawnY = lv.startY;
        ground = true;
        inv = 1.5f;
        resetTail();
        updateLifts();
        System.arraycopy(liftY, 0, liftPrev, 0, liftY.length);
    }

    float riverY() { return lv.rows - 1; }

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
        updateVines(dt);
        for (int i = 0; i < sprT.length; i++) if (sprT[i] > 0) sprT[i] -= dt;
        if (attract) {
            updateSpawners(hdt);
            updateCogs(hdt);
            updateBeetles(hdt);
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
            bonus = Math.max(0, bonus - dt * 10f);
            updatePlayer(dt, in);
        }
        updateTail();
        updateSpawners(hdt);
        updateCogs(hdt);
        updateBeetles(hdt);
        if (!dead && !won) {
            hazards();
            pickups();
        }
        updateParticles(dt);
        if (shake > 0) shake = Math.max(0, shake - dt * 2.5f);
        if (inv > 0) inv -= dt;
        if (grabCd > 0) grabCd -= dt;
    }

    private void updateLifts() {
        for (int i = 0; i < liftY.length; i++) {
            float[] l = lv.lifts.get(i);
            liftPrev[i] = liftY[i];
            float s = 0.5f - 0.5f * (float) Math.cos(hazT * 6.2831853f / LIFT_PERIOD + l[3]);
            s = Math.max(0f, Math.min(1f, (s - 0.08f) / 0.84f));
            liftY[i] = l[2] + (l[1] - l[2]) * s;
        }
    }

    private void updateVines(float dt) {
        for (int i = 0; i < vA.length; i++) {
            boolean ridden = onVine == i;
            float acc = -(VINE_G / VINE_LEN) * (float) Math.sin(vA[i]) - (ridden ? 0.25f : 0.7f) * vW[i];
            if (!ridden) acc += 0.25f * (float) Math.sin(time * 0.9f + i * 2.3f);
            vW[i] += acc * dt;
            vA[i] += vW[i] * dt;
            if (vA[i] > 1.3f) { vA[i] = 1.3f; vW[i] = Math.min(0, vW[i]); }
            if (vA[i] < -1.3f) { vA[i] = -1.3f; vW[i] = Math.max(0, vW[i]); }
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
        else if (squash < 0) squash = Math.min(0, squash + dt * 4f);
        lean += ((onVine >= 0 ? 0 : pvx / WALK) - lean) * Math.min(1f, dt * 10f);
        idleT = (ground && Math.abs(pvx) < 0.2f) ? idleT + dt : 0;

        if (onVine >= 0) {
            int i = onVine;
            float[] v = lv.vines.get(i);
            vW[i] += ax * 2.6f * (float) Math.cos(vA[i]) * dt;
            float dy = (in.down ? 1 : 0) - (in.up ? 1 : 0);
            vineD = Math.max(1.5f, Math.min(VINE_LEN - 0.05f, vineD + dy * 1.6f * dt));
            float sn = (float) Math.sin(vA[i]), cs = (float) Math.cos(vA[i]);
            px = v[0] + vineD * sn;
            py = v[1] + vineD * cs + 0.78f;
            pvx = vW[i] * vineD * cs;
            pvy = -vW[i] * vineD * sn;
            if (ax != 0) face = ax > 0 ? 1 : -1;
            if (buffer > 0) {
                onVine = -1;
                grabCd = 0.5f;
                buffer = 0;
                jumpHeld = false;
                pvx *= 1.05f;
                pvy -= 6.2f;
                squash = -0.6f;
                snd.play(Synth.JUMP);
            }
            px = Math.max(0.3f, Math.min(lv.w - 0.3f, px));
            return;
        }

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

        // horizontal: quick start, short skid when reversing
        float target = ax * WALK;
        boolean reversing = ground && ax != 0 && pvx * ax < -0.5f;
        float acc = (ground ? (reversing ? 30f : 44f) : 26f) * dt;
        if (pvx < target) pvx = Math.min(target, pvx + acc);
        else if (pvx > target) pvx = Math.max(target, pvx - acc);
        if (reversing && rnd.nextFloat() < 0.3f) dust(px, py, 1);
        if (ax != 0) face = ax > 0 ? 1 : -1;
        px += pvx * dt;
        if (px < 0.3f) { px = 0.3f; pvx = 0; }
        if (px > lv.w - 0.3f) { px = lv.w - 0.3f; pvx = 0; }
        if (ground) {
            walkAnim += Math.abs(pvx) * dt;
            if (Math.abs(pvx) > 0.6f) {
                stepT -= dt;
                if (stepT <= 0) {
                    stepT = 0.2f;
                    if (Math.round(py) == lv.rows - 1 && liftIdx < 0) ring(px);
                }
            }
        }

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
        if (ground && liftIdx < 0) {
            for (int i = 0; i < sprT.length; i++) {
                float[] s = lv.springs.get(i);
                if (Math.abs(px - s[0]) < 0.45f && Math.abs(py - s[1]) < 0.05f) {
                    pvy = -SPRING_V;
                    ground = false;
                    jumpHeld = false;
                    coyote = 0;
                    buffer = 0;
                    sprT[i] = 0.6f;
                    squash = -1f;
                    snd.play(Synth.BOING);
                    host.haptic(1);
                    for (int k = 0; k < 8; k++) {
                        particle(s[0], s[1] - 0.3f, (rnd.nextFloat() - 0.5f) * 4f, -rnd.nextFloat() * 3f, 0.5f, 0.07f, Pal.CREAM, true);
                    }
                    break;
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
            dust(px, py, 3);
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
            if (grabCd <= 0 && tryGrabVine()) return;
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
                    if (pvy > 6f) {
                        snd.play(Synth.LAND);
                        squash = 0.8f;
                        if (Math.round(py) == lv.rows - 1 && liftIdx < 0) splash(px, py, 8);
                        else dust(px, py, 5);
                    }
                    pvy = 0;
                    ground = true;
                    jumpHeld = false;
                }
            }
            if (py > lv.rows + 3) { py = lv.rows + 3; hit(true); }
        }
    }

    private boolean tryGrabVine() {
        float cxp = px, cyp = py - 0.7f;
        for (int i = 0; i < vA.length; i++) {
            float[] v = lv.vines.get(i);
            float sn = (float) Math.sin(vA[i]), cs = (float) Math.cos(vA[i]);
            float rx = cxp - v[0], ry = cyp - v[1];
            float d = rx * sn + ry * cs;
            if (d < 1.2f || d > VINE_LEN + 0.2f) continue;
            float perp = Math.abs(rx * cs - ry * sn);
            if (perp > 0.42f) continue;
            onVine = i;
            vineD = Math.max(1.5f, Math.min(VINE_LEN - 0.05f, d));
            vW[i] += (pvx * cs - pvy * sn) / vineD * 0.85f;
            ground = false;
            climbing = false;
            jumpHeld = false;
            snd.play(Synth.GRAB);
            host.haptic(0);
            return true;
        }
        return false;
    }

    private void resetTail() {
        for (int i = 0; i < TAIL; i++) { tx[i] = tpx[i] = px - face * i * 0.1f; ty[i] = tpy[i] = py - 0.42f; }
    }

    /** The ringed tail is a small rope simulation that is gently pulled towards an upward curl. */
    private void updateTail() {
        float ax0 = px - face * 0.15f, ay0 = py - 0.40f;
        tx[0] = ax0; ty[0] = ay0;
        float seg = 0.1f, bx = ax0, by = ay0;
        for (int i = 1; i < TAIL; i++) {
            double ang = 0.25 + i * 0.27;
            bx += -face * seg * (float) Math.cos(ang);
            by += -seg * (float) Math.sin(ang);
            float vx = (tx[i] - tpx[i]) * 0.9f, vy = (ty[i] - tpy[i]) * 0.9f;
            tpx[i] = tx[i]; tpy[i] = ty[i];
            tx[i] += vx + (bx - tx[i]) * 0.07f;
            ty[i] += vy + (by - ty[i]) * 0.07f + 0.0012f;
        }
        for (int it = 0; it < 3; it++) {
            for (int i = 1; i < TAIL; i++) {
                float dx = tx[i] - tx[i - 1], dy = ty[i] - ty[i - 1];
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                if (d < 1e-4f) continue;
                float k = seg / d;
                tx[i] = tx[i - 1] + dx * k;
                ty[i] = ty[i - 1] + dy * k;
            }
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
                chops[k] = 0;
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
                else if (cx[i] > lv.w - r) { cx[i] = lv.w - r; cdir[i] = -1; bounce(i); }
                if (con[i] && !lv.plat((int) Math.floor(cx[i]), crow[i])) { cground[i] = false; cvy[i] = 0; chops[i] = 0; }
            } else {
                float prevB = cy[i] + r;
                float drift = cdir[i] * cspeed[i] * (chops[i] > 0 ? 0.75f : 0.2f) * hdt;
                cvy[i] = Math.min(16f, cvy[i] + G * hdt);
                cy[i] += cvy[i] * hdt;
                cx[i] += drift;
                crot[i] += drift / r * 57.3f;
                if (cx[i] < r) cx[i] = r;
                if (cx[i] > lv.w - r) cx[i] = lv.w - r;
                float newB = cy[i] + r;
                if (cvy[i] > 0) {
                    for (int rr = (int) Math.ceil(prevB - 1e-3f); rr <= (int) Math.floor(newB); rr++) {
                        if (!lv.plat((int) Math.floor(cx[i]), rr)) continue;
                        if (rr == lv.rows - 1) {
                            splash(cx[i], rr, 10);
                            if (!attract && Math.abs(rr - py) < 8f) snd.play(Synth.SPLASH);
                            con[i] = false;
                            break;
                        }
                        cy[i] = rr - r;
                        crow[i] = rr;
                        cbounce[i] = 0;
                        cscored[i] = false;
                        spark(cx[i], rr, 3);
                        if (cvy[i] > 7f && chops[i] < 2) {
                            // heavy landing: a low hop before it rolls on
                            cvy[i] = -cvy[i] * 0.34f;
                            chops[i]++;
                        } else {
                            cground[i] = true;
                            cvy[i] = 0;
                            if (lv.index >= 2 && chops[i] > 0 && rnd.nextFloat() < 0.2f) cdir[i] = -cdir[i];
                        }
                        break;
                    }
                }
                if (cy[i] > lv.rows + 2) con[i] = false;
            }
        }
    }

    private void bounce(int i) {
        cbounce[i]++;
        if (cbounce[i] >= 3) breakCog(i);
    }

    private void breakCog(int i) {
        con[i] = false;
        for (int k = 0; k < 7; k++) {
            particle(cx[i], cy[i], (rnd.nextFloat() - 0.5f) * 5f, -rnd.nextFloat() * 4f, 0.5f, 0.09f, Pal.TAUPE, true);
        }
        if (!attract && Math.abs(cy[i] - py) < 7f) snd.play(Synth.BREAK);
    }

    private void updateBeetles(float hdt) {
        for (int i = 0; i < beX.length; i++) {
            if (!beAlive[i]) { if (beDead[i] > 0) beDead[i] -= hdt; continue; }
            int row = (int) lv.beetles.get(i)[1];
            beX[i] += beDir[i] * 1.25f * hdt;
            float ahead = beX[i] + beDir[i] * 0.5f;
            if (ahead < 0.2f || ahead > lv.w - 0.2f || !lv.plat((int) Math.floor(ahead), row)) beDir[i] = -beDir[i];
        }
    }

    float pendAngle(int i) {
        return PEND_AMP * (float) Math.sin(hazT * PEND_W + lv.pendulums.get(i)[2]);
    }

    /** 0 idle, 1 warning, 2 spitting. */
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
        for (int i = 0; i < beX.length; i++) {
            if (!beAlive[i]) continue;
            float by = lv.beetles.get(i)[1];
            if (Math.abs(px - beX[i]) > 0.58f || py < by - 0.52f || py - 0.84f > by) continue;
            if (pvy > 1.5f && py < by - 0.2f) {
                beAlive[i] = false;
                beDead[i] = 0.6f;
                pvy = -9.2f;
                jumpHeld = true;
                ground = false;
                squash = -0.5f;
                addScore(200, beX[i], by - 1f);
                snd.play(Synth.STOMP);
                host.haptic(1);
                for (int k = 0; k < 10; k++) {
                    particle(beX[i], by - 0.2f, (rnd.nextFloat() - 0.5f) * 5f, -rnd.nextFloat() * 4f, 0.5f, 0.07f, Pal.CYAN, true);
                }
            } else {
                hit(false);
                return;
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
                if (rnd.nextFloat() < 0.6f) {
                    particle(v[0] + (rnd.nextFloat() - 0.5f) * 0.3f, v[1] - 0.6f, (rnd.nextFloat() - 0.5f) * 1.2f,
                            -6f - rnd.nextFloat() * 3f, 0.4f, 0.13f, rnd.nextBoolean() ? Pal.CYAN : Pal.WHITE, true);
                }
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
                popup("Gl\u00fchpilz leuchtet", c[0], c[1] - 1.6f);
            }
        }
        if (Math.abs(px - lv.goalX) < 0.8f && Math.abs(py - lv.goalY) < 0.8f && (ground || climbing)) {
            won = true;
            winT = 0;
            slowOn = false;
            pvx = 0;
            snd.play(Synth.CLEAR);
            host.haptic(1);
            for (int k = 0; k < 36; k++) {
                particle(lv.goalX, lv.goalY - 0.9f, (rnd.nextFloat() - 0.5f) * 8f, (rnd.nextFloat() - 0.7f) * 8f, 1.2f, 0.09f,
                        k % 2 == 0 ? Pal.ORANGE : Pal.CREAM, true);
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
        onVine = -1;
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
        onVine = -1;
        inv = 2.6f;
        buffer = 0;
        resetTail();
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

    private void ring(float x) {
        ringX[ringNext] = x;
        ringL[ringNext] = 1f;
        ringNext = (ringNext + 1) % MAXRING;
    }

    private void splash(float x, float y, int n) {
        ring(x);
        for (int k = 0; k < n; k++) {
            particle(x + (rnd.nextFloat() - 0.5f) * 0.4f, y, (rnd.nextFloat() - 0.5f) * 3.5f, -1.5f - rnd.nextFloat() * 4.5f, 0.55f, 0.07f,
                    k % 3 == 0 ? Pal.WHITE : Pal.CYAN, true);
        }
    }

    private void dust(float x, float y, int n) {
        for (int k = 0; k < n; k++) {
            particle(x, y - 0.05f, (rnd.nextFloat() - 0.5f) * 3f, -rnd.nextFloat() * 1.2f, 0.35f, 0.08f, Pal.CREAM, false);
        }
    }

    private void spark(float x, float y, int n) {
        for (int k = 0; k < n; k++) {
            particle(x, y - 0.05f, (rnd.nextFloat() - 0.5f) * 4f, -rnd.nextFloat() * 2.5f, 0.3f, 0.05f, Pal.CREAM, true);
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
        for (int i = 0; i < MAXRING; i++) if (ringL[i] > 0) ringL[i] -= dt * 1.3f;
    }
}
