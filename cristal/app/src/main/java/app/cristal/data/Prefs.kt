package app.cristal.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Réglages persistants, exposés en StateFlow pour que l'interface se mette à jour en direct. */
class Prefs(context: Context) {
    private val sp: SharedPreferences = context.getSharedPreferences("cristal", Context.MODE_PRIVATE)

    inner class IntPref(private val key: String, def: Int) {
        private val f = MutableStateFlow(sp.getInt(key, def))
        val flow: StateFlow<Int> get() = f
        var value: Int
            get() = f.value
            set(v) { f.value = v; sp.edit().putInt(key, v).apply() }
    }

    inner class BoolPref(private val key: String, def: Boolean) {
        private val f = MutableStateFlow(sp.getBoolean(key, def))
        val flow: StateFlow<Boolean> get() = f
        var value: Boolean
            get() = f.value
            set(v) { f.value = v; sp.edit().putBoolean(key, v).apply() }
    }

    inner class StrPref(private val key: String, def: String) {
        private val f = MutableStateFlow(sp.getString(key, def) ?: def)
        val flow: StateFlow<String> get() = f
        var value: String
            get() = f.value
            set(v) { f.value = v; sp.edit().putString(key, v).apply() }
    }

    // Écran d'accueil
    val gridCols = IntPref("grid_cols", 4)
    val gridRows = IntPref("grid_rows", 6)
    val showLabels = BoolPref("show_labels", true)
    val badges = BoolPref("badges", true)

    // Icônes : "cristal" (masque arrondi), "systeme" (formes d'origine) ou nom de paquet d'un pack installé
    val iconPack = StrPref("icon_pack", "cristal")
    // "auto" (suit le thème), "clair", "sombre", "teinte"
    val iconStyle = StrPref("icon_style", "auto")
    val tintColor = IntPref("tint_color", 0xFFFFB340.toInt())

    // Apparence : "auto" (selon l'heure), "systeme", "clair", "sombre"
    val themeMode = StrPref("theme_mode", "systeme")
    val wallpaper = StrPref("wallpaper", "aurore")

    // Modules
    val modLockscreen = BoolPref("mod_lockscreen", true)
    val modControlCenter = BoolPref("mod_control_center", true)
    val modNotifCenter = BoolPref("mod_notif_center", true)
    val modDynamicIsland = BoolPref("mod_dynamic_island", true)
    val modHomeBar = BoolPref("mod_home_bar", false)
    val modStatusBar = BoolPref("mod_status_bar", false)
    val islandIdle = BoolPref("island_idle", true)
    val weatherCity = StrPref("weather_city", "")
    val quickNote = StrPref("quick_note", "")

    val onboardingDone = BoolPref("onboarding_done", false)
    val emuiChecklist = BoolPref("emui_checklist", false)

    // Compteurs d'ouverture (suggestions)
    fun launchCount(key: String) = sp.getInt("lc_$key", 0)
    fun incLaunch(key: String) { sp.edit().putInt("lc_$key", launchCount(key) + 1).putLong("ll_$key", System.currentTimeMillis()).apply() }
    fun lastLaunch(key: String) = sp.getLong("ll_$key", 0L)

    fun getString(key: String): String? = sp.getString(key, null)
    fun putString(key: String, v: String?) { sp.edit().putString(key, v).apply() }
}
