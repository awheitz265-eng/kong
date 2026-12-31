package uhrwerk.core;

import java.util.ArrayList;

/**
 * One tower section, parsed from an ASCII map (14 columns, one row per world unit).
 * '=' floor, '#' floor with a ladder passing through, 'H' ladder, 'o' sapphire, 'U' balance wheel,
 * 'P' start, 'G' goal, 'S'/'s' cog chute (rolling right/left), 'T' pendulum pivot, '^' steam vent,
 * 'L' lift end stop (two per column, lift is two cells wide), 'C' checkpoint lantern.
 */
final class Level {
    static final int W = 14;
    final int index;
    final String name;
    final int rows;
    final char[][] t;
    float startX, startY, goalX, goalY;
    final ArrayList<float[]> gems = new ArrayList<>();      // x, y
    final ArrayList<float[]> unruhs = new ArrayList<>();    // x, y
    final ArrayList<float[]> spawners = new ArrayList<>();  // x, y, dir
    final ArrayList<float[]> pendulums = new ArrayList<>(); // pivotX, pivotY, phase
    final ArrayList<float[]> vents = new ArrayList<>();     // x, baseY, phase
    final ArrayList<float[]> lifts = new ArrayList<>();     // x, yTop, yBottom, phase
    final ArrayList<float[]> checks = new ArrayList<>();    // x, y

    Level(int index, String name, String[] map) {
        this.index = index;
        this.name = name;
        rows = map.length;
        t = new char[rows][W];
        int[] liftTop = new int[W];
        java.util.Arrays.fill(liftTop, -1);
        for (int r = 0; r < rows; r++) {
            if (map[r].length() != W) throw new IllegalArgumentException(name + " row " + r + " has length " + map[r].length());
            for (int c = 0; c < W; c++) {
                char ch = map[r].charAt(c);
                t[r][c] = ch;
                float x = c + 0.5f;
                switch (ch) {
                    case 'o': gems.add(new float[]{x, r + 0.45f}); break;
                    case 'U': unruhs.add(new float[]{x, r + 0.4f}); break;
                    case 'P': startX = x; startY = r + 1; break;
                    case 'G': goalX = x; goalY = r + 1; break;
                    case 'S': spawners.add(new float[]{x, r + 0.5f, 1}); break;
                    case 's': spawners.add(new float[]{x, r + 0.5f, -1}); break;
                    case 'T': pendulums.add(new float[]{x, r - 0.58f, pendulums.size() * 1.7f}); break;
                    case '^': vents.add(new float[]{x, r + 1, vents.size() * 1.37f}); break;
                    case 'C': checks.add(new float[]{x, r + 1}); break;
                    case 'L':
                        if (liftTop[c] < 0) liftTop[c] = r;
                        else lifts.add(new float[]{c, liftTop[c], r, lifts.size() * 2.1f});
                        break;
                    default: break;
                }
            }
        }
    }

    boolean plat(int c, int r) {
        return c >= 0 && c < W && r >= 0 && r < rows && (t[r][c] == '=' || t[r][c] == '#');
    }

    boolean ladder(int c, int r) {
        return c >= 0 && c < W && r >= 0 && r < rows && (t[r][c] == 'H' || t[r][c] == '#');
    }

    boolean ladderTop(int c, int r) {
        return c >= 0 && c < W && r >= 0 && r < rows && t[r][c] == '#';
    }
}
