package app.cristal.services

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.compose.animation.core.spring
import app.cristal.CristalApp
import app.cristal.ui.panels.PanelRoot
import app.cristal.ui.panels.Panels
import app.cristal.ui.theme.CristalTheme
import app.cristal.util.ModuleBus
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Service d'accessibilité : zones de geste en haut de l'écran et panneaux superposés
 * (centre de contrôle, centre de notifications). Ne lit aucun contenu d'écran.
 */
class CristalAccessibilityService : AccessibilityService() {
    private val scope = MainScope()
    private lateinit var wm: WindowManager
    private var triggerCc: OverlayWindow? = null
    private var triggerNc: OverlayWindow? = null
    private var panel: OverlayWindow? = null
    var foregroundPackage: String = ""
        private set

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { if (i.action == Intent.ACTION_SCREEN_OFF) closePanel(immediate = true) }
    }

    override fun onServiceConnected() {
        instance = this
        wm = getSystemService(WindowManager::class.java)
        ModuleBus.onDisableAccessibility = { runCatching { disableSelf() } }
        Panels.close = { closePanel() }
        registerReceiver(screenReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
        val prefs = CristalApp.instance.prefs
        scope.launch {
            combine(prefs.modControlCenter.flow, prefs.modNotifCenter.flow) { a, b -> a to b }.collect { updateTriggers() }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            event.packageName?.toString()?.let { if (it != packageName) foregroundPackage = it }
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        if (instance === this) instance = null
        runCatching { unregisterReceiver(screenReceiver) }
        triggerCc?.dispose(); triggerNc?.dispose(); panel?.dispose()
        scope.cancel()
        super.onDestroy()
    }

    private fun statusBarHeight(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else (24 * resources.displayMetrics.density).toInt()
    }

    fun updateTriggers() {
        val prefs = CristalApp.instance.prefs
        val w = resources.displayMetrics.widthPixels
        val h = statusBarHeight()
        val ccW = (w * 0.36f).toInt()
        triggerCc?.dispose(); triggerCc = null
        triggerNc?.dispose(); triggerNc = null
        if (prefs.modControlCenter.value) {
            triggerCc = OverlayWindow(this, wm, OverlayWindow.params(ccW, h, OverlayWindow.TOP_START).apply { x = w - ccW; y = 0 }).also {
                it.showView(triggerView(Panels.Kind.CONTROLE))
            }
        }
        if (prefs.modNotifCenter.value) {
            val ncW = if (prefs.modControlCenter.value) w - ccW else w
            triggerNc = OverlayWindow(this, wm, OverlayWindow.params(ncW, h, OverlayWindow.TOP_START).apply { x = 0; y = 0 }).also {
                it.showView(triggerView(Panels.Kind.NOTIFICATIONS))
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun triggerView(kind: Panels.Kind): View = View(this).apply {
        var downY = 0f
        var started = false
        var vt: VelocityTracker? = null
        val distance = resources.displayMetrics.heightPixels * 0.32f
        val slop = 6 * resources.displayMetrics.density
        setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downY = e.rawY; started = false; vt = VelocityTracker.obtain(); vt?.addMovement(e) }
                MotionEvent.ACTION_MOVE -> {
                    vt?.addMovement(e)
                    val dy = e.rawY - downY
                    if (!started && dy > slop) { started = true; openPanel(kind) }
                    if (started) { val p = (dy / distance).coerceIn(0f, 1f); scope.launch { Panels.progress.snapTo(p) } }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    vt?.addMovement(e); vt?.computeCurrentVelocity(1000)
                    val v = vt?.yVelocity ?: 0f
                    vt?.recycle(); vt = null
                    if (started) {
                        if (Panels.progress.value > 0.3f || v > 900f) settleOpen() else closePanel()
                    }
                }
            }
            true
        }
    }

    fun openPanel(kind: Panels.Kind) {
        Panels.kind = kind
        CristalApp.instance.toggles.refresh()
        if (panel == null) {
            panel = OverlayWindow(this, wm, OverlayWindow.params(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, OverlayWindow.TOP_START)).also {
                it.showCompose { CristalTheme { PanelRoot(this) } }
            }
        }
    }

    fun settleOpen() { scope.launch { Panels.progress.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 500f)) } }

    fun closePanel(immediate: Boolean = false) {
        scope.launch {
            if (!immediate) Panels.progress.animateTo(0f, spring(dampingRatio = 1f, stiffness = 600f)) else Panels.progress.snapTo(0f)
            panel?.dispose(); panel = null
            Panels.kind = null
        }
    }

    /** Démarre une activité depuis un panneau puis le referme. */
    fun launchAndClose(intent: Intent) {
        runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        closePanel()
    }

    companion object {
        @Volatile var instance: CristalAccessibilityService? = null
            private set
    }
}
