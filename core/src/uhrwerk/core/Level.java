package uhrwerk.core;

import java.util.ArrayList;

/**
 * One section of the giant jungle tree, parsed from an ASCII map (one row per world unit).
 * '=' branch floor, '#' floor with a ladder passing through, 'H' ladder, 'o' dew drop, 'U' hummingbird orchid,
 * 'P' start, 'G' goal blossom, 'S'/'s' hollow log (rollers leave to the right/left), 'T' spiky fruit on a vine,
 * '^' spitting flower, 'L' rope lift end stop (two per column, two cells wide), 'C' glow mushroom checkpoint,
 * 'R' swing vine, 'J' bouncy mushroom, 'B' horn beetle.
 */
final class Level {
    final int index;
    final String name;
    final int rows, w;
    final char[][] t;
    float startX, startY, goalX, goalY;
    final ArrayList<float[]> gems = new ArrayList<>();      // x, y
    final ArrayList<float[]> unruhs = new ArrayList<>();    // x, y
    final ArrayList<float[]> spawners = new ArrayList<>();  // x, y, dir
    final ArrayList<float[]> pendulums = new ArrayList<>(); // pivotX, pivotY, phase
    final ArrayList<float[]> vents = new ArrayList<>();     // x, baseY, phase
    final ArrayList<float[]> lifts = new ArrayList<>();     // x, yTop, yBottom, phase
    final ArrayList<float[]> checks = new ArrayList<>();    // x, y
    final ArrayList<float[]> vines = new ArrayList<>();     // pivotX, pivotY
    final ArrayList<float[]> springs = new ArrayList<>();   // x, floorY
    final ArrayList<float[]> beetles = new ArrayList<>();   // x, floorY

    Level(int index, String name, String[] map) {
        this.index = index;
        this.name = name;
        rows = map.length;
        w = map[0].length();
        t = new char[rows][w];
        int[] liftTop = new int[w];
        java.util.Arrays.fill(liftTop, -1);
        for (int r = 0; r < rows; r++) {
            if (map[r].length() != w) throw new IllegalArgumentException(name + " row " + r + " has length " + map[r].length());
            for (int c = 0; c < w; c++) {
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
                    case 'R': vines.add(new float[]{x, r - 0.6f}); break;
                    case 'J': springs.add(new float[]{x, r + 1}); break;
                    case 'B': beetles.add(new float[]{x, r + 1}); break;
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
        return c >= 0 && c < w && r >= 0 && r < rows && (t[r][c] == '=' || t[r][c] == '#');
    }

    boolean ladder(int c, int r) {
        return c >= 0 && c < w && r >= 0 && r < rows && (t[r][c] == 'H' || t[r][c] == '#');
    }

    boolean ladderTop(int c, int r) {
        return c >= 0 && c < w && r >= 0 && r < rows && t[r][c] == '#';
    }
}
