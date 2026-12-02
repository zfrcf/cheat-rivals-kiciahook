package app.cristal.ui.panels

import android.app.Notification
import android.app.PendingIntent
import android.service.notification.StatusBarNotification
import android.text.format.DateUtils
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cristal.CristalApp
import app.cristal.services.CristalNotificationListener
import app.cristal.ui.home.IconImage
import app.cristal.ui.theme.Inter
import app.cristal.ui.theme.LocalPalette
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

data class NotifGroup(val pkg: String, val items: List<StatusBarNotification>)

fun timeAgo(t: Long): String {
    val d = System.currentTimeMillis() - t
    return when {
        d < 60_000 -> "maintenant"
        d < 3_600_000 -> "il y a ${d / 60_000} min"
        d < 6 * 3_600_000 -> "il y a ${d / 3_600_000} h"
        DateUtils.isToday(t) -> java.text.SimpleDateFormat("HH:mm", java.util.Locale.FRANCE).format(t)
        else -> java.text.SimpleDateFormat("d MMM", java.util.Locale.FRANCE).format(t)
    }
}

/** Ouvre la notification (son action principale), puis la retire si elle est « auto-cancel ». */
fun openNotification(sbn: StatusBarNotification) {
    runCatching { sbn.notification.contentIntent?.send() }
    if (sbn.notification.flags and Notification.FLAG_AUTO_CANCEL != 0) CristalNotificationListener.instance?.dismiss(sbn.key)
}

/** Liste de notifications groupées par app, empilées, balayables (centre de notifications, écran verrouillé). */
@Composable
fun NotificationStack(modifier: Modifier = Modifier, onOpened: () -> Unit, onOpen: (StatusBarNotification) -> Unit = ::openNotification, header: @Composable () -> Unit = {}, footer: @Composable () -> Unit = {}) {
    val store = CristalApp.instance.notifications
    val list by store.active.collectAsState()
    val connected by store.connected.collectAsState()
    val groups = remember(list) { list.groupBy { it.packageName }.map { NotifGroup(it.key, it.value) }.sortedByDescending { it.items.first().postTime } }
    var expanded by remember { mutableStateOf(setOf<String>()) }
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { header() }
        if (!connected) item { EmptyText("Autorisez l'accès aux notifications dans les réglages Cristal.") }
        else if (groups.isEmpty()) item { EmptyText("Aucune notification") }
        items(groups, key = { it.pkg }) { g ->
            val open = g.pkg in expanded || g.items.size == 1
            Column(Modifier.animateContentSize()) {
                if (open) {
                    if (g.items.size > 1) Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(appLabel(g.pkg), color = Color.White, fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.weight(1f))
                        Pill("Afficher moins") { expanded = expanded - g.pkg }
                        Spacer(Modifier.width(6.dp))
                        Box(Modifier.size(28.dp).clip(CircleShape).background(Color(0x59FFFFFF)).clickable {
                            CristalNotificationListener.instance?.dismissAll(g.items.map { it.key })
                        }, contentAlignment = Alignment.Center) { Icon(Icons.Filled.Close, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
                    }
                    g.items.forEach { sbn ->
                        SwipeCard(sbn.key) { NotificationCard(sbn) { onOpen(sbn); onOpened() } }
                        Spacer(Modifier.height(8.dp))
                    }
                } else {
                    // Pile : la plus récente devant, deux « tranches » derrière
                    Box {
                        Box(Modifier.padding(top = 18.dp, start = 16.dp, end = 16.dp).fillMaxWidth().height(70.dp).graphicsLayer { alpha = 0.45f }.clip(RoundedCornerShape(20.dp)).background(cardColor()))
                        if (g.items.size > 2) Box(Modifier.padding(top = 10.dp, start = 8.dp, end = 8.dp).fillMaxWidth().height(70.dp).graphicsLayer { alpha = 0.7f }.clip(RoundedCornerShape(20.dp)).background(cardColor()))
                        SwipeCard(g.items.first().key, dismissKeys = g.items.map { it.key }) {
                            NotificationCard(g.items.first(), extra = g.items.size - 1) { expanded = expanded + g.pkg }
                        }
                    }
                    Spacer(Modifier.height(if (g.items.size > 2) 16.dp else 10.dp))
                }
            }
        }
        item { footer() }
    }
}

@Composable
private fun EmptyText(t: String) {
    Text(t, color = Color(0xCCFFFFFF), fontFamily = Inter, fontSize = 15.sp, modifier = Modifier.fillMaxWidth().padding(24.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
}

@Composable
private fun Pill(t: String, onClick: () -> Unit) {
    Text(t, color = Color.White, fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight.Medium,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0x59FFFFFF)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 5.dp))
}

@Composable
private fun cardColor() = if (LocalPalette.current.dark) Color(0xD9303034) else Color(0xE6F5F5F7)

fun appLabel(pkg: String): String = CristalApp.instance.apps.byPackage(pkg)?.label
    ?: runCatching { val pm = CristalApp.instance.packageManager; pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)

/** Carte balayable horizontalement pour l'effacer. */
@Composable
private fun SwipeCard(key: String, dismissKeys: List<String> = listOf(key), content: @Composable () -> Unit) {
    val off = remember(key) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Box(
        Modifier.offset { IntOffset(off.value.roundToInt(), 0) }
            .graphicsLayer { alpha = 1f - (abs(off.value) / (size.width.coerceAtLeast(1f))).coerceIn(0f, 0.8f) }
            .pointerInput(key) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        scope.launch {
                            if (abs(off.value) > size.width * 0.35f) {
                                off.animateTo(if (off.value > 0) size.width * 1.2f else -size.width * 1.2f)
                                CristalNotificationListener.instance?.dismissAll(dismissKeys)
                            } else off.animateTo(0f)
                        }
                    },
                ) { change, dx -> change.consume(); scope.launch { off.snapTo(off.value + dx) } }
            }
    ) { content() }
}

@Composable
fun NotificationCard(sbn: StatusBarNotification, extra: Int = 0, onClick: () -> Unit) {
    val p = LocalPalette.current
    val ex = sbn.notification.extras
    val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
    val text = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
    val app = CristalApp.instance.apps.byPackage(sbn.packageName)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(cardColor())
            .pointerInput(sbn.key) { detectTapGestures { onClick() } }.padding(12.dp),
    ) {
        IconImage(app, 38.dp, null)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title.ifBlank { appLabel(sbn.packageName) }, color = p.label, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(timeAgo(sbn.postTime), color = p.secondaryLabel, fontFamily = Inter, fontSize = 12.sp)
            }
            if (text.isNotBlank()) Text(text, color = p.label, fontFamily = Inter, fontSize = 15.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
            if (extra > 0) Text("$extra notification${if (extra > 1) "s" else ""} de plus", color = p.secondaryLabel, fontFamily = Inter, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
        }
    }
}
