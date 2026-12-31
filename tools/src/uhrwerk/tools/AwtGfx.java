package uhrwerk.tools;

import java.awt.*;
import java.awt.geom.*;
import java.util.ArrayDeque;
import uhrwerk.core.Gfx;

/** Desktop implementation of Gfx for preview renders. */
public final class AwtGfx implements Gfx {
    Graphics2D g;
    private Graphics2D mainG;
    private Paint grad;
    private static final java.awt.image.BufferedImage[] sprites = new java.awt.image.BufferedImage[96];
    private final ArrayDeque<Object[]> stack = new ArrayDeque<>();
    private float ga = 1f;
    private final Font semi, bold;

    public AwtGfx(Graphics2D g, Font semi, Font bold) {
        this.g = g; this.semi = semi; this.bold = bold;
        hints(g);
    }
    private static void hints(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }
    private Color col(int argb) {
        int a = (int) (((argb >>> 24) & 255) * ga);
        return new Color((argb >> 16) & 255, (argb >> 8) & 255, argb & 255, Math.max(0, Math.min(255, a)));
    }
    public void save() { stack.push(new Object[]{g.getTransform(), g.getClip()}); }
    public void restore() { Object[] s = stack.pop(); g.setTransform((AffineTransform) s[0]); g.setClip((Shape) s[1]); }
    public void translate(float x, float y) { g.translate(x, y); }
    public void scale(float sx, float sy) { g.scale(sx, sy); }
    public void rotate(float d) { g.rotate(Math.toRadians(d)); }
    public void clipRect(float x, float y, float w, float h) { g.clip(new Rectangle2D.Float(x, y, w, h)); }
    public void alpha(float a) { ga = a; }
    private void fillPaint(int c) { if (grad != null) g.setPaint(grad); else g.setColor(col(c)); }
    public void rect(float x, float y, float w, float h, int c) { fillPaint(c); g.fill(new Rectangle2D.Float(x, y, w, h)); }
    public void rrect(float x, float y, float w, float h, float r, int c) { fillPaint(c); g.fill(new RoundRectangle2D.Float(x, y, w, h, r * 2, r * 2)); }
    public void circle(float cx, float cy, float r, int c) { fillPaint(c); g.fill(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2)); }
    public void ellipse(float cx, float cy, float rx, float ry, int c) { fillPaint(c); g.fill(new Ellipse2D.Float(cx - rx, cy - ry, rx * 2, ry * 2)); }
    public void ring(float cx, float cy, float r, float w, int c) { g.setColor(col(c)); g.setStroke(new BasicStroke(w)); g.draw(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2)); }
    public void line(float x1, float y1, float x2, float y2, float w, int c) { g.setColor(col(c)); g.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.draw(new Line2D.Float(x1, y1, x2, y2)); }
    public void poly(float[] xy, int n, int c) {
        Path2D.Float p = new Path2D.Float(); p.moveTo(xy[0], xy[1]);
        for (int i = 1; i < n; i++) p.lineTo(xy[i * 2], xy[i * 2 + 1]);
        p.closePath(); fillPaint(c); g.fill(p);
    }
    public void arc(float cx, float cy, float r, float start, float sweep, float w, int c) {
        g.setColor(col(c)); g.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Float(cx - r, cy - r, r * 2, r * 2, -start, -sweep, Arc2D.OPEN));
    }
    public void vgrad(float x, float y, float w, float h, int top, int bottom) {
        g.setPaint(new GradientPaint(0, y, col(top), 0, y + h, col(bottom))); g.fill(new Rectangle2D.Float(x, y, w, h));
    }
    public void glow(float cx, float cy, float r, int c) {
        Color in = col(c), out = new Color(in.getRed(), in.getGreen(), in.getBlue(), 0);
        g.setPaint(new RadialGradientPaint(cx, cy, r, new float[]{0f, 1f}, new Color[]{in, out}));
        g.fill(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));
    }
    public void gradLinear(float x0, float y0, float x1, float y1, int c0, int c1) { grad = new GradientPaint(x0, y0, col(c0), x1, y1, col(c1)); }
    public void gradRadial(float cx, float cy, float r, int c0, int c1) { grad = new RadialGradientPaint(cx, cy, r, new float[]{0f, 1f}, new Color[]{col(c0), col(c1)}); }
    public void gradOff() { grad = null; }
    public void spriteBegin(int id, int w, int h) {
        sprites[id] = new java.awt.image.BufferedImage(Math.max(1, w), Math.max(1, h), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        mainG = g; g = sprites[id].createGraphics(); hints(g);
    }
    public void spriteEnd() { g.dispose(); g = mainG; }
    public void sprite(int id, float x, float y, float w, float h) {
        java.awt.image.BufferedImage b = sprites[id];
        if (b == null) return;
        Composite old = g.getComposite();
        if (ga < 1f) g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, ga)));
        AffineTransform t = g.getTransform();
        g.translate(x, y); g.scale(w / b.getWidth(), h / b.getHeight());
        g.drawImage(b, 0, 0, null);
        g.setTransform(t); g.setComposite(old);
    }
    public void text(String s, float x, float y, float size, int c, int align, boolean b) {
        Font f = (b ? bold : semi).deriveFont(size); g.setFont(f); g.setColor(col(c));
        float w = align == 0 ? 0 : (float) f.getStringBounds(s, g.getFontRenderContext()).getWidth();
        g.drawString(s, x - (align == 1 ? w / 2 : align == 2 ? w : 0), y);
    }
    public float textWidth(String s, float size, boolean b) {
        return (float) (b ? bold : semi).deriveFont(size).getStringBounds(s, g.getFontRenderContext()).getWidth();
    }
}
