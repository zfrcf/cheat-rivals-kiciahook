package app.cristal.util

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import app.cristal.services.CristalNotificationListener

object Permissions {
    fun notificationAccess(c: Context): Boolean {
        val flat = Settings.Secure.getString(c.contentResolver, "enabled_notification_listeners") ?: return false
        return flat.split(':').any { ComponentName.unflattenFromString(it)?.packageName == c.packageName }
    }

    fun accessibility(c: Context): Boolean {
        val flat = Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return flat.split(':').any { ComponentName.unflattenFromString(it)?.packageName == c.packageName }
    }

    fun overlay(c: Context) = Settings.canDrawOverlays(c)
    fun writeSettings(c: Context) = Settings.System.canWrite(c)
    fun battery(c: Context) = c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName)
    fun defaultLauncher(c: Context) = Launcher.isDefaultLauncher(c)

    /** Demande du rôle « écran d'accueil » : doit être lancée avec startActivityForResult (sinon Android l'ignore). */
    fun homeRoleIntent(c: Context): Intent? {
        val rm = c.getSystemService(RoleManager::class.java) ?: return null
        return if (rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) rm.createRequestRoleIntent(RoleManager.ROLE_HOME) else null
    }

    /** Repli : écran « Applications par défaut » (fonctionne sur EMUI), puis réglage d'accueil générique. */
    fun homeIntent(c: Context): Intent = Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)

    fun openHomeSettings(c: Context) {
        if (!Launcher.safeStart(c, Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)))
            if (!Launcher.safeStart(c, Intent(Settings.ACTION_HOME_SETTINGS))) Launcher.safeStart(c, Intent(Settings.ACTION_SETTINGS))
    }

    fun notificationIntent() = Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
    fun accessibilityIntent() = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    fun overlayIntent(c: Context) = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${c.packageName}"))
    fun writeSettingsIntent(c: Context) = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${c.packageName}"))
    @Suppress("BatteryLife")
    fun batteryIntent(c: Context) = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${c.packageName}"))

    /** Écrans propres à EMUI (gestionnaire de lancement d'apps). Plusieurs variantes selon la version. */
    fun emuiStartupIntents(c: Context): List<Intent> = listOf(
        ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
        ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity"),
        ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
        ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.bootstart.BootStartActivity"),
    ).map { Intent().setComponent(it) } + Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${c.packageName}"))

    fun openFirst(c: Context, intents: List<Intent>): Boolean = intents.any { Launcher.safeStart(c, it) }

    fun isHuawei() = android.os.Build.MANUFACTURER.equals("HUAWEI", true) || android.os.Build.MANUFACTURER.equals("HONOR", true)
}
