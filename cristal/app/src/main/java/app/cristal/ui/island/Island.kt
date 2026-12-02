package app.cristal.ui.island

import android.app.Notification
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import android.telephony.TelephonyManager
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cristal.CristalApp
import app.cristal.data.MediaInfo
import app.cristal.ui.lock.LockController
import app.cristal.ui.theme.CristalColors
import app.cristal.ui.theme.Inter
import kotlinx.coroutines.delay

private val Green = Color(0xFF34C759)

/** Activité en cours affichée par l'îlot, par ordre de priorité. */
sealed class IslandActivity {
    data class Call(val ringing: Boolean, val name: String, val since: Long, val answer: PendingIntent?, val decline: PendingIntent?) : IslandActivity()
    data class Timer(val endsAt: Long, val countDown: Boolean, val label: String, val pkg: String, val intent: PendingIntent?) : IslandActivity()
    data class Media(val info: MediaInfo) : IslandActivity()
    data class Charging(val level: Int) : IslandActivity()
}

private fun findCall(all: List<StatusBarNotification>): StatusBarNotification? =
    all.firstOrNull { it.notification.category == Notification.CATEGORY_CALL }

private fun findTimer(all: List<StatusBarNotification>): StatusBarNotification? = all.firstOrNull { sbn ->
    val n = sbn.notification
    n.category != Notification.CATEGORY_CALL && n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER) &&
        (sbn.packageName.contains("clock") || n.category == Notification.CATEGORY_ALARM || n.category == Notification.CATEGORY_STOPWATCH ||
            n.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
}

private fun action(sbn: StatusBarNotification?, vararg words: String): PendingIntent? =
    sbn?.notification?.actions?.firstOrNull { a -> words.any { a.title?.toString()?.lowercase()?.contains(it) == true } }?.actionIntent

@Composable
fun rememberIslandActivity(): IslandActivity? {
    val app = CristalApp.instance
    val all by app.notifications.all.collectAsState()
    val media by app.media.media.collectAsState()
    val call by LockController.callState.collectAsState()
    val context = LocalContext.current
    var charging by remember { mutableStateOf<Int?>(null) }
    var plugged by remember { mutableStateOf<Boolean?>(null) }
    DisposableEffect(Unit) {
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                val isPlugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
                val lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                if (plugged == false && isPlugged) charging = lvl
                plugged = isPlugged
            }
        }
        context.registerReceiver(r, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { context.unregisterReceiver(r) }
    }
    LaunchedEffect(charging) { if (charging != null) { delay(3500); charging = null } }

    val callSbn = findCall(all)
    if (call != TelephonyManager.CALL_STATE_IDLE || callSbn != null) {
        val ex = callSbn?.notification?.extras
        val name = ex?.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: "Appel"
        return IslandActivity.Call(
            ringing = call == TelephonyManager.CALL_STATE_RINGING,
            name = name,
            since = callSbn?.notification?.`when` ?: System.currentTimeMillis(),
            answer = action(callSbn, "répondre", "repondre", "answer", "accepter", "décrocher"),
            decline = action(callSbn, "refuser", "decline", "raccrocher", "hang", "rejeter", "terminer"),
        )
    }
    findTimer(all)?.let { t ->
        val n = t.notification
        return IslandActivity.Timer(n.`when`, n.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN),
            n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: "Minuteur", t.packageName, n.contentIntent)
    }
    charging?.let { return IslandActivity.Charging(it) }
    media?.let { if (it.playing) return IslandActivity.Media(it) }
    return null
}

@Composable
private fun rememberTick(): Long {
    var t by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000 - System.currentTimeMillis() % 1000); t = System.currentTimeMillis() } }
    return t
}

private fun fmt(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0); val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

/** La Dynamic Island simulée : pastille noire autour de la caméra, qui s'étire selon l'activité. */
@Composable
fun DynamicIsland(showIdle: Boolean, onOpenApp: (String) -> Unit) {
    val activity = rememberIslandActivity()
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(activity?.javaClass, expanded) { if (expanded) { delay(6000); expanded = false } }
    LaunchedEffect(activity) { if (activity is IslandActivity.Call && activity.ringing) expanded = true }
    if (activity == null && !showIdle) return
    val now = rememberTick()
    val app = CristalApp.instance
    Box(
        Modifier.padding(top = 4.dp)
            .animateContentSize(spring(dampingRatio = 0.72f, stiffness = 420f))
            .clip(RoundedCornerShape(if (expanded) 40.dp else 20.dp))
            .background(Color.Black)
            .pointerInput(activity?.javaClass) {
                detectTapGestures(
                    onTap = { if (activity != null) expanded = !expanded },
                    onLongPress = {
                        when (activity) {
                            is IslandActivity.Media -> app.media.openApp()
                            is IslandActivity.Timer -> runCatching { activity.intent?.send() }
                            else -> {}
                        }
                    },
                )
            }
    ) {
        when {
            activity == null -> Spacer(Modifier.size(104.dp, 30.dp))
            !expanded -> Row(Modifier.height(30.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                when (activity) {
                    is IslandActivity.Media -> {
                        Art(activity.info, 22.dp)
                        Spacer(Modifier.width(110.dp))
                        Equalizer(activity.info.playing)
                    }
                    is IslandActivity.Timer -> {
                        Icon(Icons.Filled.Timer, null, tint = CristalColors.Orange, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(90.dp))
                        Text(fmt(if (activity.countDown) activity.endsAt - now else now - activity.endsAt), color = CristalColors.Orange, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                    is IslandActivity.Call -> {
                        Icon(Icons.Filled.Call, null, tint = Green, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(90.dp))
                        Text(if (activity.ringing) "Appel" else fmt(now - activity.since), color = Green, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                    is IslandActivity.Charging -> {
                        Icon(Icons.Filled.BatteryChargingFull, null, tint = Green, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(80.dp))
                        Text("${activity.level} %", color = Green, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                }
            }
            else -> Column(Modifier.width(340.dp).padding(18.dp)) {
                when (activity) {
                    is IslandActivity.Media -> {
                        val m = activity.info
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Art(m, 56.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(m.title, color = Color.White, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(m.artist, color = Color(0x99FFFFFF), fontFamily = Inter, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Equalizer(m.playing)
                        }
                        if (m.duration > 0) {
                            val pos = (m.position + if (m.playing) SystemClock.elapsedRealtime() - m.positionTime else 0L).coerceIn(0, m.duration)
                            Spacer(Modifier.height(14.dp))
                            Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)).background(Color(0x40FFFFFF))) {
                                Box(Modifier.fillMaxWidth(pos.toFloat() / m.duration).fillMaxHeight().background(Color.White))
                            }
                            Row(Modifier.fillMaxWidth()) {
                                Text(fmt(pos), color = Color(0x99FFFFFF), fontFamily = Inter, fontSize = 11.sp)
                                Spacer(Modifier.weight(1f))
                                Text("-" + fmt(m.duration - pos), color = Color(0x99FFFFFF), fontFamily = Inter, fontSize = 11.sp)
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                            Icon(Icons.Filled.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(34.dp).clickable { app.media.previous() })
                            Icon(if (m.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(40.dp).clickable { app.media.playPause() })
                            Icon(Icons.Filled.SkipNext, null, tint = Color.White, modifier = Modifier.size(34.dp).clickable { app.media.next() })
                        }
                    }
                    is IslandActivity.Call -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (activity.ringing) "Appel entrant" else "En communication", color = Color(0x99FFFFFF), fontFamily = Inter, fontSize = 13.sp)
                            Text(activity.name, color = Color.White, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        activity.decline?.let { pi -> RoundBtn(Icons.Filled.CallEnd, CristalColors.Red) { runCatching { pi.send() }; expanded = false } }
                        if (activity.ringing) activity.answer?.let { pi -> Spacer(Modifier.width(12.dp)); RoundBtn(Icons.Filled.Call, Green) { runCatching { pi.send() }; expanded = false } }
                    }
                    is IslandActivity.Timer -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Timer, null, tint = CristalColors.Orange, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(activity.label, color = Color.White, fontFamily = Inter, fontSize = 16.sp, modifier = Modifier.weight(1f), maxLines = 1)
                        Text(fmt(if (activity.countDown) activity.endsAt - now else now - activity.endsAt), color = CristalColors.Orange, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 34.sp)
                    }
                    is IslandActivity.Charging -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("En charge", color = Color.White, fontFamily = Inter, fontSize = 17.sp, modifier = Modifier.weight(1f))
                        Text("${activity.level} %", color = Green, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 28.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, onClick: () -> Unit) {
    Box(Modifier.size(50.dp).clip(CircleShape).background(color).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun Art(m: MediaInfo, size: androidx.compose.ui.unit.Dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size / 4)).background(Color(0xFF333333))) {
        m.art?.let { Image(it.asImageBitmap(), null, Modifier.size(size), contentScale = ContentScale.Crop) }
    }
}

@Composable
private fun Equalizer(playing: Boolean) {
    val t = rememberInfiniteTransition(label = "eq")
    Row(Modifier.height(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        listOf(380, 290, 450, 330).forEachIndexed { i, d ->
            val h by t.animateFloat(0.3f, 1f, infiniteRepeatable(tween(d), RepeatMode.Reverse), label = "b$i")
            Box(Modifier.width(3.dp).fillMaxHeight(if (playing) h else 0.3f).clip(RoundedCornerShape(50)).background(CristalColors.Purple.copy(red = 0.8f)))
        }
    }
}
