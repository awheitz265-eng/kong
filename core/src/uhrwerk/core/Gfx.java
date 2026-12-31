package uhrwerk.core;

/** Minimal drawing surface the game renders to. Android and the desktop preview each implement it. */
public interface Gfx {
    void save();
    void restore();
    void translate(float x, float y);
    void scale(float sx, float sy);
    void rotate(float degrees);
    void clipRect(float x, float y, float w, float h);
    /** Global alpha multiplier for everything drawn afterwards (1 = opaque). */
    void alpha(float a);
    void rect(float x, float y, float w, float h, int argb);
    void rrect(float x, float y, float w, float h, float r, int argb);
    void circle(float cx, float cy, float r, int argb);
    void ellipse(float cx, float cy, float rx, float ry, int argb);
    void ring(float cx, float cy, float r, float width, int argb);
    void line(float x1, float y1, float x2, float y2, float width, int argb);
    void poly(float[] xy, int points, int argb);
    void arc(float cx, float cy, float r, float startDeg, float sweepDeg, float width, int argb);
    void vgrad(float x, float y, float w, float h, int top, int bottom);
    /** Soft radial light: full colour in the centre, transparent at radius r. */
    void glow(float cx, float cy, float r, int argb);
    /** Following fills (rect, rrect, circle, ellipse, poly) use this gradient instead of their colour until gradOff(). */
    void gradLinear(float x0, float y0, float x1, float y1, int c0, int c1);
    void gradRadial(float cx, float cy, float r, int inner, int outer);
    void gradOff();
    /** Redirects drawing into an offscreen sprite of the given pixel size (transparent, identity transform). */
    void spriteBegin(int id, int widthPx, int heightPx);
    void spriteEnd();
    /** Draws a sprite into the given rectangle, honouring the current transform and alpha. */
    void sprite(int id, float x, float y, float w, float h);
    /** align: 0 left, 1 centre, 2 right. y is the baseline. */
    void text(String s, float x, float y, float size, int argb, int align, boolean bold);
    float textWidth(String s, float size, boolean bold);
}
