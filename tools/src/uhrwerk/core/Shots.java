package uhrwerk.core;

import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import uhrwerk.tools.AwtGfx;

/** Renders staged action scenes (swinging, climbing, rollers, lift, goal) for visual checks. Usage: Shots fontDir outDir */
public final class Shots {
    static Font semi, bold;
    static Graphics2D sink = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB).createGraphics();

    interface Pose { void apply(World w, Game g, int frame); }

    static void scene(String out, int level, int w, int h, float dens, int frames, Pose pose) throws Exception {
        Game game = new Game(new SimTest.MemHost());
        game.resize(w, h, dens, 0, 60, 0, 0, -1, -1);
        game.debugStart(level);
        World world = game.debugWorld();
        AwtGfx g = new AwtGfx(sink, semi, bold);
        for (int i = 0; i < frames; i++) {
            world.inv = 0f;
            pose.apply(world, game, i);
            if (world.dead) { world.dead = false; world.lives = 3; }
            game.frame(1 / 120.0, g);
        }
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = img.createGraphics();
        game.frame(0, new AwtGfx(g2, semi, bold));
        g2.dispose();
        ImageIO.write(img, "png", new File(out));
    }

    public static void main(String[] a) throws Exception {
        semi = Font.createFont(Font.TRUETYPE_FONT, new File(a[0], "NunitoSans-SemiBold.ttf"));
        bold = Font.createFont(Font.TRUETYPE_FONT, new File(a[0], "NunitoSans-ExtraBold.ttf"));
        String o = a[1];
        new File(o).mkdirs();
        int W = 1968, H = 2184;
        // swinging on the vine above the gap
        scene(o + "/s-vine.png", 0, W, H, 2.25f, 500, (w, g, i) -> {
            if (i < 420) { w.px = 8.2f; w.py = 9f; w.ground = true; w.onVine = -1; w.face = 1; w.inv = 9; }
            else if (i == 420) { w.onVine = 0; w.vineD = 2.5f; w.vA[0] = -0.75f; w.vW[0] = 0.4f; w.ground = false; w.inv = 9; }
            else w.inv = 9;
        });
        // rollers coming along the top branch, Nuri running towards them
        scene(o + "/s-rollers.png", 0, W, H, 2.25f, 1500, (w, g, i) -> {
            w.inv = 9;
            if (i < 1440) { w.px = 14.5f; w.py = 5f; w.ground = true; w.face = -1; }
            else g.key(Game.K_LEFT, true);
        });
        // jumping
        scene(o + "/s-jump.png", 1, W, H, 2.25f, 520, (w, g, i) -> {
            w.inv = 9;
            if (i < 470) { w.px = 12f; w.py = 13f; w.ground = true; w.face = 1; }
            else { g.key(Game.K_RIGHT, true); if (i == 495) g.key(Game.K_JUMP, true); }
        });
        // climbing a ladder
        scene(o + "/s-climb.png", 0, W, H, 2.25f, 420, (w, g, i) -> {
            w.inv = 9;
            if (i < 300) { w.px = 20.5f; w.py = 17f; w.ground = true; }
            else g.key(Game.K_UP, true);
        });
        // lift and beetle
        scene(o + "/s-lift.png", 3, W, H, 2.25f, 700, (w, g, i) -> {
            w.inv = 9;
            if (i < 600) { w.px = 5.2f; w.py = 13f; w.ground = true; w.face = 1; }
            else g.key(Game.K_RIGHT, true);
        });
        // goal blossom opening
        scene(o + "/s-goal.png", 0, W, H, 2.25f, 560, (w, g, i) -> {
            w.inv = 9;
            if (i < 400) { w.px = 5f; w.py = 5f; w.ground = true; w.face = -1; for (int k = 0; k < World.MAXC; k++) w.con[k] = false; }
            else if (i == 400) { w.px = 2.9f; }
        });
        // cover screen, pill bugs and spitting flower
        scene(o + "/s-cover.png", 2, 1080, 2520, 2.625f, 1300, (w, g, i) -> {
            w.inv = 9;
            if (i < 1250) { w.px = 9f; w.py = 13f; w.ground = true; w.face = 1; }
            else g.key(Game.K_RIGHT, true);
        });
        System.out.println("shots done");
    }
}
