package io.github.awheitz265eng.uhrwerk

import android.content.Context
import android.graphics.Rect
import android.view.HapticFeedbackConstants
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowInsets
import java.util.concurrent.ConcurrentLinkedQueue
import uhrwerk.core.Game
import uhrwerk.core.Host

/**
 * Full-screen game surface. Rendering runs on its own thread at the display rate (120 Hz on the Fold);
 * input arrives on the main thread and is handed over through a queue, so the game itself is single-threaded.
 */
class GameView(context: Context) : SurfaceView(context), SurfaceHolder.Callback {
    private val prefs = context.getSharedPreferences("uhrwerk", Context.MODE_PRIVATE)
    private val host = object : Host {
        override fun loadInt(key: String, def: Int): Int = prefs.getInt(key, def)
        override fun saveInt(key: String, value: Int) { prefs.edit().putInt(key, value).apply() }
        override fun haptic(kind: Int) {
            val constant = when (kind) {
                0 -> HapticFeedbackConstants.CLOCK_TICK
                1 -> HapticFeedbackConstants.CONFIRM
                else -> HapticFeedbackConstants.REJECT
            }
            post { performHapticFeedback(constant) }
        }
    }
    private val game = Game(host)
    private val gfx = AndroidGfx(context.assets)
    private val audio = AudioOut(game.synth)
    private val events = ConcurrentLinkedQueue<Runnable>()

    @Volatile private var running = false
    @Volatile private var atTitle = true
    private var thread: Thread? = null
    private var surfW = 0
    private var surfH = 0
    private var insetL = 0
    private var insetT = 0
    private var insetR = 0
    private var insetB = 0
    private var hingeTop = -1
    private var hingeBottom = -1

    init {
        holder.addCallback(this)
        isFocusable = true
        isFocusableInTouchMode = true
        keepScreenOn = true
        setOnApplyWindowInsetsListener { _, insets ->
            val cut = insets.getInsets(WindowInsets.Type.displayCutout())
            insetL = cut.left
            insetT = cut.top
            insetR = cut.right
            insetB = cut.bottom
            pushLayout()
            insets
        }
    }

    // ---------------------------------------------------------------- lifecycle

    fun resume() {
        audio.start()
        requestFocus()
    }

    fun pause() {
        events.add(Runnable { game.pause() })
        audio.stop()
    }

    fun autoPause() {
        events.add(Runnable { game.pause() })
    }

    /** Returns false when the app should close (back on the title screen). */
    fun handleBack(): Boolean {
        if (atTitle) return false
        events.add(Runnable { game.back() })
        return true
    }

    /** Hinge band of a half-opened, horizontally folded device in window pixels, or null. */
    fun setHinge(bounds: Rect?) {
        hingeTop = bounds?.top ?: -1
        hingeBottom = bounds?.bottom ?: -1
        pushLayout()
    }

    private fun pushLayout() {
        val w = surfW
        val h = surfH
        if (w <= 0 || h <= 0) return
        val density = resources.displayMetrics.density
        val l = insetL
        val t = insetT
        val r = insetR
        val b = insetB
        val ht = hingeTop
        val hb = hingeBottom
        events.add(Runnable { game.resize(w, h, density, l, t, r, b, ht, hb) })
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        running = true
        thread = Thread({ loop() }, "uhrwerk-render").apply { start() }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        surfW = width
        surfH = height
        pushLayout()
        try {
            holder.surface.setFrameRate(120f, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)
        } catch (_: Exception) {
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        running = false
        try {
            thread?.join(1500)
        } catch (_: InterruptedException) {
        }
        thread = null
    }

    private fun loop() {
        var last = System.nanoTime()
        while (running) {
            val canvas = try {
                holder.lockHardwareCanvas()
            } catch (_: Exception) {
                null
            }
            if (canvas == null) {
                try {
                    Thread.sleep(8)
                } catch (_: InterruptedException) {
                }
                continue
            }
            try {
                val now = System.nanoTime()
                val dt = (now - last) / 1e9
                last = now
                while (true) {
                    val e = events.poll() ?: break
                    e.run()
                }
                gfx.begin(canvas)
                game.frame(dt, gfx)
                atTitle = game.isAtTitle
            } finally {
                try {
                    holder.unlockCanvasAndPost(canvas)
                } catch (_: Exception) {
                }
            }
        }
    }

    // -------------------------------------------------------------------- input

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                val id = e.getPointerId(i)
                val x = e.getX(i)
                val y = e.getY(i)
                events.add(Runnable { game.pointerDown(id, x, y) })
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) {
                    val id = e.getPointerId(i)
                    val x = e.getX(i)
                    val y = e.getY(i)
                    events.add(Runnable { game.pointerMove(id, x, y) })
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val id = e.getPointerId(e.actionIndex)
                events.add(Runnable { game.pointerUp(id) })
            }
            MotionEvent.ACTION_CANCEL -> events.add(Runnable { game.pointerCancelAll() })
        }
        return true
    }

    private fun mapKey(code: Int): Int = when (code) {
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> Game.K_LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> Game.K_RIGHT
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> Game.K_UP
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> Game.K_DOWN
        KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_A -> Game.K_JUMP
        KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_E, KeyEvent.KEYCODE_SHIFT_LEFT -> Game.K_SLOW
        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_P -> Game.K_PAUSE
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> Game.K_OK
        else -> -1
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val k = mapKey(keyCode)
        if (k < 0) return super.onKeyDown(keyCode, event)
        if (event.repeatCount == 0) events.add(Runnable { game.key(k, true) })
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        val k = mapKey(keyCode)
        if (k < 0) return super.onKeyUp(keyCode, event)
        events.add(Runnable { game.key(k, false) })
        return true
    }

    override fun onGenericMotionEvent(e: MotionEvent): Boolean {
        if (e.isFromSource(InputDevice.SOURCE_JOYSTICK) && e.actionMasked == MotionEvent.ACTION_MOVE) {
            val x = (e.getAxisValue(MotionEvent.AXIS_X) + e.getAxisValue(MotionEvent.AXIS_HAT_X)).coerceIn(-1f, 1f)
            val y = (e.getAxisValue(MotionEvent.AXIS_Y) + e.getAxisValue(MotionEvent.AXIS_HAT_Y)).coerceIn(-1f, 1f)
            events.add(Runnable { game.axis(x, y) })
            return true
        }
        return super.onGenericMotionEvent(e)
    }
}
