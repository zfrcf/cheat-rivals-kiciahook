package app.craftlibre.android

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.craftlibre.android.ui.*

class MainActivity : ComponentActivity() {
    override fun onCreate(etat: Bundle?) {
        super.onCreate(etat)
        setContent { ThemeCraftLibre { Navigation() } }
    }

    override fun onResume() {
        super.onResume()
        Gestionnaire.rafraichir()
    }
}

/** « accueil », « creer », « adresse », « aide » ou « serveur/ID ». */
@Composable
private fun Navigation() {
    var ecran by rememberSaveable { mutableStateOf("accueil") }
    var avant by rememberSaveable { mutableStateOf("accueil") }
    fun aller(e: String) { avant = ecran; ecran = e }
    fun retour() { ecran = if (ecran == "adresse" && avant != "adresse") avant else "accueil" }
    BackHandler(ecran != "accueil") { retour() }
    val vues by Gestionnaire.vues.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(C.fond).systemBarsPadding()) {
        when {
            ecran == "creer" -> EcranCreation(::retour) { id -> ecran = "serveur/$id" }
            ecran == "adresse" -> EcranPlayit(::retour)
            ecran == "aide" -> EcranAide(::retour) { aller("adresse") }
            ecran.startsWith("serveur/") -> {
                val v = vues.firstOrNull { it.s.id == ecran.substringAfter('/') }
                if (v != null) EcranServeur(v, ::retour) { aller("adresse") } else LaunchedEffect(Unit) { ecran = "accueil" }
            }
            else -> EcranAccueil(vues, { aller("creer") }, { aller("serveur/$it") }, { aller("aide") })
        }
    }
}

fun Context.copier(texte: String, mot: String = "Adresse copiée") {
    getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("CraftLibre", texte))
    Toast.makeText(this, mot, Toast.LENGTH_SHORT).show()
}

fun Context.partager(texte: String) {
    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texte), "Envoyer l'adresse"))
}

fun Context.ouvrirLien(url: String) {
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { copier(url, "Aucun navigateur : lien copié") }
}

fun Context.batterieLibre() = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)

@SuppressLint("BatteryLife")
fun Context.demanderBatterie() {
    runCatching { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))) }
        .onFailure { runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } }
}

/** EMUI ne prévient pas Android de son propre mode Économie : il le note dans « SmartModeStatus » (4 = actif). */
fun Context.economieActive() = getSystemService(PowerManager::class.java).isPowerSaveMode ||
    runCatching { Settings.System.getInt(contentResolver, "SmartModeStatus", 0) == 4 }.getOrDefault(false)

fun Context.ouvrirBatterie() {
    val essais = listOf(
        Intent().setComponent(ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.power.ui.HwPowerManagerActivity")),
        Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS), Intent(Intent.ACTION_POWER_USAGE_SUMMARY),
    )
    for (i in essais) if (runCatching { startActivity(i) }.isSuccess) return
}

val estHuawei get() = android.os.Build.MANUFACTURER.lowercase() in listOf("huawei", "honor")

/** Huawei et Honor coupent les applis en fond malgré tout : l'écran à régler est chez eux. */
fun Context.ouvrirLancementHuawei() {
    val ecrans = listOf(
        "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        "com.huawei.systemmanager" to "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity",
        "com.hihonor.systemmanager" to "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        "com.huawei.systemmanager" to "com.huawei.systemmanager.optimize.process.ProtectActivity",
    )
    for ((p, c) in ecrans) if (runCatching { startActivity(Intent().setComponent(ComponentName(p, c))) }.isSuccess) return
    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
}
