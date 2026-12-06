package app.castlibre.android

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import app.castlibre.core.FrameHub
import java.io.ByteArrayOutputStream

/**
 * Garde le téléphone éveillé et joignable pendant la diffusion (sinon la TV perd la vidéo
 * quand l'écran s'éteint), et porte la recopie d'écran.
 */
class CastService : Service() {
    companion object {
        const val ACTION_KEEP = "app.castlibre.KEEP"
        const val ACTION_MIRROR = "app.castlibre.MIRROR"
        const val ACTION_STOP_MIRROR = "app.castlibre.STOP_MIRROR"
        const val ACTION_STOP = "app.castlibre.STOP"
        /** Bouton « Arrêter » de la notification : coupe tout sans rouvrir l'appli. */
        const val ACTION_STOP_ALL = "app.castlibre.STOP_ALL_FROM_NOTIF"
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
        private const val CHANNEL = "diffusion"
        private const val NOTIF_ID = 42
    }

    private var wifiLock: WifiManager.WifiLock? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var mirror: ScreenMirror? = null
    private var inForeground = false
    private val main = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val engine = CastEngine.get(this)
        when (intent?.action) {
            ACTION_STOP_ALL -> {
                engine.stopAll()
                mirror?.stop(); mirror = null
                shutdown(); return START_NOT_STICKY
            }
            ACTION_STOP -> {
                if (mirror == null) { shutdown(); return START_NOT_STICKY }
            }
            ACTION_STOP_MIRROR -> {
                mirror?.stop(); mirror = null
                engine.mirroring.value = false
                if (engine.nowPlaying.value == null) { shutdown(); return START_NOT_STICKY }
                goForeground(false)
            }
            ACTION_MIRROR -> {
                goForeground(true)
                val code = intent.getIntExtra(EXTRA_CODE, Activity.RESULT_CANCELED)
                @Suppress("DEPRECATION")
                val data: Intent? = intent.getParcelableExtra(EXTRA_DATA)
                if (data == null || code != Activity.RESULT_OK) { engine.say("Recopie refusée"); return START_NOT_STICKY }
                try {
                    val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                    val projection = mpm.getMediaProjection(code, data) ?: throw IllegalStateException("projection indisponible")
                    mirror?.stop()
                    mirror = ScreenMirror(this, projection, engine.server.frames) {
                        // Arrêt décidé par Android : écran verrouillé, « Arrêter le partage »…
                        main.post {
                            mirror = null
                            engine.onMirrorEnded()
                            if (engine.nowPlaying.value == null) shutdown() else goForeground(false)
                        }
                    }.also { it.start() }
                    engine.onMirrorStarted()
                } catch (e: Exception) {
                    Log.e("CastLibre", "recopie", e)
                    engine.say("Recopie impossible : ${e.message}")
                }
            }
            else -> goForeground(mirror != null)
        }
        return START_NOT_STICKY
    }

    private fun goForeground(withProjection: Boolean) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Diffusion vers la TV", NotificationManager.IMPORTANCE_LOW))
        }
        val engine = CastEngine.get(this)
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stop = PendingIntent.getService(this, 1, Intent(this, CastService::class.java).setAction(ACTION_STOP_ALL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val title = if (withProjection) "Recopie de l'écran en cours" else "Diffusion vers ${engine.target.value?.label ?: "la TV"}"
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title)
            .setContentText("Garde le Wi-Fi activé. Touchez pour ouvrir CastLibre.")
            .setContentIntent(open)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Arrêter", stop)
            .setOngoing(true)
            .setSilent(true)
            .build()
        val type = if (Build.VERSION.SDK_INT >= 29) {
            if (withProjection) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            else ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else 0
        ServiceCompat.startForeground(this, NOTIF_ID, n, type)
        inForeground = true
        acquireLocks()
    }

    @Suppress("DEPRECATION")
    private fun acquireLocks() {
        if (wifiLock == null) {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "castlibre:wifi").apply { setReferenceCounted(false); acquire() }
        }
        if (wakeLock == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "castlibre:serveur").apply { setReferenceCounted(false); acquire(6 * 60 * 60 * 1000L) }
        }
    }

    private fun shutdown() {
        mirror?.stop(); mirror = null
        runCatching { wifiLock?.release() }; wifiLock = null
        runCatching { wakeLock?.release() }; wakeLock = null
        if (inForeground) ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        inForeground = false
        stopSelf()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        mirror?.onRotation()
    }

    override fun onDestroy() {
        mirror?.stop()
        runCatching { wifiLock?.release() }
        runCatching { wakeLock?.release() }
        super.onDestroy()
    }
}

/** Capture de l'écran → images JPEG (≈ 12 par seconde) envoyées à la page récepteur. */
class ScreenMirror(
    private val context: Context,
    private val projection: MediaProjection,
    private val frames: FrameHub,
    private val onEnded: () -> Unit,
) {
    private val thread = HandlerThread("castlibre-mirror").apply { start() }
    private val handler = Handler(thread.looper)
    private var reader: ImageReader? = null
    private var display: VirtualDisplay? = null
    private var width = 0
    private var height = 0
    private var dpi = 0
    private var lastFrame = 0L
    @Volatile private var stopped = false

    /** Taille du contenu capturé : tout l'écran, ou une seule appli (partage partiel, Android 14+). */
    private var contentW = 0
    private var contentH = 0

    private fun computeSize() {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        var w: Int
        var h: Int
        if (Build.VERSION.SDK_INT >= 30) {
            val b = wm.maximumWindowMetrics.bounds
            w = b.width(); h = b.height()
        } else {
            val m = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(m)
            w = m.widthPixels; h = m.heightPixels
        }
        if (contentW > 0 && contentH > 0) { w = contentW; h = contentH }
        dpi = context.resources.displayMetrics.densityDpi
        val scale = minOf(1f, 1280f / maxOf(w, h))
        width = maxOf(2, ((w * scale).toInt() / 2) * 2)
        height = maxOf(2, ((h * scale).toInt() / 2) * 2)
    }

    fun start() {
        computeSize()
        projection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { stop(); onEnded() }
            // Android 14+ : l'utilisateur n'a partagé qu'une appli, ou elle a changé de taille.
            override fun onCapturedContentResize(w: Int, h: Int) {
                if (w <= 0 || h <= 0) return
                contentW = w; contentH = h
                applySize()
            }
        }, handler)
        val r = newReader()
        display = projection.createVirtualDisplay("CastLibre", width, height, dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, handler)
        frames.active = true
    }

    private fun newReader(): ImageReader {
        val r = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        r.setOnImageAvailableListener({ ir -> onImage(ir) }, handler)
        reader = r
        return r
    }

    fun onRotation() = handler.post {
        // Android 14+ envoie onCapturedContentResize (écran entier ou une seule appli) : il fait foi.
        if (contentW > 0) return@post
        applySize()
    }

    /** Android 14+ interdit de recréer l'écran virtuel : on le redimensionne. */
    private fun applySize() {
        if (stopped) return
        val oldW = width
        val oldH = height
        computeSize()
        if (width == oldW && height == oldH) return
        val old = reader
        val r = newReader()
        display?.resize(width, height, dpi)
        display?.surface = r.surface
        old?.close()
    }

    private fun onImage(ir: ImageReader) {
        val img = runCatching { ir.acquireLatestImage() }.getOrNull() ?: return
        try {
            val now = System.currentTimeMillis()
            // Encodage seulement si une TV regarde (ou pour la toute première image).
            if (now - lastFrame < 80 || (frames.viewers.get() == 0 && frames.frame != null && now - lastFrame < 1000)) return
            lastFrame = now
            val plane = img.planes[0]
            val pixelStride = plane.pixelStride
            val rowPadding = plane.rowStride - pixelStride * img.width
            val bmp = Bitmap.createBitmap(img.width + rowPadding / pixelStride, img.height, Bitmap.Config.ARGB_8888)
            bmp.copyPixelsFromBuffer(plane.buffer)
            val cropped = if (rowPadding != 0) Bitmap.createBitmap(bmp, 0, 0, img.width, img.height).also { bmp.recycle() } else bmp
            val out = ByteArrayOutputStream(150_000)
            cropped.compress(Bitmap.CompressFormat.JPEG, 62, out)
            cropped.recycle()
            frames.publish(out.toByteArray())
        } catch (e: Exception) {
            Log.w("CastLibre", "image recopie", e)
        } finally {
            img.close()
        }
    }

    fun stop() {
        if (stopped) return
        stopped = true
        frames.clear()
        runCatching { display?.release() }
        runCatching { reader?.close() }
        runCatching { projection.stop() }
        thread.quitSafely()
    }
}
