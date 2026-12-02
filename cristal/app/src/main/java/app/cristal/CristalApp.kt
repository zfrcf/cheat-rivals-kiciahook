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

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = Prefs(this)
        apps = AppRepository(this, prefs, scope)
        layout = LayoutStore(this, apps, prefs, scope)
        app.cristal.ui.lock.LockController.register(this)
    }

    companion object {
        lateinit var instance: CristalApp
            private set
    }
}
