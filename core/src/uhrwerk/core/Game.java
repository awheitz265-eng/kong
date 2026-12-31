package uhrwerk.core;

/**
 * UHRWERK - Aufstieg im Glockenturm. Game states, screen layout (cover screen, unfolded, tabletop posture),
 * touch controls and HUD. The platform shell forwards input and calls frame() once per display frame.
 */
public final class Game {
    public static final int K_LEFT = 0, K_RIGHT = 1, K_UP = 2, K_DOWN = 3, K_JUMP = 4, K_SLOW = 5, K_PAUSE = 6, K_OK = 7;
    private static final int S_TITLE = 0, S_PLAY = 1, S_PAUSE = 2, S_CLEAR = 3, S_OVER = 4, S_END = 5;
    private static final int M_BELOW = 0, M_SIDES = 1, M_OVERLAY = 2;
    private static final int B_START = 1, B_RESUME = 2, B_RESTART = 3, B_SOUND = 4, B_TITLE = 5, B_NEXT = 6, B_AGAIN = 7, B_LOOP = 8;
    private static final float STEP = 1f / 120f, MIN_VIS = 9.5f, MAX_VIS = 20f;

    public final Synth synth;
    private final Host host;
    private final Level[] levels = Levels.build();
    private World world;
    private World backdrop;
    private int state = S_TITLE, levelIdx, loop, best;
    private float stateT, acc, time, camY;
    private int tallyBonus, tallyGems;
    private boolean newBest;

    private final Input in = new Input();
    private final boolean[] keys = new boolean[8];
    private float axX, axY;

    // layout (pixels)
    private int w = 1080, h = 1920, inL, inT, inR, inB, hingeT = -1, hingeB = -1;
    private float dp = 2.6f, scale, playX, playY, playW, playH, visH;
    private int mode;
    private float padX, padY, padR, jumpX, jumpY, jumpR, slowX, slowY, slowR, pauseX, pauseY, pauseR, hudY;

    // touch
    private final int[] pid = new int[10];
    private final int[] prole = new int[10]; // 0 free, 1 pad, 2 jump, 3 other
    private float padOX, padOY, padDX, padDY;
    private boolean padHeld, padFloat, touchJump;

    // menu buttons
    private final float[] bx = new float[5], by = new float[5], bw = new float[5], bh = new float[5];
    private final int[] bid = new int[5];
    private final String[] blabel = new String[5];
    private int bcount;

    private String scoreText = "0";
    private int scoreShown = -1;

    public Game(Host host) {
        this.host = host;
        synth = new Synth(48000);
        best = host.loadInt("best", 0);
        synth.setEnabled(host.loadInt("sound", 1) == 1);
        java.util.Arrays.fill(pid, -1);
        backdrop = new World(levels[0], synth, host, 0);
        backdrop.attract = true;
        layout();
    }

    // ------------------------------------------------------------- platform API

    public boolean isPlaying() { return state == S_PLAY; }
    public boolean isAtTitle() { return state == S_TITLE; }

    /** Size in pixels, density (px per dp), safe insets, and the hinge band of a half-opened fold (-1 if none). */
    public void resize(int w, int h, float density, int inL, int inT, int inR, int inB, int hingeTop, int hingeBottom) {
        boolean changed = w != this.w || h != this.h || hingeTop != this.hingeT;
        this.w = Math.max(1, w); this.h = Math.max(1, h); this.dp = density;
        this.inL = inL; this.inT = inT; this.inR = inR; this.inB = inB;
        this.hingeT = hingeTop; this.hingeB = hingeBottom;
        layout();
        if (changed) { pointerCancelAll(); pause(); }
    }

    public void pause() {
        if (state == S_PLAY) { state = S_PAUSE; stateT = 0; synth.music(false, levelIdx); buildButtons(); }
    }

    /** Back gesture: returns true if the game consumed it. */
    public boolean back() {
        if (state == S_PLAY) { pause(); return true; }
        if (state == S_PAUSE) { state = S_PLAY; synth.music(true, levelIdx); return true; }
        if (state != S_TITLE) { toTitle(); return true; }
        return false;
    }

    public void key(int code, boolean down) {
        if (code < 0 || code >= keys.length) return;
        boolean was = keys[code];
        keys[code] = down;
        if (!down || was) return;
        if (state == S_PLAY) {
            if (code == K_JUMP) in.jumpPressed = true;
            else if (code == K_SLOW) in.slowPressed = true;
            else if (code == K_PAUSE) pause();
        } else if (code == K_JUMP || code == K_OK) {
            if (stateT > 0.4f && bcount > 0) press(bid[0]);
        } else if (code == K_PAUSE && state == S_PAUSE) {
            press(B_RESUME);
        }
    }

    public void axis(float x, float y) { axX = x; axY = y; }

    public void pointerDown(int id, float x, float y) {
        if (state != S_PLAY) {
            if (stateT < 0.35f) return;
            for (int i = 0; i < bcount; i++) {
                if (x >= bx[i] && x <= bx[i] + bw[i] && y >= by[i] && y <= by[i] + bh[i]) { press(bid[i]); return; }
            }
            return;
        }
        int slot = -1;
        for (int i = 0; i < pid.length; i++) if (pid[i] < 0) { slot = i; break; }
        if (slot < 0) return;
        pid[slot] = id;
        if (dist(x, y, pauseX, pauseY) < pauseR * 1.7f) { prole[slot] = 3; pause(); return; }
        if (dist(x, y, slowX, slowY) < slowR * 1.35f) { prole[slot] = 3; in.slowPressed = true; host.haptic(0); return; }
        if (x < w * 0.5f) {
            if (padHeld) { prole[slot] = 3; return; }
            prole[slot] = 1;
            padHeld = true;
            padFloat = dist(x, y, padX, padY) > padR * 1.3f;
            padOX = padFloat ? x : padX;
            padOY = padFloat ? y : padY;
            padDX = x - padOX;
            padDY = y - padOY;
        } else {
            prole[slot] = 2;
            touchJump = true;
            in.jumpPressed = true;
        }
    }

    public void pointerMove(int id, float x, float y) {
        for (int i = 0; i < pid.length; i++) {
            if (pid[i] == id && prole[i] == 1) {
                padDX = x - padOX;
                padDY = y - padOY;
                // let a floating stick follow the thumb when it drifts far
                float d = (float) Math.sqrt(padDX * padDX + padDY * padDY), max = padR * 1.6f;
                if (padFloat && d > max) {
                    padOX += padDX * (d - max) / d;
                    padOY += padDY * (d - max) / d;
                    padDX = x - padOX;
                    padDY = y - padOY;
                }
            }
        }
    }

    public void pointerUp(int id) {
        for (int i = 0; i < pid.length; i++) {
            if (pid[i] != id) continue;
            if (prole[i] == 1) { padHeld = false; padDX = padDY = 0; }
            if (prole[i] == 2) {
                touchJump = false;
                for (int k = 0; k < pid.length; k++) if (k != i && pid[k] >= 0 && prole[k] == 2) touchJump = true;
            }
            pid[i] = -1;
            prole[i] = 0;
        }
    }

    public void pointerCancelAll() {
        java.util.Arrays.fill(pid, -1);
        java.util.Arrays.fill(prole, 0);
        padHeld = false;
        touchJump = false;
        padDX = padDY = 0;
    }

    /** Advance the simulation by dt seconds and draw one frame. */
    public void frame(double dtSeconds, Gfx g) {
        float dt = (float) Math.min(0.1, Math.max(0, dtSeconds));
        time += dt;
        stateT += dt;
        acc += dt;
        int guard = 0;
        while (acc >= STEP && guard++ < 16) {
            acc -= STEP;
            update(STEP);
        }
        if (guard >= 16) acc = 0;
        render(g);
    }

    // ------------------------------------------------------------------ logic

    private void update(float dt) {
        if (state == S_PLAY) {
            float sx = padHeld ? padDX : 0, sy = padHeld ? padDY : 0;
            boolean horiz = Math.abs(sx) > padR * 0.22f && Math.abs(sx) > Math.abs(sy) * 0.45f;
            boolean vert = Math.abs(sy) > padR * 0.38f && Math.abs(sy) > Math.abs(sx) * 0.7f;
            in.left = keys[K_LEFT] || axX < -0.4f || (horiz && sx < 0);
            in.right = keys[K_RIGHT] || axX > 0.4f || (horiz && sx > 0);
            in.up = keys[K_UP] || axY < -0.5f || (vert && sy < 0);
            in.down = keys[K_DOWN] || axY > 0.5f || (vert && sy > 0);
            in.jump = keys[K_JUMP] || touchJump;
            world.step(dt, in);
            in.jumpPressed = false;
            in.slowPressed = false;
            synth.setTempo(1f - 0.4f * world.slowBlend);
            float target = clampCam(world.py - visH * 0.58f, world.lv);
            camY += (target - camY) * Math.min(1f, dt * 5f);
            if (world.gameOver) {
                state = S_OVER; stateT = 0;
                synth.music(false, levelIdx);
                saveBest(world.score);
                buildButtons();
            } else if (world.won && world.winT > 1.9f) {
                tallyBonus = ((int) world.bonus / 10) * 10 + world.lives * 200;
                tallyGems = world.gemsGot;
                if (world.gemsGot == world.gemsTotal) tallyBonus += 500;
                world.score += tallyBonus;
                saveBest(world.score);
                synth.music(false, levelIdx);
                if (levelIdx == levels.length - 1) { state = S_END; synth.play(Synth.BELL); }
                else state = S_CLEAR;
                stateT = 0;
                buildButtons();
            }
        } else if (state == S_TITLE) {
            backdrop.step(dt, in);
            float span = backdrop.lv.rows - visH;
            camY = clampCam(span * (0.5f + 0.5f * (float) Math.sin(time * 0.12f - 1.57f)), backdrop.lv);
        } else if (state == S_END) {
            if (stateT > 1.4f && stateT - dt <= 1.4f) synth.play(Synth.BELL);
            if (stateT > 2.8f && stateT - dt <= 2.8f) synth.play(Synth.BELL);
        }
    }

    private float clampCam(float y, Level lv) {
        return Math.max(0f, Math.min(lv.rows - visH, y));
    }

    private void saveBest(int score) {
        newBest = score > best;
        if (newBest) { best = score; host.saveInt("best", best); }
    }

    private void startLevel(int idx, int lives, int score) {
        levelIdx = idx;
        world = new World(levels[idx], synth, host, loop);
        world.lives = lives;
        world.score = score;
        camY = clampCam(world.py - visH * 0.58f, world.lv);
        state = S_PLAY;
        stateT = 0;
        pointerCancelAll();
        synth.music(true, idx);
        synth.setTempo(1f);
    }

    private void toTitle() {
        state = S_TITLE;
        stateT = 0;
        world = null;
        synth.music(false, 0);
        buildButtons();
    }

    private void press(int id) {
        synth.play(Synth.CLICK);
        host.haptic(0);
        switch (id) {
            case B_START: loop = 0; startLevel(0, 3, 0); break;
            case B_RESUME: state = S_PLAY; synth.music(true, levelIdx); pointerCancelAll(); break;
            case B_RESTART: startLevel(levelIdx, Math.max(world.lives, 1), 0); break;
            case B_SOUND: {
                boolean on = !synth.isEnabled();
                synth.setEnabled(on);
                host.saveInt("sound", on ? 1 : 0);
                buildButtons();
                break;
            }
            case B_TITLE: toTitle(); break;
            case B_NEXT: startLevel(levelIdx + 1, Math.min(5, world.lives), world.score); break;
            case B_AGAIN: loop = 0; startLevel(0, 3, 0); break;
            case B_LOOP: loop++; startLevel(0, Math.min(5, world.lives + 1), world.score); break;
            default: break;
        }
    }

    // ----------------------------------------------------------------- layout

    private void layout() {
        boolean tabletop = hingeT > h * 0.25f && hingeB < h * 0.75f;
        float areaH = tabletop ? hingeT : h;
        scale = Math.min(w / (float) Level.W, areaH / MIN_VIS);
        visH = Math.min(areaH / scale, MAX_VIS);
        playW = Level.W * scale;
        playH = visH * scale;
        playX = (w - playW) / 2f;
        playY = 0;
        float sx0 = inL, sx1 = w - inR, sy1 = h - inB;
        float R = 74f * dp;
        float below = sy1 - playH, side = playX - Math.max(inL, inR);
        if (tabletop) {
            mode = M_BELOW;
            below = sy1 - hingeB;
        } else if (below > R * 2.5f) mode = M_BELOW;
        else if (side > R * 1.5f) mode = M_SIDES;
        else mode = M_OVERLAY;

        if (mode == M_BELOW) {
            float top = tabletop ? hingeB : playH;
            padR = Math.min(R, below * 0.36f);
            padY = top + below * 0.5f;
            padX = Math.max(sx0 + padR * 1.5f, w * 0.24f);
            jumpR = padR * 0.66f;
            jumpX = Math.min(sx1 - jumpR * 1.5f, w * 0.80f);
            jumpY = padY + jumpR * 0.45f;
            slowR = padR * 0.44f;
            slowX = jumpX - jumpR * 1.75f;
            slowY = jumpY - jumpR * 1.2f;
        } else if (mode == M_SIDES) {
            padR = Math.min(R, side * 0.42f);
            padX = (inL + playX) / 2f;
            padY = h * 0.62f;
            jumpR = padR * 0.66f;
            jumpX = (playX + playW + w - inR) / 2f;
            jumpY = h * 0.68f;
            slowR = padR * 0.44f;
            slowX = jumpX;
            slowY = jumpY - jumpR * 2.5f;
        } else {
            padR = R * 0.92f;
            padX = sx0 + padR * 1.45f;
            padY = sy1 - padR * 1.5f;
            jumpR = padR * 0.66f;
            jumpX = sx1 - jumpR * 1.7f;
            jumpY = sy1 - jumpR * 1.9f;
            slowR = padR * 0.44f;
            slowX = jumpX - jumpR * 1.85f;
            slowY = jumpY - jumpR * 1.25f;
        }
        pauseR = 19f * dp;
        hudY = inT + 34f * dp;
        pauseX = Math.min(sx1, playX + playW) - 30f * dp;
        pauseY = hudY - 8f * dp;
        if (world != null) camY = clampCam(camY, world.lv);
        buildButtons();
    }

    private void buildButtons() {
        bcount = 0;
        float bwid = Math.min(w * 0.7f, 300f * dp), bhei = 54f * dp, gap = 14f * dp;
        float cx = w / 2f, areaH = hingeT > h * 0.25f && hingeB < h * 0.75f ? hingeT : h;
        float y;
        switch (state) {
            case S_TITLE:
                y = areaH * 0.66f;
                button(B_START, "Spiel starten", cx, y, bwid, bhei);
                button(B_SOUND, synth.isEnabled() ? "Ton: an" : "Ton: aus", cx, y + bhei + gap, bwid, bhei);
                break;
            case S_PAUSE:
                y = areaH * 0.42f;
                button(B_RESUME, "Weiter", cx, y, bwid, bhei);
                button(B_RESTART, "Stockwerk neu starten", cx, y + (bhei + gap), bwid, bhei);
                button(B_SOUND, synth.isEnabled() ? "Ton: an" : "Ton: aus", cx, y + 2 * (bhei + gap), bwid, bhei);
                button(B_TITLE, "Zum Titel", cx, y + 3 * (bhei + gap), bwid, bhei);
                break;
            case S_CLEAR:
                button(B_NEXT, "Weiter nach oben", cx, areaH * 0.68f, bwid, bhei);
                break;
            case S_OVER:
                y = areaH * 0.6f;
                button(B_AGAIN, "Nochmal", cx, y, bwid, bhei);
                button(B_TITLE, "Zum Titel", cx, y + bhei + gap, bwid, bhei);
                break;
            case S_END:
                y = areaH * 0.68f;
                button(B_LOOP, "Neue Runde (schneller)", cx, y, bwid, bhei);
                button(B_TITLE, "Zum Titel", cx, y + bhei + gap, bwid, bhei);
                break;
            default: break;
        }
    }

    private void button(int id, String label, float cx, float y, float bwid, float bhei) {
        bid[bcount] = id; blabel[bcount] = label;
        bx[bcount] = cx - bwid / 2f; by[bcount] = y; bw[bcount] = bwid; bh[bcount] = bhei;
        bcount++;
    }

    // ----------------------------------------------------------------- render

    private void render(Gfx g) {
        g.alpha(1f);
        g.vgrad(0, 0, w, h, Pal.mix(Pal.INK, Pal.SLATE, 0.35f), Pal.INK);
        World shown = world != null ? world : backdrop;
        float shakeX = 0, shakeY = 0;
        if (shown.shake > 0) {
            shakeX = (float) Math.sin(time * 91f) * shown.shake * 0.12f;
            shakeY = (float) Math.cos(time * 77f) * shown.shake * 0.12f;
        }
        g.save();
        g.clipRect(playX, playY, playW, playH);
        g.translate(playX, playY);
        g.scale(scale, scale);
        g.translate(shakeX, shakeY - camY);
        Draw.world(g, shown, camY, visH, world != null);
        g.restore();

        // frame of the tower outside the playfield
        if (playX > 1f) {
            g.rect(playX - 5f * dp, 0, 5f * dp, playH, Pal.mix(Pal.TAUPE, Pal.INK, 0.55f));
            g.rect(playX + playW, 0, 5f * dp, playH, Pal.mix(Pal.TAUPE, Pal.INK, 0.55f));
        }
        if (playH < h - 1f) g.rect(0, playH, w, 4f * dp, Pal.mix(Pal.TAUPE, Pal.INK, 0.55f));

        if (world != null) {
            if (world.slowBlend > 0.01f) {
                g.rect(playX, playY, playW, playH, Pal.a(Pal.CYAN, 0.10f * world.slowBlend));
                float bar = 10f * dp * world.slowBlend;
                g.rect(playX, playY, playW, bar, Pal.a(Pal.INK, 0.5f));
                g.rect(playX, playY + playH - bar, playW, bar, Pal.a(Pal.INK, 0.5f));
            }
            popups(g);
            hud(g);
        }
        if (state == S_PLAY) {
            controls(g, 1f);
            if (stateT < 2.4f) banner(g);
        } else {
            if (world != null) controls(g, 0.35f);
            overlay(g);
        }
    }

    private void popups(Gfx g) {
        for (int i = 0; i < World.MAXPOP; i++) {
            if (world.popL[i] <= 0) continue;
            float x = playX + world.popX[i] * scale, y = playY + (world.popY[i] - camY) * scale;
            if (y < 0 || y > playH) continue;
            g.alpha(Math.min(1f, world.popL[i] * 2f));
            g.text(world.popText[i], x, y, 17f * dp, Pal.CREAM, 1, true);
        }
        g.alpha(1f);
    }

    private void hud(Gfx g) {
        float left = Math.max(playX, inL) + 16f * dp;
        g.vgrad(playX, 0, playW, hudY + 26f * dp, Pal.a(Pal.INK, 0.75f), Pal.a(Pal.INK, 0f));
        if (world.score != scoreShown) { scoreShown = world.score; scoreText = String.valueOf(scoreShown); }
        g.text(scoreText, left, hudY, 26f * dp, Pal.WHITE, 0, true);
        g.text(world.lv.name, left, hudY + 18f * dp, 12f * dp, Pal.CYAN, 0, false);
        // lives as small lanterns
        float lx = pauseX - pauseR - 22f * dp;
        for (int i = 0; i < Math.max(3, world.lives); i++) {
            boolean on = i < world.lives;
            float x = lx - i * 20f * dp, y = hudY - 9f * dp;
            if (on) g.glow(x, y, 14f * dp, Pal.a(Pal.ORANGE, 0.5f));
            g.circle(x, y, 6.5f * dp, on ? Pal.ORANGE : Pal.a(Pal.TAUPE, 0.45f));
            if (on) g.circle(x - 1.5f * dp, y - 1.5f * dp, 2.2f * dp, Pal.CREAM);
        }
        // pause
        g.circle(pauseX, pauseY, pauseR, Pal.a(Pal.SLATE, 0.8f));
        g.ring(pauseX, pauseY, pauseR, 1.5f * dp, Pal.a(Pal.CYAN, 0.7f));
        g.rrect(pauseX - 6f * dp, pauseY - 7f * dp, 4f * dp, 14f * dp, 1.5f * dp, Pal.WHITE);
        g.rrect(pauseX + 2f * dp, pauseY - 7f * dp, 4f * dp, 14f * dp, 1.5f * dp, Pal.WHITE);
    }

    private void banner(Gfx g) {
        float a = stateT < 0.3f ? stateT / 0.3f : stateT > 1.9f ? Math.max(0f, (2.4f - stateT) / 0.5f) : 1f;
        float cy = playH * 0.3f;
        g.alpha(a);
        g.rect(playX, cy - 44f * dp, playW, 76f * dp, Pal.a(Pal.INK, 0.7f));
        g.text("STOCKWERK " + (levelIdx + 1) + " VON " + levels.length, w / 2f, cy - 16f * dp, 13f * dp, Pal.CYAN, 1, true);
        g.text(world.lv.name, w / 2f, cy + 16f * dp, 30f * dp, Pal.WHITE, 1, true);
        g.alpha(1f);
    }

    private void controls(Gfx g, float alpha) {
        float ox = padHeld ? padOX : padX, oy = padHeld ? padOY : padY;
        float base = (mode == M_OVERLAY ? 0.5f : 0.85f) * alpha;
        g.alpha(base);
        g.circle(ox, oy, padR, Pal.a(Pal.SLATE, 0.75f));
        g.ring(ox, oy, padR, 2f * dp, Pal.a(Pal.CYAN, 0.8f));
        arrow(g, ox - padR * 0.6f, oy, 180, in.left);
        arrow(g, ox + padR * 0.6f, oy, 0, in.right);
        arrow(g, ox, oy - padR * 0.6f, 270, in.up);
        arrow(g, ox, oy + padR * 0.6f, 90, in.down);
        if (padHeld) {
            float d = (float) Math.sqrt(padDX * padDX + padDY * padDY), k = d > padR * 0.55f ? padR * 0.55f / d : 1f;
            g.circle(ox + padDX * k, oy + padDY * k, padR * 0.3f, Pal.a(Pal.CYAN, 0.75f));
        } else {
            g.circle(ox, oy, padR * 0.22f, Pal.a(Pal.CYAN, 0.35f));
        }
        // jump
        g.circle(jumpX, jumpY, jumpR, touchJump ? Pal.ORANGE : Pal.a(Pal.ORANGE, 0.82f));
        g.ring(jumpX, jumpY, jumpR, 2f * dp, Pal.CREAM);
        P6[0] = jumpX; P6[1] = jumpY - jumpR * 0.42f; P6[2] = jumpX + jumpR * 0.4f; P6[3] = jumpY + jumpR * 0.1f;
        P6[4] = jumpX - jumpR * 0.4f; P6[5] = jumpY + jumpR * 0.1f;
        g.poly(P6, 3, Pal.WHITE);
        g.rrect(jumpX - jumpR * 0.13f, jumpY + jumpR * 0.05f, jumpR * 0.26f, jumpR * 0.34f, 2f, Pal.WHITE);
        // slow motion with charge ring
        float charge = world != null ? world.slow : 0f;
        boolean ready = charge >= 0.2f, on = world != null && world.slowOn;
        g.circle(slowX, slowY, slowR, on ? Pal.CYAN : Pal.a(Pal.SLATE, 0.85f));
        g.ring(slowX, slowY, slowR, 2f * dp, Pal.a(Pal.TAUPE, 0.8f));
        if (charge > 0.005f) g.arc(slowX, slowY, slowR, -90, 360f * charge, 4f * dp, ready ? Pal.CYAN : Pal.a(Pal.CYAN, 0.5f));
        int ic = on ? Pal.INK : ready ? Pal.WHITE : Pal.a(Pal.WHITE, 0.4f);
        g.ring(slowX, slowY, slowR * 0.42f, 2f * dp, ic);
        g.line(slowX, slowY, slowX, slowY - slowR * 0.28f, 2f * dp, ic);
        g.line(slowX, slowY, slowX + slowR * 0.2f, slowY, 2f * dp, ic);
        g.alpha(1f);
    }

    private final float[] P6 = new float[6];

    private void arrow(Gfx g, float x, float y, float deg, boolean active) {
        float s = padR * 0.17f;
        g.save();
        g.translate(x, y);
        g.rotate(deg);
        P6[0] = s; P6[1] = 0; P6[2] = -s * 0.7f; P6[3] = -s; P6[4] = -s * 0.7f; P6[5] = s;
        g.poly(P6, 3, active ? Pal.ORANGE : Pal.a(Pal.WHITE, 0.75f));
        g.restore();
    }

    private void overlay(Gfx g) {
        float a = Math.min(1f, stateT * 4f);
        float areaH = hingeT > h * 0.25f && hingeB < h * 0.75f ? hingeT : h;
        float cx = w / 2f;
        g.alpha(a);
        g.rect(0, 0, w, h, Pal.a(Pal.INK, state == S_TITLE ? 0.74f : 0.76f));
        switch (state) {
            case S_TITLE: {
                float ty = areaH * 0.30f;
                float big = Math.min(64f * dp, w * 0.15f);
                // emblem: a cog with the climber inside
                float ey = ty - big * 1.35f, er = big * 0.62f;
                g.glow(cx, ey, er * 2.4f, Pal.a(Pal.ORANGE, 0.25f));
                g.save();
                g.translate(cx, ey);
                g.rotate(time * 20f);
                for (int k = 0; k < 12; k++) {
                    g.rotate(30);
                    g.rrect(-er * 0.13f, er * 0.92f, er * 0.26f, er * 0.3f, er * 0.05f, Pal.TAUPE);
                }
                g.restore();
                g.circle(cx, ey, er, Pal.TAUPE);
                g.circle(cx, ey, er * 0.8f, Pal.BLUE);
                g.save();
                g.translate(cx, ey + er * 0.55f);
                g.scale(er * 1.05f, er * 1.05f);
                Draw.figure(g, false, true, time, true, 0);
                g.restore();
                g.text("UHRWERK", cx, ty, big, Pal.WHITE, 1, true);
                g.text("Aufstieg im Glockenturm", cx, ty + big * 0.52f, big * 0.3f, Pal.CYAN, 1, false);
                String l1 = "Die Turmuhr steht still. Klettere durch sechs Stockwerke";
                float ts = Math.min(15f * dp, 15f * dp * (w * 0.86f) / g.textWidth(l1, 15f * dp, false));
                g.text(l1, cx, areaH * 0.5f, ts, Pal.CREAM, 1, false);
                g.text("nach oben und zieh das Uhrwerk wieder auf.", cx, areaH * 0.5f + ts * 1.45f, ts, Pal.CREAM, 1, false);
                if (best > 0) g.text("Rekord  " + best, cx, areaH * 0.6f, 16f * dp, Pal.ORANGE, 1, true);
                break;
            }
            case S_PAUSE:
                g.text("Pause", cx, areaH * 0.3f, 44f * dp, Pal.WHITE, 1, true);
                g.text(world.lv.name + "  \u00b7  " + world.score + " Punkte", cx, areaH * 0.3f + 30f * dp, 15f * dp, Pal.CYAN, 1, false);
                break;
            case S_CLEAR:
                g.text("Stockwerk geschafft!", cx, areaH * 0.3f, 34f * dp, Pal.WHITE, 1, true);
                g.text(world.lv.name, cx, areaH * 0.3f + 28f * dp, 15f * dp, Pal.CYAN, 1, false);
                g.text("Saphire  " + tallyGems + " / " + world.gemsTotal, cx, areaH * 0.45f, 18f * dp, Pal.CREAM, 1, false);
                g.text("Bonus  +" + tallyBonus, cx, areaH * 0.45f + 28f * dp, 18f * dp, Pal.CREAM, 1, false);
                g.text(world.score + " Punkte", cx, areaH * 0.45f + 66f * dp, 26f * dp, Pal.ORANGE, 1, true);
                break;
            case S_OVER:
                g.text("Die Uhr bleibt stehen", cx, areaH * 0.3f, 34f * dp, Pal.WHITE, 1, true);
                g.text("Stockwerk " + (levelIdx + 1) + "  \u00b7  " + world.lv.name, cx, areaH * 0.3f + 28f * dp, 15f * dp, Pal.CYAN, 1, false);
                g.text(world.score + " Punkte", cx, areaH * 0.45f, 28f * dp, Pal.ORANGE, 1, true);
                g.text(newBest ? "Neuer Rekord!" : "Rekord  " + best, cx, areaH * 0.45f + 30f * dp, 16f * dp, Pal.CREAM, 1, false);
                break;
            case S_END: {
                // the clock face runs again
                float cy = areaH * 0.27f, r = Math.min(areaH * 0.14f, w * 0.2f);
                g.glow(cx, cy, r * 2.2f, Pal.a(Pal.ORANGE, 0.35f));
                g.circle(cx, cy, r, Pal.CREAM);
                g.ring(cx, cy, r, r * 0.09f, Pal.TAUPE);
                for (int k = 0; k < 12; k++) {
                    double an = k * Math.PI / 6;
                    g.line(cx + (float) Math.sin(an) * r * 0.78f, cy - (float) Math.cos(an) * r * 0.78f,
                            cx + (float) Math.sin(an) * r * 0.9f, cy - (float) Math.cos(an) * r * 0.9f, r * 0.04f, Pal.SLATE);
                }
                double hm = stateT * 1.6, hh = stateT * 0.133;
                g.line(cx, cy, cx + (float) Math.sin(hh) * r * 0.5f, cy - (float) Math.cos(hh) * r * 0.5f, r * 0.08f, Pal.SLATE);
                g.line(cx, cy, cx + (float) Math.sin(hm) * r * 0.74f, cy - (float) Math.cos(hm) * r * 0.74f, r * 0.05f, Pal.BLUE);
                g.circle(cx, cy, r * 0.07f, Pal.ORANGE);
                g.text("Die Turmuhr l\u00e4uft wieder!", cx, areaH * 0.5f, 32f * dp, Pal.WHITE, 1, true);
                g.text(world.score + " Punkte" + (newBest ? "  \u00b7  neuer Rekord" : ""), cx, areaH * 0.5f + 34f * dp, 20f * dp, Pal.ORANGE, 1, true);
                g.text("Runde " + (loop + 1) + " geschafft", cx, areaH * 0.5f + 60f * dp, 14f * dp, Pal.CYAN, 1, false);
                break;
            }
            default: break;
        }
        for (int i = 0; i < bcount; i++) {
            boolean primary = i == 0;
            g.rrect(bx[i], by[i], bw[i], bh[i], bh[i] * 0.5f, primary ? Pal.ORANGE : Pal.a(Pal.SLATE, 0.95f));
            if (!primary) g.rrect(bx[i], by[i], bw[i], 2f * dp, 1f, Pal.a(Pal.CYAN, 0.0f));
            g.text(blabel[i], bx[i] + bw[i] / 2f, by[i] + bh[i] * 0.5f + 6.5f * dp, 18f * dp, Pal.WHITE, 1, true);
        }
        g.alpha(1f);
    }

    private static float dist(float x1, float y1, float x2, float y2) {
        float dx = x1 - x2, dy = y1 - y2;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    // ------------------------------------------------------- test/preview hooks

    /** Jump straight into a level (used by the desktop preview and tests). */
    public void debugStart(int level) { loop = 0; startLevel(level, 3, 0); }
    public float debugPlayerX() { return world == null ? 0 : world.px; }
    public float debugPlayerY() { return world == null ? 0 : world.py; }
    public int debugState() { return state; }
    World debugWorld() { return world; }
}
