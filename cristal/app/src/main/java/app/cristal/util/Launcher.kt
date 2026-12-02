package app.cristal.util

import android.app.ActivityOptions
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Rect
import android.net.Uri
import android.os.Process
import android.provider.Settings
import android.view.View
import android.widget.Toast
import app.cristal.CristalApp
import app.cristal.data.AppInfo

object Launcher {
    fun launch(context: Context, app: AppInfo, view: View? = null, bounds: Rect? = null) {
        val la = context.getSystemService(LauncherApps::class.java)
        val opts = if (view != null && bounds != null)
            ActivityOptions.makeClipRevealAnimation(view, bounds.left, bounds.top, bounds.width(), bounds.height()).toBundle()
        else null
        try {
            la.startMainActivity(app.component, app.user, bounds, opts)
            CristalApp.instance.prefs.incLaunch(app.key)
        } catch (e: Exception) {
            Toast.makeText(context, "Impossible d'ouvrir ${app.label}", Toast.LENGTH_SHORT).show()
        }
    }

    fun appInfo(context: Context, app: AppInfo) {
        context.getSystemService(LauncherApps::class.java).startAppDetailsActivity(app.component, app.user, null, null)
    }

    fun uninstall(context: Context, app: AppInfo) {
        val i = Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (app.user != Process.myUserHandle()) i.putExtra(Intent.EXTRA_USER, app.user)
        safeStart(context, i)
    }

    fun safeStart(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (e: ActivityNotFoundException) { false } catch (e: SecurityException) { false }

    fun openUrl(context: Context, url: String) = safeStart(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    fun webSearch(context: Context, q: String) {
        val i = Intent(Intent.ACTION_WEB_SEARCH).putExtra("query", q)
        if (!safeStart(context, i)) openUrl(context, "https://duckduckgo.com/?q=" + Uri.encode(q))
    }

    /** Raccourcis vers les réglages Android, proposés dans la recherche. */
    val settingsShortcuts: List<Pair<String, String>> = listOf(
        "Wi-Fi" to Settings.ACTION_WIFI_SETTINGS,
        "Bluetooth" to Settings.ACTION_BLUETOOTH_SETTINGS,
        "Données mobiles" to Settings.ACTION_DATA_ROAMING_SETTINGS,
        "Mode avion" to Settings.ACTION_AIRPLANE_MODE_SETTINGS,
        "Luminosité et affichage" to Settings.ACTION_DISPLAY_SETTINGS,
        "Sons et vibrations" to Settings.ACTION_SOUND_SETTINGS,
        "Notifications" to "android.settings.NOTIFICATION_SETTINGS",
        "Batterie" to Intent.ACTION_POWER_USAGE_SUMMARY,
        "Stockage" to Settings.ACTION_INTERNAL_STORAGE_SETTINGS,
        "Applications" to Settings.ACTION_APPLICATION_SETTINGS,
        "Localisation" to Settings.ACTION_LOCATION_SOURCE_SETTINGS,
        "Sécurité et confidentialité" to Settings.ACTION_SECURITY_SETTINGS,
        "Date et heure" to Settings.ACTION_DATE_SETTINGS,
        "Langue et clavier" to Settings.ACTION_LOCALE_SETTINGS,
        "Accessibilité" to Settings.ACTION_ACCESSIBILITY_SETTINGS,
        "Ne pas déranger" to "android.settings.ZEN_MODE_SETTINGS",
        "Fond d'écran Cristal" to "cristal:settings",
    )

    fun openSetting(context: Context, action: String) {
        if (action == "cristal:settings") {
            safeStart(context, Intent(context, app.cristal.ui.settings.SettingsActivity::class.java)); return
        }
        if (!safeStart(context, Intent(action))) safeStart(context, Intent(Settings.ACTION_SETTINGS))
    }

    /** Active ou désactive l'alias HOME : désactivé, Android redonne la main au launcher EMUI. */
    fun setHomeEnabled(context: Context, enabled: Boolean) {
        context.packageManager.setComponentEnabledSetting(
            ComponentName(context, "app.cristal.HomeAlias"),
            if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
    }

    fun isHomeEnabled(context: Context) = context.packageManager.getComponentEnabledSetting(
        ComponentName(context, "app.cristal.HomeAlias")
    ) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED

    fun isDefaultLauncher(context: Context): Boolean {
        val ri = context.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)
        return ri?.activityInfo?.packageName == context.packageName
    }
}
