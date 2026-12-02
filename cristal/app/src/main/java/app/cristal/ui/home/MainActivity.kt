package app.cristal.ui.home

import android.appwidget.AppWidgetHost
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import app.cristal.CristalApp
import app.cristal.ui.onboarding.OnboardingActivity
import app.cristal.ui.theme.CristalTheme

/** Masque la barre d'état EMUI quand la barre façon iOS est activée (écran d'accueil, verrouillage). */
fun applyStatusBar(activity: android.app.Activity) {
    val c = androidx.core.view.WindowCompat.getInsetsController(activity.window, activity.window.decorView)
    if (CristalApp.instance.prefs.modStatusBar.value) {
        c.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c.hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
    } else c.show(androidx.core.view.WindowInsetsCompat.Type.statusBars())
}

class MainActivity : ComponentActivity() {
    private lateinit var widgetHost: AppWidgetHost
    private var controller: HomeController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        widgetHost = AppWidgetHost(applicationContext, WIDGET_HOST_ID)
        // Écran d'accueil : le bouton retour ne quitte jamais (les BackHandler Compose restent prioritaires)
        onBackPressedDispatcher.addCallback(this) { }
        setContent {
            val scope = rememberCoroutineScope()
            val c = remember { HomeController(scope) }
            controller = c
            CristalTheme {
                CompositionLocalProvider(LocalWidgetHost provides widgetHost) {
                    HomeScreen(c)
                }
            }
        }
        if (!CristalApp.instance.prefs.onboardingDone.value) {
            startActivity(Intent(this, OnboardingActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        applyStatusBar(this)
    }

    override fun onStart() {
        super.onStart()
        runCatching { widgetHost.startListening() }
    }

    override fun onStop() {
        super.onStop()
        runCatching { widgetHost.stopListening() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) controller?.onHomePressed()
    }
}
