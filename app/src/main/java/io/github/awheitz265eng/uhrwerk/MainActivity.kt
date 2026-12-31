package io.github.awheitz265eng.uhrwerk

import android.app.Activity
import android.media.AudioManager
import android.os.Bundle
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.core.util.Consumer
import androidx.window.java.layout.WindowInfoTrackerCallbackAdapter
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo

/**
 * Single full-screen activity. It survives folding, unfolding and rotation without being recreated
 * (see configChanges in the manifest) and tells the game where the hinge is in tabletop posture.
 */
class MainActivity : Activity() {
    private lateinit var view: GameView
    private var tracker: WindowInfoTrackerCallbackAdapter? = null

    private val foldListener = Consumer<WindowLayoutInfo> { info ->
        val fold = info.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull()
        val tabletop = fold != null &&
            fold.state == FoldingFeature.State.HALF_OPENED &&
            fold.orientation == FoldingFeature.Orientation.HORIZONTAL
        view.setHinge(if (tabletop) fold?.bounds else null)
    }

    private val backCallback = OnBackInvokedCallback {
        if (!view.handleBack()) finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setDecorFitsSystemWindows(false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val attrs = window.attributes
        attrs.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        window.attributes = attrs
        volumeControlStream = AudioManager.STREAM_MUSIC

        view = GameView(this)
        setContentView(view)
        hideSystemBars()

        onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, backCallback)
        tracker = WindowInfoTrackerCallbackAdapter(WindowInfoTracker.getOrCreate(this))
    }

    private fun hideSystemBars() {
        val controller = window.insetsController ?: return
        controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsets.Type.systemBars())
    }

    override fun onStart() {
        super.onStart()
        tracker?.addWindowLayoutInfoListener(this, mainExecutor, foldListener)
    }

    override fun onStop() {
        tracker?.removeWindowLayoutInfoListener(foldListener)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        view.resume()
    }

    override fun onPause() {
        view.pause()
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars() else view.autoPause()
    }

    override fun onDestroy() {
        onBackInvokedDispatcher.unregisterOnBackInvokedCallback(backCallback)
        super.onDestroy()
    }
}
