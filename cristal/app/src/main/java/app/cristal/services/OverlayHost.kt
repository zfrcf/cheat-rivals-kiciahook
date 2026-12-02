package app.cristal.services

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/** Cycle de vie minimal pour héberger Compose dans une fenêtre de service. */
class OverlayLifecycle : LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val ssrc = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = ssrc.savedStateRegistry
    init {
        ssrc.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
    }
    fun destroy() { registry.currentState = Lifecycle.State.DESTROYED }
}

/** Fenêtre de superposition d'accessibilité (au-dessus de la barre d'état et des apps). */
class OverlayWindow(
    private val context: Context,
    private val wm: WindowManager,
    val params: WindowManager.LayoutParams,
) {
    private val owner = OverlayLifecycle()
    var view: View? = null
        private set
    val attached get() = view?.isAttachedToWindow == true

    fun showCompose(content: @Composable () -> Unit) {
        if (view != null) return
        val cv = ComposeView(context).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent(content)
        }
        view = cv
        runCatching { wm.addView(cv, params) }.onFailure { view = null }
    }

    fun showView(v: View) {
        if (view != null) return
        view = v
        runCatching { wm.addView(v, params) }.onFailure { view = null }
    }

    fun update() { view?.let { v -> runCatching { wm.updateViewLayout(v, params) } } }

    fun setTouchable(touchable: Boolean) {
        val f = if (touchable) params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        else params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        if (f != params.flags) { params.flags = f; update() }
    }

    fun remove() {
        view?.let { runCatching { wm.removeViewImmediate(it) } }
        view = null
    }

    fun dispose() { remove(); owner.destroy() }

    companion object {
        fun params(w: Int, h: Int, gravity: Int, focusable: Boolean = false, touchable: Boolean = true): WindowManager.LayoutParams {
            var flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
            if (!focusable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            if (!touchable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            return WindowManager.LayoutParams(w, h, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, flags, PixelFormat.TRANSLUCENT).apply {
                this.gravity = gravity
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val TOP_START = Gravity.TOP or Gravity.START
    }
}
