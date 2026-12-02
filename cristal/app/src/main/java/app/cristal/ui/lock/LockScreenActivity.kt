package app.cristal.ui.lock

import android.app.AlarmManager
import android.app.KeyguardManager
import android.content.Intent
import android.os.Bundle
import android.provider.MediaStore
import android.service.notification.StatusBarNotification
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cristal.CristalApp
import app.cristal.ui.theme.CristalStatusBar
import app.cristal.ui.home.Badge
import app.cristal.ui.home.rememberBattery
import app.cristal.ui.panels.BigClock
import app.cristal.ui.panels.CircleShortcut
import app.cristal.ui.panels.NotificationStack
import app.cristal.ui.panels.openNotification
import app.cristal.ui.theme.CristalTheme
import app.cristal.ui.theme.Inter
import app.cristal.ui.theme.WallpaperBackground
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

class LockScreenActivity : ComponentActivity() {
    private var unlocked by mutableStateOf(false)
    private val offset = Animatable(0f)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        current = this
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        onBackPressedDispatcher.addCallback(this) { }
        unlocked = !getSystemService(KeyguardManager::class.java).isKeyguardLocked
        setContent { CristalTheme { LockScreen(unlocked, offset, ::unlock) } }
    }

    override fun onResume() {
        super.onResume()
        current = this
        if (!getSystemService(KeyguardManager::class.java).isKeyguardLocked) unlocked = true
        app.cristal.ui.home.applyStatusBar(this)
    }

    override fun onDestroy() {
        if (current === this) current = null
        super.onDestroy()
    }

    fun onUnlocked() { unlocked = true }

    fun finishQuietly() { finish(); overridePendingTransition(0, 0) }

    /** Déverrouille via EMUI (code ou empreinte) si nécessaire, puis exécute l'action et ferme. */
    fun unlock(then: (() -> Unit)? = null) {
        val km = getSystemService(KeyguardManager::class.java)
        if (km.isKeyguardLocked) {
            km.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() { then?.invoke(); finishQuietly() }
                override fun onDismissCancelled() { resetOffset() }
                override fun onDismissError() { resetOffset() }
            })
        } else { then?.invoke(); finishQuietly() }
    }

    private val uiScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + androidx.compose.ui.platform.AndroidUiDispatcher.Main)
    private fun resetOffset() { uiScope.launch { offset.animateTo(0f, spring()) } }

    companion object {
        @Volatile var current: LockScreenActivity? = null
            private set
    }
}

@Composable
private fun LockScreen(unlocked: Boolean, offset: Animatable<Float, *>, unlock: ((() -> Unit)?) -> Unit) {
    val app = CristalApp.instance
    val scope = rememberCoroutineScope()
    val toggles = app.toggles
    val s by toggles.state.collectAsState()
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val h = constraints.maxHeight.toFloat()
        val o = offset.value
        Box(Modifier.fillMaxSize().graphicsLayer { translationY = -o; alpha = 1f - (o / h).coerceIn(0f, 1f) * 0.6f }) {
            WallpaperBackground(dim = 0.12f)
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 12.dp)) {
                val iosBar by app.prefs.modStatusBar.flow.collectAsState()
                if (iosBar) CristalStatusBar()
                Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                    Icon(if (unlocked) Icons.Filled.LockOpen else Icons.Filled.Lock, null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                NotificationStack(
                    Modifier.weight(1f).fillMaxWidth(),
                    onOpened = {},
                    onOpen = { sbn -> unlock { openNotification(sbn) } },
                    header = {
                        Column {
                            BigClock(Modifier.padding(top = 8.dp))
                            LockWidgets()
                            LockMedia()
                            Spacer(Modifier.height(16.dp))
                        }
                    },
                )
                Row(Modifier.fillMaxWidth().padding(horizontal = 36.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    CircleShortcut(Icons.Filled.FlashlightOn, s.torch) { toggles.toggleTorch() }
                    CircleShortcut(Icons.Filled.PhotoCamera, false) {
                        runCatching { (app as android.content.Context).startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }
                }
                Column(
                    Modifier.fillMaxWidth().height(64.dp)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    scope.launch {
                                        if (offset.value > h * 0.18f) { offset.animateTo(h, spring(stiffness = 700f)); unlock(null) }
                                        else offset.animateTo(0f, spring())
                                    }
                                },
                            ) { c, dy -> c.consume(); scope.launch { offset.snapTo((offset.value - dy).coerceAtLeast(0f)) } }
                        },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Text(if (unlocked) "Balayez vers le haut pour ouvrir" else "Balayez vers le haut pour déverrouiller", color = Color(0xCCFFFFFF), fontFamily = Inter, fontSize = 14.sp)
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.size(134.dp, 5.dp).clip(RoundedCornerShape(50)).background(Color.White))
                }
            }
        }
    }
}

@Composable
private fun LockWidgets() {
    val (level, charging) = rememberBattery()
    val context = CristalApp.instance
    val next = runCatching { context.getSystemService(AlarmManager::class.java).nextAlarmClock?.triggerTime }.getOrNull()
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.Center) {
        Complication(if (charging) "⚡" else "🔋", if (level >= 0) "$level %" else "—")
        Spacer(Modifier.width(14.dp))
        Complication("⏰", next?.let { SimpleDateFormat("EEE HH:mm", Locale.FRANCE).format(it) } ?: "Aucune alarme")
    }
}

@Composable
private fun Complication(icon: String, text: String) {
    Row(Modifier.clip(RoundedCornerShape(50)).background(Color(0x40FFFFFF)).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(icon, fontSize = 14.sp)
        Spacer(Modifier.width(6.dp))
        Text(text, color = Color.White, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 14.sp)
    }
}

@Composable
private fun LockMedia() {
    val app = CristalApp.instance
    val m by app.media.media.collectAsState()
    val media = m ?: return
    Row(
        Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0x66000000)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(Color(0x33FFFFFF))) {
            media.art?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(media.title, color = Color.White, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(media.artist, color = Color(0xB3FFFFFF), fontFamily = Inter, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        MediaBtn(Icons.Filled.SkipPrevious) { app.media.previous() }
        MediaBtn(if (media.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow) { app.media.playPause() }
        MediaBtn(Icons.Filled.SkipNext) { app.media.next() }
    }
}

@Composable
private fun MediaBtn(icon: ImageVector, onClick: () -> Unit) {
    Icon(icon, null, tint = Color.White, modifier = Modifier.padding(horizontal = 4.dp).size(30.dp).clickable(onClick = onClick))
}
