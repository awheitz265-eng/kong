package uhrwerk.tools;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import javax.imageio.ImageIO;
import uhrwerk.core.Game;
import uhrwerk.core.Host;

/** Renders frames at Galaxy Z Fold7 screen sizes (title and each level). Usage: Preview fontDir outDir */
public final class Preview {
    static Font semi, bold;

    static final class MemHost implements Host {
        final HashMap<String, Integer> m = new HashMap<>();
        public int loadInt(String k, int d) { return m.getOrDefault(k, d); }
        public void saveInt(String k, int v) { m.put(k, v); }
        public void haptic(int kind) {}
    }

    static void shot(Game game, int w, int h, String file) throws Exception {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = img.createGraphics();
        game.frame(0, new AwtGfx(g2, semi, bold));
        g2.dispose();
        ImageIO.write(img, "png", new File(file));
    }

    static void run(Game game, double seconds, Graphics2D sink) {
        AwtGfx g = new AwtGfx(sink, semi, bold);
        for (int i = 0; i < seconds * 120; i++) game.frame(1 / 120.0, g);
    }

    public static void main(String[] a) throws Exception {
        semi = Font.createFont(Font.TRUETYPE_FONT, new File(a[0], "NunitoSans-SemiBold.ttf"));
        bold = Font.createFont(Font.TRUETYPE_FONT, new File(a[0], "NunitoSans-ExtraBold.ttf"));
        String out = a[1];
        new File(out).mkdirs();
        Graphics2D sink = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB).createGraphics();
        // name, w, h, density, insets l t r b, hinge top/bottom
        int[][] cfg = {
            {1968, 2184, 0, 90, 0, 0, -1, -1},     // unfolded, portrait
            {1080, 2520, 0, 80, 0, 0, -1, -1},     // cover screen
            {2520, 1080, 80, 0, 0, 0, -1, -1},     // cover screen, landscape
            {1968, 2184, 0, 90, 0, 0, 1080, 1104}, // tabletop posture
            {2184, 1968, 0, 0, 0, 0, -1, -1},      // unfolded, landscape
        };
        String[] names = {"inner", "cover", "coverland", "tabletop", "innerland"};
        float[] dens = {2.25f, 2.625f, 2.625f, 2.25f, 2.25f};
        for (int i = 0; i < cfg.length; i++) {
            int[] c = cfg[i];
            Game game = new Game(new MemHost());
            game.resize(c[0], c[1], dens[i], c[2], c[3], c[4], c[5], c[6], c[7]);
            run(game, 6, sink);
            shot(game, c[0], c[1], out + "/" + names[i] + "-title.png");
            int level = i % 6;
            game.debugStart(level);
            game.key(Game.K_RIGHT, true);
            run(game, 1.2, sink);
            game.key(Game.K_JUMP, true);
            run(game, 0.25, sink);
            shot(game, c[0], c[1], out + "/" + names[i] + "-play.png");
        }
        // every level once, unfolded
        for (int lv = 0; lv < 6; lv++) {
            Game game = new Game(new MemHost());
            game.resize(1968, 2184, 2.25f, 0, 90, 0, 0, -1, -1);
            game.debugStart(lv);
            run(game, 9, sink);
            shot(game, 1968, 2184, out + "/level" + (lv + 1) + ".png");
        }
        Game game = new Game(new MemHost());
        game.resize(1968, 2184, 2.25f, 0, 90, 0, 0, -1, -1);
        game.debugStart(0);
        run(game, 3, sink);
        game.pause();
        run(game, 1, sink);
        shot(game, 1968, 2184, out + "/pause.png");
        System.out.println("preview done");
    }
}
