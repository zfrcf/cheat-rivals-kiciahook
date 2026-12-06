package app.castlibre.android

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder

class CastLibreApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        CastEngine.get(this)
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components { add(VideoFrameDecoder.Factory()) }
        .crossfade(true)
        .build()
}

/** Particularités des téléphones Honor (MagicOS) et Huawei (EMUI / HarmonyOS). */
object Phone {
    private val maker = (Build.MANUFACTURER ?: "").lowercase()
    private val brand = (Build.BRAND ?: "").lowercase()
    val isHonor: Boolean get() = "honor" in maker || "honor" in brand
    val isHuawei: Boolean get() = !isHonor && ("huawei" in maker || "huawei" in brand)
    /** Ces surcouches ferment les applis en arrière-plan sauf réglage manuel. */
    val hasAggressiveBattery: Boolean get() = isHonor || isHuawei ||
        listOf("xiaomi", "redmi", "poco", "oppo", "realme", "oneplus", "vivo", "samsung").any { it in maker || it in brand }
}

class MainActivity : ComponentActivity() {
    companion object {
        const val ACTION_STOP_ALL = "app.castlibre.STOP_ALL"
    }

    private lateinit var engine: CastEngine
    val ui = UiState()

    private val projectionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK && res.data != null) {
            val i = Intent(this, CastService::class.java)
                .setAction(CastService.ACTION_MIRROR)
                .putExtra(CastService.EXTRA_CODE, res.resultCode)
                .putExtra(CastService.EXTRA_DATA, res.data)
            ContextCompat.startForegroundService(this, i)
        } else {
            engine.say("Recopie annulée")
        }
    }

    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Android 15 impose l'affichage bord à bord : barres système transparentes, l'interface gère les marges.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        engine = CastEngine.get(this)
        setContent { CastLibreTheme { AppUi(engine, this) } }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (savedInstanceState == null) handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        ui.batteryOk = batteryUnrestricted()
        ui.launchTipDone = getSharedPreferences("castlibre", MODE_PRIVATE).getBoolean("launch_tip_done", false)
        // Retour dans l'appli : on relance une recherche si la liste est vide.
        if (engine.devices.value.isEmpty()) engine.scan()
    }

    // ------------------------------------------------------------------ Batterie (MagicOS, EMUI…)

    fun batteryUnrestricted(): Boolean {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(packageName)
    }

    /** Demande « Batterie : sans restriction », sinon ouvre la liste des optimisations. */
    @SuppressLint("BatteryLife")
    fun requestBatteryUnrestricted() {
        launchFirst(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")),
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            appDetails(),
        )
    }

    /** Honor / Huawei : « Lancement des applications » (sinon la fiche de l'appli). */
    fun openAppLaunchSettings() {
        getSharedPreferences("castlibre", MODE_PRIVATE).edit().putBoolean("launch_tip_done", true).apply()
        ui.launchTipDone = true
        val ok = launchFirst(
            Intent().setComponent(ComponentName("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity")),
            Intent().setComponent(ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity")),
            Intent().setComponent(ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity")),
        )
        if (ok) engine.say("CastLibre › désactive « Gérer automatiquement » › laisse les 3 options activées")
        else {
            launchFirst(appDetails())
            engine.say("Batterie › Lancement des applications › CastLibre › Gérer manuellement")
        }
    }

    fun dismissLaunchTip() {
        getSharedPreferences("castlibre", MODE_PRIVATE).edit().putBoolean("launch_tip_done", true).apply()
        ui.launchTipDone = true
    }

    private fun appDetails() = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))

    private fun launchFirst(vararg intents: Intent): Boolean {
        for (i in intents) {
            try { startActivity(i); return true } catch (_: Exception) { }
        }
        return false
    }

    @Suppress("DEPRECATION")
    private fun handleIntent(intent: Intent?) {
        intent ?: return
        when (intent.action) {
            ACTION_STOP_ALL -> engine.stopAll()
            Intent.ACTION_SEND -> {
                val stream: Uri? = intent.getParcelableExtra(Intent.EXTRA_STREAM)
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                when {
                    stream != null -> engine.castUri(stream, intent.type)
                    text != null && app.castlibre.core.YouTubeLinks.videoId(text) != null && app.castlibre.core.YouTubeLinks.looksLikeYouTube(text) ->
                        engine.castYouTube(text)
                    text != null -> {
                        val url = Regex("https?://\\S+").find(text)?.value
                        if (url != null && engine.isDirectMedia(url)) engine.castLink(url)
                        else if (url != null) ui.openInternet(url)
                        else engine.say("Rien à caster dans ce texte")
                    }
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris: List<Uri> = intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM) ?: arrayListOf()
                if (uris.isEmpty()) return
                val images = uris.filter { (contentResolver.getType(it) ?: intent.type ?: "").startsWith("image/") }
                if (images.isNotEmpty()) engine.showPhotos(images) else engine.castUri(uris.first(), intent.type)
            }
            Intent.ACTION_VIEW -> intent.data?.let { engine.castUri(it, intent.type) }
        }
    }

    /** Les touches volume règlent le son de la TV pendant une diffusion. */
    private fun tvVolumeKey(keyCode: Int): Boolean =
        (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) &&
            engine.nowPlaying.value.let { it != null && it.kind != NowKind.YOUTUBE && it.kind != NowKind.MIRROR }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (tvVolumeKey(keyCode)) { engine.volumeStep(keyCode == KeyEvent.KEYCODE_VOLUME_UP); return true }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        if (tvVolumeKey(keyCode)) true else super.onKeyUp(keyCode, event)

    fun requestMirror() {
        val mpm = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(mpm.createScreenCaptureIntent())
    }

    /** Projection intégrée d'Android (Miracast / Smart View / Chromecast), avec le son. */
    fun openNativeCast() {
        if (Phone.isHonor || Phone.isHuawei) {
            // MagicOS / EMUI : la « Projection » se lance depuis le Centre de contrôle, pas depuis les réglages Android.
            val ok = launchFirst(
                Intent().setClassName("com.hihonor.android.airsharing", "com.hihonor.android.airsharing.client.SettingsActivity"),
                Intent().setClassName("com.huawei.android.airsharing", "com.huawei.android.airsharing.client.SettingsActivity"),
                Intent(Settings.ACTION_CAST_SETTINGS),
            )
            engine.say(if (ok) "Si ta TV n'apparaît pas : glisse depuis le haut à droite › Centre de contrôle › « Projection »"
                else "Glisse depuis le haut à droite › Centre de contrôle › « Projection »")
            return
        }
        val ok = launchFirst(
            Intent(Settings.ACTION_CAST_SETTINGS),
            Intent("android.settings.WIFI_DISPLAY_SETTINGS"),
            Intent(Settings.ACTION_WIRELESS_SETTINGS),
        )
        if (!ok) engine.say("Projection intégrée introuvable : cherche « Smart View », « Projection » ou « Caster » dans les réglages rapides")
    }

    fun openYouTubeApp() {
        val i = packageManager.getLaunchIntentForPackage("com.google.android.youtube")
            ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://m.youtube.com"))
        runCatching { startActivity(i) }
    }

    fun keepUriPermission(uri: Uri) {
        runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }
}
