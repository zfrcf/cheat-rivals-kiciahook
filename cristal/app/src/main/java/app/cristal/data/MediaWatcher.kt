package app.cristal.data

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Immutable
import app.cristal.services.CristalNotificationListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

@Immutable
data class MediaInfo(
    val packageName: String,
    val title: String,
    val artist: String,
    val art: Bitmap?,
    val playing: Boolean,
    val duration: Long,
    val position: Long,
    val positionTime: Long,
)

/** Suit la session multimédia active (nécessite l'accès aux notifications). */
class MediaWatcher(private val context: Context) {
    private val _media = MutableStateFlow<MediaInfo?>(null)
    val media: StateFlow<MediaInfo?> get() = _media
    private var controller: MediaController? = null
    private val handler = Handler(Looper.getMainLooper())
    private var msm: MediaSessionManager? = null

    private val cb = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onSessionDestroyed() { pick() }
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { pick() }

    fun start() {
        if (msm != null) return
        msm = context.getSystemService(MediaSessionManager::class.java)
        runCatching {
            msm?.addOnActiveSessionsChangedListener(sessionsListener, ComponentName(context, CristalNotificationListener::class.java), handler)
        }
        pick()
    }

    fun stop() {
        runCatching { msm?.removeOnActiveSessionsChangedListener(sessionsListener) }
        msm = null
        controller?.unregisterCallback(cb); controller = null
        _media.value = null
    }

    private fun pick() {
        val list = runCatching { msm?.getActiveSessions(ComponentName(context, CristalNotificationListener::class.java)) }.getOrNull().orEmpty()
        val best = list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull()
        if (best?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(cb)
            controller = best
            best?.registerCallback(cb, handler)
        }
        publish()
    }

    private fun publish() {
        val c = controller ?: run { _media.value = null; return }
        val md = c.metadata
        val st = c.playbackState
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        if (title.isNullOrBlank() && st?.state != PlaybackState.STATE_PLAYING) { _media.value = null; return }
        _media.value = MediaInfo(
            packageName = c.packageName,
            title = title ?: "",
            artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: "",
            art = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART),
            playing = st?.state == PlaybackState.STATE_PLAYING,
            duration = md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L,
            position = st?.position ?: 0L,
            positionTime = st?.lastPositionUpdateTime ?: 0L,
        )
    }

    fun playPause() { controller?.let { if (it.playbackState?.state == PlaybackState.STATE_PLAYING) it.transportControls.pause() else it.transportControls.play() } }
    fun next() { controller?.transportControls?.skipToNext() }
    fun previous() { controller?.transportControls?.skipToPrevious() }
    fun openApp() {
        val c = controller ?: return
        runCatching { c.sessionActivity?.send() }.onFailure {
            context.packageManager.getLaunchIntentForPackage(c.packageName)?.let { i ->
                context.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
}
