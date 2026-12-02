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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Service d'accessibilité : zones de geste en haut de l'écran et panneaux superposés
 * (centre de contrôle, centre de notifications). Ne lit aucun contenu d'écran.
 */
class CristalAccessibilityService : AccessibilityService() {
    // AndroidUiDispatcher fournit l'horloge d'images nécessaire aux animations Compose (Animatable)
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + androidx.compose.ui.platform.AndroidUiDispatcher.Main)
    private lateinit var wm: WindowManager
    private var triggerCc: OverlayWindow? = null
    private var triggerNc: OverlayWindow? = null
    private var panel: OverlayWindow? = null
    private var island: OverlayWindow? = null
    private var homeBar: OverlayWindow? = null
    private var multitask: OverlayWindow? = null
    /** Historique des apps au premier plan (plus récente en tête), pour le multitâche et le changement d'app. */
    val recents = kotlinx.coroutines.flow.MutableStateFlow<List<String>>(emptyList())
    private var switchIndex = 0
    private val homePackages by lazy {
        packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0).map { it.activityInfo.packageName }.toSet()
    }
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
        scope.launch { prefs.modDynamicIsland.flow.collect { updateIsland(it) } }
        scope.launch { prefs.modHomeBar.flow.collect { updateHomeBar(it) } }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString() ?: return
            val cls = event.className?.toString().orEmpty()
            if (pkg == packageName || pkg == "com.android.systemui" || pkg in homePackages || cls.contains("Keyboard", true) || cls.startsWith("android.widget") || cls.startsWith("android.app.Dialog")) {
                if (pkg in homePackages) switchIndex = 0
                return
            }
            if (packageManager.getLaunchIntentForPackage(pkg) == null) return
            foregroundPackage = pkg
            if (recents.value.firstOrNull() != pkg) { recents.value = (listOf(pkg) + recents.value.filter { it != pkg }).take(15) }
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        if (instance === this) instance = null
        runCatching { unregisterReceiver(screenReceiver) }
        triggerCc?.dispose(); triggerNc?.dispose(); panel?.dispose(); island?.dispose(); homeBar?.dispose(); multitask?.dispose()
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

    // ---------------- Étape 4 : Dynamic Island, barre d'accueil, multitâche

    private fun updateIsland(on: Boolean) {
        island?.dispose(); island = null
        if (!on) return
        val prefs = CristalApp.instance.prefs
        island = OverlayWindow(this, wm, OverlayWindow.params(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            android.view.Gravity.TOP or android.view.Gravity.CENTER_HORIZONTAL)).also {
            it.showCompose {
                val idle by prefs.islandIdle.flow.collectAsState()
                CristalTheme { app.cristal.ui.island.DynamicIsland(idle) { pkg -> openPackage(pkg) } }
            }
        }
    }

    private fun updateHomeBar(on: Boolean) {
        homeBar?.dispose(); homeBar = null
        if (!on) return
        val h = (26 * resources.displayMetrics.density).toInt()
        homeBar = OverlayWindow(this, wm, OverlayWindow.params(WindowManager.LayoutParams.MATCH_PARENT, h, android.view.Gravity.BOTTOM)).also {
            it.showView(app.cristal.ui.gestures.HomeBarView(this,
                onHome = { closeMultitask(); performGlobalAction(GLOBAL_ACTION_HOME) },
                onMultitask = { showMultitask() },
                onSwitch = { dir -> switchApp(dir) }))
        }
    }

    private fun switchApp(dir: Int) {
        val list = recents.value
        if (list.size < 2) return
        switchIndex = (switchIndex + dir).coerceIn(0, list.lastIndex)
        if (switchIndex == 0 && dir > 0) switchIndex = 1
        openPackage(list[switchIndex], keepOrder = true)
    }

    fun openPackage(pkg: String, keepOrder: Boolean = false) {
        val i = packageManager.getLaunchIntentForPackage(pkg) ?: return
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        runCatching { startActivity(i) }
        if (!keepOrder) switchIndex = 0
    }

    fun showMultitask() {
        if (multitask != null) return
        closePanel(immediate = true)
        multitask = OverlayWindow(this, wm, OverlayWindow.params(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, OverlayWindow.TOP_START)).also {
            it.showCompose {
                val list by recents.collectAsState()
                CristalTheme {
                    app.cristal.ui.gestures.MultitaskScreen(list,
                        onOpen = { pkg -> closeMultitask(); openPackage(pkg) },
                        onClose = { pkg ->
                            recents.value = recents.value - pkg
                            runCatching { getSystemService(android.app.ActivityManager::class.java).killBackgroundProcesses(pkg) }
                        },
                        onDismiss = { closeMultitask(); performGlobalAction(GLOBAL_ACTION_HOME) })
                }
            }
        }
    }

    fun closeMultitask() { multitask?.dispose(); multitask = null }

    companion object {
        @Volatile var instance: CristalAccessibilityService? = null
            private set
    }
}
