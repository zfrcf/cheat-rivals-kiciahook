package app.castlibre.android

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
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
        // Retour dans l'appli : on relance une recherche si la liste est vide.
        if (engine.devices.value.isEmpty()) engine.scan()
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
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (engine.nowPlaying.value != null && engine.nowPlaying.value?.kind != NowKind.YOUTUBE) {
                if (event.action == KeyEvent.ACTION_DOWN) engine.volumeStep(event.keyCode == KeyEvent.KEYCODE_VOLUME_UP)
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    fun requestMirror() {
        val mpm = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(mpm.createScreenCaptureIntent())
    }

    /** Projection intégrée d'Android (Miracast / Smart View / Chromecast), avec le son. */
    fun openNativeCast() {
        val tries = listOf(
            Intent(Settings.ACTION_CAST_SETTINGS),
            Intent("android.settings.WIFI_DISPLAY_SETTINGS"),
            Intent().setClassName("com.huawei.android.airsharing", "com.huawei.android.airsharing.client.SettingsActivity"),
            Intent(Settings.ACTION_WIRELESS_SETTINGS),
        )
        for (i in tries) {
            try { startActivity(i); return } catch (_: Exception) { }
        }
        engine.say("Projection intégrée introuvable : cherche « Smart View », « Projection » ou « Caster » dans les réglages rapides")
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
