package app.cristal.util

import android.content.Context
import android.content.Intent
import app.cristal.data.Prefs

/** Modules activables, avec l'étape de livraison prévue. */
object Features {
    /** Étape actuellement livrée (1 = launcher, 2 = centres, 3 = verrouillage, 4 = Dynamic Island et gestes). */
    const val CURRENT_STEP = 4

    data class Module(val label: String, val subtitle: String, val pref: Prefs.BoolPref, val step: Int) {
        val available get() = step <= CURRENT_STEP
    }

    fun modules(p: Prefs) = listOf(
        Module("Centre de contrôle", "Glisser depuis le coin supérieur droit", p.modControlCenter, 2),
        Module("Centre de notifications", "Glisser depuis le haut, à gauche ou au milieu", p.modNotifCenter, 2),
        Module("Écran de verrouillage", "Horloge, notifications, lampe et appareil photo", p.modLockscreen, 3),
        Module("Dynamic Island", "Musique, minuteur et appels autour de la caméra", p.modDynamicIsland, 4),
        Module("Îlot visible au repos", "Pastille noire permanente autour de la caméra", p.islandIdle, 4),
        Module("Barre d'accueil et gestes", "Barre en bas : glisser = accueil, glisser-maintenir = multitâche, glisser latéral = app précédente", p.modHomeBar, 4),
        Module("Barre d'état façon iOS", "Sur l'écran d'accueil et l'écran verrouillé", p.modStatusBar, 4),
    )

    private val saved = mutableMapOf<String, Boolean>()

    fun restoreModules(p: Prefs) {
        listOf(p.modControlCenter, p.modNotifCenter, p.modLockscreen, p.modDynamicIsland).forEach { it.value = true }
    }

    /** « Revenir à EMUI » : coupe tout d'un coup et rend l'écran d'accueil au launcher Huawei. */
    fun revertToEmui(context: Context) {
        val p = app.cristal.CristalApp.instance.prefs
        modules(p).forEach { it.pref.value = false }
        ModuleBus.disableAccessibility()
        Launcher.setHomeEnabled(context, false)
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val huawei = context.packageManager.getLaunchIntentForPackage("com.huawei.android.launcher")
        Launcher.safeStart(context, home) || (huawei != null && Launcher.safeStart(context, huawei))
    }
}

/** Point d'accroche pour les services des étapes suivantes. */
object ModuleBus {
    var onDisableAccessibility: (() -> Unit)? = null
    fun disableAccessibility() { onDisableAccessibility?.invoke() }
}
