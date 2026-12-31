package uhrwerk.core;

import java.util.*;

/**
 * Headless checks: map sanity, hazard clearances, a route-following bot that climbs every level with the real
 * physics (hazards switched off), cog flow, and random-input fuzzing of the whole game.
 */
public final class SimTest {
    static int fails;

    static final class NullGfx implements Gfx {
        public void save() {} public void restore() {} public void translate(float x, float y) {} public void scale(float a, float b) {}
        public void rotate(float d) {} public void clipRect(float x, float y, float w, float h) {} public void alpha(float a) {}
        public void rect(float x, float y, float w, float h, int c) {} public void rrect(float x, float y, float w, float h, float r, int c) {}
        public void circle(float x, float y, float r, int c) {} public void ellipse(float x, float y, float a, float b, int c) {}
        public void gradLinear(float a, float b, float c, float d, int e, int f) {} public void gradRadial(float a, float b, float c, int d, int e) {} public void gradOff() {}
        public void spriteBegin(int id, int w, int h) {} public void spriteEnd() {} public void sprite(int id, float x, float y, float w, float h) {} public void ring(float x, float y, float r, float w, int c) {}
        public void line(float a, float b, float c, float d, float w, int col) {} public void poly(float[] xy, int n, int c) {}
        public void arc(float x, float y, float r, float s, float sw, float w, int c) {} public void vgrad(float x, float y, float w, float h, int t, int b) {}
        public void glow(float x, float y, float r, int c) {} public void text(String s, float x, float y, float size, int c, int al, boolean b) {}
        public float textWidth(String s, float size, boolean b) { return s.length() * size * 0.5f; }
    }

    public static final class MemHost implements Host {
        final HashMap<String, Integer> m = new HashMap<>();
        public int loadInt(String k, int d) { return m.getOrDefault(k, d); }
        public void saveInt(String k, int v) { m.put(k, v); }
        public void haptic(int kind) {}
    }

    static void check(boolean ok, String msg) {
        if (!ok) { fails++; System.out.println("FAIL  " + msg); }
    }

    // ---- route graph: node = r*64+c for a floor cell, LIFT+i*2+(0 top,1 bottom) for a lift stop
    static final int LIFT = 100000;
    static int cell(int c, int r) { return r * 64 + c; }

    static Map<Integer, List<Integer>> graph(Level lv) {
        Map<Integer, List<Integer>> g = new HashMap<>();
        for (int r = 0; r < lv.rows; r++) for (int c = 0; c < lv.w; c++) {
            if (!lv.plat(c, r)) continue;
            List<Integer> e = g.computeIfAbsent(cell(c, r), k -> new ArrayList<>());
            for (int d = -1; d <= 1; d += 2) {
                if (lv.plat(c + d, r)) e.add(cell(c + d, r));
                else if (lv.plat(c + 2 * d, r)) e.add(cell(c + 2 * d, r));
                else if (lv.plat(c + 3 * d, r)) e.add(cell(c + 3 * d, r));
            }
            if (lv.ladderTop(c, r)) {
                int b = r;
                while (lv.ladder(c, b + 1)) b++;
                if (lv.plat(c, b + 1)) {
                    e.add(cell(c, b + 1));
                    g.computeIfAbsent(cell(c, b + 1), k -> new ArrayList<>()).add(cell(c, r));
                }
            }
        }
        for (float[] sp : lv.springs) {
            int c = (int) sp[0], r = (int) sp[1];
            if (lv.plat(c, r - 4)) g.get(cell(c, r)).add(cell(c, r - 4));
        }
        for (float[] v : lv.vines) {
            int f = Math.round(v[1] + 0.6f) + 3, a = (int) v[0], b = (int) v[0];
            while (a >= 0 && !lv.plat(a, f)) a--;
            while (b < lv.w && !lv.plat(b, f)) b++;
            if (a >= 0 && b < lv.w) { g.get(cell(a, f)).add(cell(b, f)); g.get(cell(b, f)).add(cell(a, f)); }
        }
        for (int i = 0; i < lv.lifts.size(); i++) {
            float[] l = lv.lifts.get(i);
            int lx = (int) l[0];
            for (int end = 0; end < 2; end++) {
                int row = (int) l[1 + end], node = LIFT + i * 2 + end;
                List<Integer> e = g.computeIfAbsent(node, k -> new ArrayList<>());
                e.add(LIFT + i * 2 + (1 - end));
                for (int c : new int[]{lx - 1, lx + 2}) {
                    if (lv.plat(c, row)) { e.add(cell(c, row)); g.computeIfAbsent(cell(c, row), k -> new ArrayList<>()).add(node); }
                }
            }
        }
        return g;
    }

    static List<Integer> path(Map<Integer, List<Integer>> g, int from, int to) {
        Map<Integer, Integer> prev = new HashMap<>();
        ArrayDeque<Integer> q = new ArrayDeque<>();
        q.add(from); prev.put(from, -1);
        while (!q.isEmpty()) {
            int n = q.poll();
            if (n == to) break;
            for (int m : g.getOrDefault(n, Collections.emptyList())) if (!prev.containsKey(m)) { prev.put(m, n); q.add(m); }
        }
        if (!prev.containsKey(to)) return null;
        LinkedList<Integer> p = new LinkedList<>();
        for (int n = to; n != -1; n = prev.get(n)) p.addFirst(n);
        return p;
    }

    static void staticChecks(Level lv) {
        Map<Integer, List<Integer>> g = graph(lv);
        int start = cell((int) lv.startX, (int) lv.startY), goal = cell((int) lv.goalX, (int) lv.goalY);
        check(lv.plat((int) lv.startX, (int) lv.startY), lv.name + ": start not on a floor");
        check(lv.plat((int) lv.goalX, (int) lv.goalY), lv.name + ": goal not on a floor");
        check(path(g, start, goal) != null, lv.name + ": goal unreachable");
        for (float[] p : lv.gems) check(path(g, start, cell((int) p[0], (int) (p[1] + 0.55f))) != null, lv.name + ": sapphire unreachable at " + p[0] + "," + p[1]);
        for (float[] p : lv.unruhs) check(path(g, start, cell((int) p[0], (int) (p[1] + 0.6f))) != null, lv.name + ": balance wheel unreachable at " + p[0]);
        for (float[] p : lv.checks) check(path(g, start, cell((int) p[0], (int) p[1])) != null, lv.name + ": lantern unreachable");
        for (float[] p : lv.pendulums) {
            int row = Math.round(p[1] + 0.58f);
            check(lv.plat((int) p[0], row - 1), lv.name + ": pendulum without a ceiling at " + p[0] + "," + row);
            for (int r = row; r <= row + 3; r++) for (int c = 0; c < lv.w; c++) {
                if (lv.ladder(c, r) && Math.abs(c + 0.5f - p[0]) < 3f) check(false, lv.name + ": pendulum at col " + (int) p[0] + " too close to ladder col " + c);
            }
            check(Math.abs(lv.startX - p[0]) > 3f || Math.abs(lv.startY - (row + 3)) > 1, lv.name + ": pendulum over the start");
        }
        for (float[] v : lv.vents) {
            int row = (int) v[1];
            check(lv.plat((int) v[0], row), lv.name + ": vent without a floor");
            for (int r = row - 3; r <= row; r++) for (int c = 0; c < lv.w; c++) {
                if (lv.ladder(c, r) && Math.abs(c + 0.5f - v[0]) < 2f) check(false, lv.name + ": vent at col " + (int) v[0] + " too close to ladder col " + c);
            }
        }
        for (float[] v : lv.vines) check(lv.plat((int) v[0], Math.round(v[1] + 0.6f) - 1), lv.name + ": swing vine without a branch above");
        for (float[] sp : lv.springs) check(lv.plat((int) sp[0], (int) sp[1]) && lv.plat((int) sp[0], (int) sp[1] - 4), lv.name + ": bouncy mushroom leads nowhere");
        for (float[] b : lv.beetles) check(lv.plat((int) b[0], (int) b[1]), lv.name + ": beetle without a floor");
        for (float[] l : lv.lifts) check(!lv.plat((int) l[0], (int) l[1]) && !lv.plat((int) l[0] + 1, (int) l[1]) && !lv.plat((int) l[0] + 1, (int) l[2]), lv.name + ": lift shaft blocked");
    }

    /** Climbs the level along the shortest route using only the normal controls. Returns seconds needed or -1. */
    static float bot(Game game, int level) {
        NullGfx gfx = new NullGfx();
        game.debugStart(level);
        World w = game.debugWorld();
        Level lv = w.lv;
        List<Integer> route = path(graph(lv), cell((int) lv.startX, (int) lv.startY), cell((int) lv.goalX, (int) lv.goalY));
        int at = 1, jumpHold = 0, tap = 0;
        float t = 0;
        while (t < 240 && !w.won) {
            w.inv = 5f;
            for (int i = 0; i < World.MAXC; i++) w.con[i] = false;
            for (int i = 0; i < w.beAlive.length; i++) w.beAlive[i] = false;
            boolean L = false, R = false, U = false, D = false, J = false;
            if (at < route.size()) {
                int prev = route.get(at - 1), node = route.get(at);
                if (node >= LIFT) {
                    int li = (node - LIFT) / 2, end = (node - LIFT) % 2;
                    float[] l = lv.lifts.get(li);
                    float stopY = l[1 + end];
                    if (prev >= LIFT) {
                        if (w.liftIdx == li && Math.abs(w.liftY[li] - stopY) < 0.06f) at++;
                    } else if (w.liftIdx == li) {
                        if (Math.abs(w.px - (l[0] + 1f)) < 0.3f) at++;
                        else if (w.px < l[0] + 1f) R = true; else L = true;
                    } else if (Math.abs(w.liftY[li] - stopY) < 0.12f) {
                        if (w.px < l[0] + 1f) R = true; else L = true;
                    }
                } else {
                    int c = node % 64, r = node / 64;
                    float tx = c + 0.5f;
                    boolean arrived = w.ground && !w.climbing && Math.round(w.py) == r && Math.abs(w.py - r) < 0.05f && Math.abs(w.px - tx) < 0.3f && w.liftIdx < 0;
                    for (float[] sp : lv.springs) if ((int) sp[0] == c && (int) sp[1] == r && Math.abs(w.px - tx) < 0.5f && w.py <= r + 0.01f) arrived = true;
                    if (arrived) { at++; jumpHold = 0; }
                    else if (prev < LIFT && prev % 64 == c && prev / 64 != r) {
                        boolean ladder = lv.ladderTop(c, Math.min(r, prev / 64));
                        if (!ladder) {
                            // bouncy mushroom: just walk onto it
                            if (Math.abs(w.px - tx) > 0.12f) { if (w.px < tx) R = true; else L = true; }
                        } else if (!w.climbing && Math.abs(w.px - tx) > 0.25f) { if (w.px < tx) R = true; else L = true; }
                        else if (r < prev / 64) U = true; else D = true;
                    } else {
                        int dir = w.px < tx ? 1 : -1;
                        if (dir > 0) R = true; else L = true;
                        int pc = (int) Math.floor(w.px);
                        if (w.onVine >= 0) {
                            jumpHold = 0;
                            if (w.vA[w.onVine] * dir > 0.45f && w.vW[w.onVine] * dir > 0.2f) tap = 3;
                        } else if (prev < LIFT && Math.abs(prev % 64 - c) > 1 && w.ground) {
                            boolean edge = !lv.plat(pc + dir, r) && (dir > 0 ? w.px > pc + 0.7f : w.px < pc + 0.3f);
                            if (edge) jumpHold = 40;
                        }
                    }
                }
            } else {
                if (w.px < lv.goalX) R = true; else L = true;
            }
            if (jumpHold > 0) { J = true; jumpHold--; }
            if (tap > 0) { J = tap > 1; tap--; }
            game.key(Game.K_LEFT, L); game.key(Game.K_RIGHT, R); game.key(Game.K_UP, U); game.key(Game.K_DOWN, D); game.key(Game.K_JUMP, J);
            game.frame(1 / 120.0, gfx);
            t += 1 / 120f;
            if (game.debugWorld() != w) break;
        }
        for (int k = 0; k < 8; k++) game.key(k, false);
        if (!w.won) System.out.printf("    stuck at step %d/%d, pos %.2f,%.2f ground=%b vine=%d%n", at, route.size(), w.px, w.py, w.ground, w.onVine);
        return w.won ? t : -1;
    }

    static void cogFlow(Level lv) {
        World w = new World(lv, new Synth(48000), new MemHost(), 0);
        w.attract = true;
        Input in = new Input();
        int max = 0, stuck = 0;
        for (int i = 0; i < 120 * 150; i++) {
            w.step(1 / 120f, in);
            int n = 0;
            for (int k = 0; k < World.MAXC; k++) if (w.con[k]) { n++; if (w.cbounce[k] >= 2) stuck++; }
            max = Math.max(max, n);
        }
        System.out.printf("  cogs %-16s max alive %d, frames near wall-jam %d%n", lv.name, max, stuck);
        check(max < World.MAXC, lv.name + ": cog pool exhausted");
    }

    static void fuzz(int level, long seed) {
        Game game = new Game(new MemHost());
        NullGfx gfx = new NullGfx();
        Random r = new Random(seed);
        int[][] sizes = {{1968, 2184, -1, -1}, {1080, 2520, -1, -1}, {2520, 1080, -1, -1}, {1968, 2184, 1080, 1104}};
        game.resize(1968, 2184, 2.25f, 0, 90, 0, 0, -1, -1);
        game.debugStart(level);
        for (int i = 0; i < 120 * 240; i++) {
            if (r.nextInt(40) == 0) game.key(r.nextInt(8), r.nextBoolean());
            if (r.nextInt(300) == 0) game.pointerDown(r.nextInt(4), r.nextFloat() * 1968, r.nextFloat() * 2184);
            if (r.nextInt(200) == 0) game.pointerMove(r.nextInt(4), r.nextFloat() * 1968, r.nextFloat() * 2184);
            if (r.nextInt(300) == 0) game.pointerUp(r.nextInt(4));
            if (r.nextInt(5000) == 0) { int[] s = sizes[r.nextInt(4)]; game.resize(s[0], s[1], 2.25f, 0, 60, 0, 0, s[2], s[3]); }
            if (r.nextInt(LIFT) == 0) game.back();
            game.frame(1 / 120.0 + r.nextFloat() * 0.01, gfx);
            float x = game.debugPlayerX(), y = game.debugPlayerY();
            if (Float.isNaN(x) || Float.isNaN(y)) { check(false, "NaN position in fuzz level " + level); return; }
        }
    }

    public static void main(String[] a) {
        Level[] levels = Levels.build();
        for (Level lv : levels) staticChecks(lv);
        System.out.println("static checks done, fails so far: " + fails);
        for (Level lv : levels) cogFlow(lv);
        Game game = new Game(new MemHost());
        game.resize(1968, 2184, 2.25f, 0, 90, 0, 0, -1, -1);
        for (int i = 0; i < levels.length; i++) {
            float t = bot(game, i);
            System.out.printf("  bot  %-16s %s%n", levels[i].name, t < 0 ? "DID NOT FINISH" : String.format("%.1f s", t));
            check(t >= 0, levels[i].name + ": bot could not climb the level");
        }
        // full run through the menus: level clear -> next ... -> ending
        Game g2 = new Game(new MemHost());
        NullGfx gfx = new NullGfx();
        g2.resize(1080, 2520, 2.625f, 0, 80, 0, 0, -1, -1);
        g2.debugStart(5);
        g2.debugWorld().won = true;
        for (int i = 0; i < 400; i++) g2.frame(1 / 60.0, gfx);
        check(g2.debugState() == 5, "ending screen not reached, state " + g2.debugState());
        g2.key(Game.K_OK, true); g2.key(Game.K_OK, false);
        g2.frame(1 / 60.0, gfx);
        check(g2.debugState() == 1, "new round did not start");
        for (int lv = 0; lv < 6; lv++) for (long s = 1; s <= 3; s++) fuzz(lv, s * 31 + lv);
        System.out.println(fails == 0 ? "ALL TESTS PASSED" : fails + " FAILURES");
        if (fails != 0) System.exit(1);
    }
}
