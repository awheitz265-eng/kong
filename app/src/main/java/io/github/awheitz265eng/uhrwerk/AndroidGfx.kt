package io.github.awheitz265eng.uhrwerk

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.SparseArray
import uhrwerk.core.Gfx

/** Draws the game onto a hardware-accelerated Canvas. Objects are reused so a frame allocates next to nothing. */
class AndroidGfx(assets: AssetManager) : Gfx {
    private var c: Canvas = Canvas()
    private var mainCanvas: Canvas? = null
    private val sprites = arrayOfNulls<Bitmap>(96)
    private val spritePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var gradOn = false
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val gradPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val semi: Typeface = Typeface.createFromAsset(assets, "fonts/NunitoSans-SemiBold.ttf")
    private val bold: Typeface = Typeface.createFromAsset(assets, "fonts/NunitoSans-ExtraBold.ttf")
    private val path = Path()
    private val rectF = RectF()
    private val matrix = Matrix()
    private var ga = 1f
    private val glowBitmap: Bitmap = makeGlow()
    private val tints = SparseArray<PorterDuffColorFilter>()
    private val gradients = HashMap<Long, LinearGradient>()

    fun begin(canvas: Canvas) {
        c = canvas
        ga = 1f
    }

    private fun makeGlow(): Bitmap {
        val n = 128
        val b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(
            n / 2f, n / 2f, n / 2f,
            intArrayOf(Color.WHITE, 0x00FFFFFF), null, Shader.TileMode.CLAMP
        )
        Canvas(b).drawCircle(n / 2f, n / 2f, n / 2f, p)
        return b
    }

    private fun tint(p: Paint, argb: Int) {
        if (gradOn && p === fill) {
            p.color = Color.WHITE
            p.alpha = (255 * ga).toInt()
            return
        }
        p.color = argb
        if (ga < 1f) p.alpha = ((argb ushr 24) * ga).toInt()
    }

    override fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float, argb: Int) {
        tint(fill, argb)
        c.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, fill)
    }

    override fun gradLinear(x0: Float, y0: Float, x1: Float, y1: Float, c0: Int, c1: Int) {
        fill.shader = LinearGradient(x0, y0, x1, y1, c0, c1, Shader.TileMode.CLAMP)
        gradOn = true
    }

    override fun gradRadial(cx: Float, cy: Float, r: Float, inner: Int, outer: Int) {
        fill.shader = RadialGradient(cx, cy, r, inner, outer, Shader.TileMode.CLAMP)
        gradOn = true
    }

    override fun gradOff() {
        fill.shader = null
        gradOn = false
    }

    override fun spriteBegin(id: Int, widthPx: Int, heightPx: Int) {
        sprites[id]?.recycle()
        val b = Bitmap.createBitmap(maxOf(1, widthPx), maxOf(1, heightPx), Bitmap.Config.ARGB_8888)
        sprites[id] = b
        if (mainCanvas == null) mainCanvas = c
        c = Canvas(b)
    }

    override fun spriteEnd() {
        mainCanvas?.let { c = it }
        mainCanvas = null
    }

    override fun sprite(id: Int, x: Float, y: Float, w: Float, h: Float) {
        val b = sprites[id] ?: return
        spritePaint.alpha = (255 * ga).toInt()
        rectF.set(x, y, x + w, y + h)
        c.drawBitmap(b, null, rectF, spritePaint)
    }

    override fun save() { c.save() }
    override fun restore() { c.restore() }
    override fun translate(x: Float, y: Float) { c.translate(x, y) }
    override fun scale(sx: Float, sy: Float) { c.scale(sx, sy) }
    override fun rotate(degrees: Float) { c.rotate(degrees) }
    override fun clipRect(x: Float, y: Float, w: Float, h: Float) { c.clipRect(x, y, x + w, y + h) }
    override fun alpha(a: Float) { ga = a.coerceIn(0f, 1f) }

    override fun rect(x: Float, y: Float, w: Float, h: Float, argb: Int) {
        tint(fill, argb)
        c.drawRect(x, y, x + w, y + h, fill)
    }

    override fun rrect(x: Float, y: Float, w: Float, h: Float, r: Float, argb: Int) {
        tint(fill, argb)
        c.drawRoundRect(x, y, x + w, y + h, r, r, fill)
    }

    override fun circle(cx: Float, cy: Float, r: Float, argb: Int) {
        tint(fill, argb)
        c.drawCircle(cx, cy, r, fill)
    }

    override fun ring(cx: Float, cy: Float, r: Float, width: Float, argb: Int) {
        tint(stroke, argb)
        stroke.strokeWidth = width
        c.drawCircle(cx, cy, r, stroke)
    }

    override fun line(x1: Float, y1: Float, x2: Float, y2: Float, width: Float, argb: Int) {
        tint(stroke, argb)
        stroke.strokeWidth = width
        c.drawLine(x1, y1, x2, y2, stroke)
    }

    override fun poly(xy: FloatArray, points: Int, argb: Int) {
        path.rewind()
        path.moveTo(xy[0], xy[1])
        for (i in 1 until points) path.lineTo(xy[i * 2], xy[i * 2 + 1])
        path.close()
        tint(fill, argb)
        c.drawPath(path, fill)
    }

    override fun arc(cx: Float, cy: Float, r: Float, startDeg: Float, sweepDeg: Float, width: Float, argb: Int) {
        tint(stroke, argb)
        stroke.strokeWidth = width
        rectF.set(cx - r, cy - r, cx + r, cy + r)
        c.drawArc(rectF, startDeg, sweepDeg, false, stroke)
    }

    override fun vgrad(x: Float, y: Float, w: Float, h: Float, top: Int, bottom: Int) {
        val key = (top.toLong() shl 32) or (bottom.toLong() and 0xFFFFFFFFL)
        var shader = gradients[key]
        if (shader == null) {
            shader = LinearGradient(0f, 0f, 0f, 1f, top, bottom, Shader.TileMode.CLAMP)
            gradients[key] = shader
        }
        matrix.setScale(1f, h)
        matrix.postTranslate(0f, y)
        shader.setLocalMatrix(matrix)
        gradPaint.shader = shader
        gradPaint.alpha = (255 * ga).toInt()
        c.drawRect(x, y, x + w, y + h, gradPaint)
    }

    override fun glow(cx: Float, cy: Float, r: Float, argb: Int) {
        val rgb = argb or -0x1000000
        var filter = tints.get(rgb)
        if (filter == null) {
            filter = PorterDuffColorFilter(rgb, PorterDuff.Mode.SRC_IN)
            tints.put(rgb, filter)
        }
        glowPaint.colorFilter = filter
        glowPaint.alpha = ((argb ushr 24) * ga).toInt()
        rectF.set(cx - r, cy - r, cx + r, cy + r)
        c.drawBitmap(glowBitmap, null, rectF, glowPaint)
    }

    override fun text(s: String, x: Float, y: Float, size: Float, argb: Int, align: Int, bold: Boolean) {
        textPaint.typeface = if (bold) this.bold else semi
        textPaint.textSize = size
        textPaint.textAlign = when (align) {
            1 -> Paint.Align.CENTER
            2 -> Paint.Align.RIGHT
            else -> Paint.Align.LEFT
        }
        tint(textPaint, argb)
        c.drawText(s, x, y, textPaint)
    }

    override fun textWidth(s: String, size: Float, bold: Boolean): Float {
        textPaint.typeface = if (bold) this.bold else semi
        textPaint.textSize = size
        return textPaint.measureText(s)
    }
}
