package app.cristal

import android.app.Application
import app.cristal.data.AppRepository
import app.cristal.data.LayoutStore
import app.cristal.data.NotificationStore
import app.cristal.data.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class CristalApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    lateinit var prefs: Prefs
    lateinit var apps: AppRepository
    lateinit var layout: LayoutStore
    val notifications = NotificationStore()
    val media by lazy { app.cristal.data.MediaWatcher(this) }
    val toggles by lazy { app.cristal.data.SystemToggles(this) }
    val weather by lazy { app.cristal.data.Weather(this, prefs) }

    override fun onCreate() {
        super.onCreate()
        instance = this
        installCrashLog()
        prefs = Prefs(this)
        apps = AppRepository(this, prefs, scope)
        layout = LayoutStore(this, apps, prefs, scope)
        app.cristal.ui.lock.LockController.register(this)
    }

    /** Journal des plantages, lisible sans câble : Android/data/app.cristal.launcher/files/plantages.txt */
    fun crashFile() = java.io.File(getExternalFilesDir(null) ?: filesDir, "plantages.txt")

    private fun installCrashLog() {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                val sw = java.io.StringWriter(); e.printStackTrace(java.io.PrintWriter(sw))
                val f = crashFile()
                if (f.length() > 200_000) f.delete()
                f.appendText("=== ${java.util.Date()} · ${BuildConfig.VERSION_NAME} · thread ${t.name}\n$sw\n")
            }
            prev?.uncaughtException(t, e)
        }
    }

    companion object {
        lateinit var instance: CristalApp
            private set
    }
}
