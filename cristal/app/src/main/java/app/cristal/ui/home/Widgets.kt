package app.cristal.ui.home

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import app.cristal.CristalApp
import app.cristal.data.HomeItem
import app.cristal.data.WidgetSize
import app.cristal.ui.theme.CristalColors
import app.cristal.ui.theme.Inter
import app.cristal.ui.theme.InterDisplay
import app.cristal.ui.theme.LocalPalette
import app.cristal.util.Launcher
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

val LocalWidgetHost = staticCompositionLocalOf<AppWidgetHost?> { null }
const val WIDGET_HOST_ID = 0xC21

private val FR = Locale.FRANCE

@Composable
fun rememberNow(periodMs: Long = 1000): Calendar {
    val now by produceState(Calendar.getInstance()) {
        while (true) { delay(periodMs - System.currentTimeMillis() % periodMs); value = Calendar.getInstance() }
    }
    return now
}

@Composable
private fun WidgetSurface(onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp))
            .background(if (p.dark) Color(0xFF1C1C1E) else Color.White)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
    ) { content() }
}

@Composable
fun WidgetView(item: HomeItem.Widget) {
    val context = LocalContext.current
    when (item.kind) {
        "horloge" -> WidgetSurface({ Launcher.safeStart(context, Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS)) }) { ClockWidget(item.size) }
        "calendrier" -> WidgetSurface({ Launcher.safeStart(context, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)) }) { CalendarWidget(item.size) }
        "batterie" -> WidgetSurface({ Launcher.safeStart(context, Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) }) { BatteryWidget(item.size) }
        "suggestions" -> SuggestionsWidget(item.size)
        "meteo" -> WeatherWidget(item.size)
        "photos" -> PhotosWidget()
        "notes" -> NotesWidget()
        "android" -> AndroidWidget(item)
        else -> WidgetSurface { }
    }
}

// ---------------------------------------------------------------- Horloge

@Composable
private fun ClockWidget(size: WidgetSize) {
    val p = LocalPalette.current
    val now = rememberNow()
    when (size) {
        WidgetSize.MOYEN -> Row(Modifier.fillMaxSize().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            AnalogClock(now, Modifier.fillMaxHeight().weight(1f))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1.4f)) {
                Text(SimpleDateFormat("HH:mm", FR).format(now.time), color = p.label, fontFamily = InterDisplay, fontWeight = FontWeight.SemiBold, fontSize = 44.sp)
                Text(SimpleDateFormat("EEEE d MMMM", FR).format(now.time).replaceFirstChar { it.uppercase() }, color = p.secondaryLabel, fontFamily = Inter, fontSize = 14.sp)
            }
        }
        else -> Box(Modifier.fillMaxSize().padding(if (size == WidgetSize.GRAND) 22.dp else 12.dp)) { AnalogClock(now, Modifier.fillMaxSize()) }
    }
}

@Composable
fun AnalogClock(now: Calendar, modifier: Modifier) {
    val p = LocalPalette.current
    val face = if (p.dark) Color(0xFF2C2C2E) else Color(0xFFF7F7F9)
    val ink = p.label
    Canvas(modifier) {
        val r = minOf(size.width, size.height) / 2f
        val c = Offset(size.width / 2, size.height / 2)
        drawCircle(face, r, c)
        for (i in 0 until 60) {
            val a = Math.toRadians(i * 6.0)
            val big = i % 5 == 0
            val inner = r * (if (big) 0.82f else 0.88f)
            val outer = r * 0.94f
            drawLine(if (big) ink else ink.copy(alpha = 0.35f),
                Offset(c.x + inner * sin(a).toFloat(), c.y - inner * cos(a).toFloat()),
                Offset(c.x + outer * sin(a).toFloat(), c.y - outer * cos(a).toFloat()),
                strokeWidth = if (big) r * 0.035f else r * 0.015f, cap = StrokeCap.Round)
        }
        val h = (now.get(Calendar.HOUR) + now.get(Calendar.MINUTE) / 60f) * 30f
        val m = (now.get(Calendar.MINUTE) + now.get(Calendar.SECOND) / 60f) * 6f
        val s = now.get(Calendar.SECOND) * 6f
        rotate(h, c) { drawLine(ink, c, Offset(c.x, c.y - r * 0.5f), r * 0.07f, StrokeCap.Round) }
        rotate(m, c) { drawLine(ink, c, Offset(c.x, c.y - r * 0.75f), r * 0.05f, StrokeCap.Round) }
        rotate(s, c) { drawLine(CristalColors.Orange, Offset(c.x, c.y + r * 0.15f), Offset(c.x, c.y - r * 0.82f), r * 0.02f, StrokeCap.Round) }
        drawCircle(CristalColors.Orange, r * 0.05f, c)
    }
}

// ---------------------------------------------------------------- Calendrier

@Composable
private fun CalendarWidget(size: WidgetSize) {
    val p = LocalPalette.current
    val now = rememberNow(60_000)
    val day = @Composable { m: Modifier ->
        Column(m) {
            Text(SimpleDateFormat("EEEE", FR).format(now.time).uppercase(), color = CristalColors.Red, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text("${now.get(Calendar.DAY_OF_MONTH)}", color = p.label, fontFamily = InterDisplay, fontWeight = FontWeight.Light, fontSize = 46.sp)
            Spacer(Modifier.weight(1f))
            EventsList(rememberEvents(), 2)
        }
    }
    when (size) {
        WidgetSize.PETIT -> day(Modifier.fillMaxSize().padding(14.dp))
        WidgetSize.MOYEN -> Row(Modifier.fillMaxSize().padding(14.dp)) {
            day(Modifier.weight(1f).fillMaxHeight())
            MonthGrid(now, Modifier.weight(1.3f).fillMaxHeight(), small = true)
        }
        WidgetSize.GRAND -> Column(Modifier.fillMaxSize().padding(16.dp)) {
            Text(SimpleDateFormat("MMMM yyyy", FR).format(now.time).replaceFirstChar { it.uppercase() }, color = CristalColors.Red, fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(Modifier.height(8.dp))
            MonthGrid(now, Modifier.fillMaxSize(), small = false)
        }
    }
}

@Composable
private fun MonthGrid(now: Calendar, modifier: Modifier, small: Boolean) {
    val p = LocalPalette.current
    val cal = (now.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
    val offset = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 // lundi = 0
    val days = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val today = now.get(Calendar.DAY_OF_MONTH)
    val fs = if (small) 10.sp else 14.sp
    Column(modifier, verticalArrangement = Arrangement.SpaceEvenly) {
        Row(Modifier.fillMaxWidth()) {
            listOf("L", "M", "M", "J", "V", "S", "D").forEach {
                Text(it, color = p.secondaryLabel, fontFamily = Inter, fontSize = fs, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        val cells = offset + days
        for (w in 0 until (cells + 6) / 7) {
            Row(Modifier.fillMaxWidth()) {
                for (d in 0 until 7) {
                    val n = w * 7 + d - offset + 1
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (n in 1..days) {
                            val isToday = n == today
                            Box(Modifier.size(if (small) 16.dp else 26.dp).clip(CircleShape).background(if (isToday) CristalColors.Red else Color.Transparent), contentAlignment = Alignment.Center) {
                                Text("$n", color = if (isToday) Color.White else p.label, fontFamily = Inter, fontSize = fs, fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Batterie

@Composable
fun rememberBattery(): Pair<Int, Boolean> {
    val context = LocalContext.current
    var level by remember { mutableIntStateOf(-1) }
    var charging by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                val l = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1); val s = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                level = if (l >= 0) l * 100 / s else -1
                val st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
            }
        }
        context.registerReceiver(r, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { context.unregisterReceiver(r) }
    }
    return level to charging
}

@Composable
private fun BatteryWidget(size: WidgetSize) {
    val p = LocalPalette.current
    val (level, charging) = rememberBattery()
    val color = when { charging -> CristalColors.Green; level in 0..20 -> CristalColors.Red; else -> CristalColors.Green }
    val ring = @Composable { m: Modifier ->
        Box(m, contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val d = this.size.minDimension
                val sw = d * 0.1f
                val tl = Offset((this.size.width - d) / 2 + sw / 2, (this.size.height - d) / 2 + sw / 2)
                drawCircle(p.fill, d / 2 - sw / 2, style = Stroke(sw))
                drawArc(color, -90f, 360f * level.coerceAtLeast(0) / 100f, false,
                    topLeft = tl, size = androidx.compose.ui.geometry.Size(d - sw, d - sw),
                    style = Stroke(sw, cap = StrokeCap.Round))
            }
            Text(if (charging) "⚡" else "📱", fontSize = 20.sp)
        }
    }
    when (size) {
        WidgetSize.PETIT -> Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            ring(Modifier.weight(1f).fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Text(if (level >= 0) "$level %" else "—", color = p.label, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        }
        else -> Row(Modifier.fillMaxSize().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            ring(Modifier.fillMaxHeight().width(if (size == WidgetSize.GRAND) 140.dp else 90.dp))
            Spacer(Modifier.width(18.dp))
            Column {
                Text("Téléphone", color = p.secondaryLabel, fontFamily = Inter, fontSize = 15.sp)
                Text(if (level >= 0) "$level %" else "—", color = p.label, fontFamily = InterDisplay, fontWeight = FontWeight.SemiBold, fontSize = 40.sp)
                Text(if (charging) "En charge" else "Sur batterie", color = color, fontFamily = Inter, fontSize = 14.sp)
            }
        }
    }
}

// ---------------------------------------------------------------- Suggestions d'apps

@Composable
private fun SuggestionsWidget(size: WidgetSize) {
    val repo = CristalApp.instance.apps
    val prefs = CristalApp.instance.prefs
    val apps by repo.apps.collectAsState()
    val context = LocalContext.current
    val filter = rememberIconFilter()
    val n = when (size) { WidgetSize.PETIT -> 4; WidgetSize.MOYEN -> 8; WidgetSize.GRAND -> 16 }
    val list = remember(apps) { apps.sortedByDescending { prefs.launchCount(it.key) }.take(n) }
    val perRow = if (size == WidgetSize.PETIT) 2 else 4
    val p = LocalPalette.current
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).background(if (p.dark) Color(0x66303036) else Color(0x59FFFFFF))) {
        Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.SpaceEvenly) {
            list.chunked(perRow).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    row.forEach { a -> Box(Modifier.clickable { Launcher.launch(context, a) }) { IconImage(a, 52.dp, filter) } }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Widgets Android

@Composable
private fun AndroidWidget(item: HomeItem.Widget) {
    val host = LocalWidgetHost.current
    val context = LocalContext.current
    val awm = remember { AppWidgetManager.getInstance(context) }
    val info = remember(item.appWidgetId) { awm.getAppWidgetInfo(item.appWidgetId) }
    val p = LocalPalette.current
    if (host == null || info == null) {
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).background(p.glass), contentAlignment = Alignment.Center) {
            Text("Widget indisponible", color = p.secondaryLabel, fontFamily = Inter, fontSize = 13.sp)
        }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp))) {
        val w = maxWidth.value.toInt(); val h = maxHeight.value.toInt()
        AndroidView(
            factory = { ctx ->
                host.createView(ctx.applicationContext, item.appWidgetId, info).apply {
                    setAppWidget(item.appWidgetId, info)
                }
            },
            update = { v: AppWidgetHostView -> v.updateAppWidgetSize(Bundle(), w, h, w, h) },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

// ---------------------------------------------------------------- Galerie de widgets

private val builtins = listOf(
    "horloge" to "Horloge",
    "calendrier" to "Calendrier",
    "batterie" to "Batterie",
    "suggestions" to "Suggestions d'apps",
    "meteo" to "Météo",
    "photos" to "Photos",
    "notes" to "Notes",
)

@Composable
fun WidgetGallery(controller: HomeController) {
    val context = LocalContext.current
    val host = LocalWidgetHost.current
    val p = LocalPalette.current
    val awm = remember { AppWidgetManager.getInstance(context) }
    var pendingId by remember { mutableIntStateOf(-1) }
    var pendingSize by remember { mutableStateOf(WidgetSize.MOYEN) }

    fun addAndroid(id: Int) {
        controller.addToHome(HomeItem.Widget(controller.newId(), "android", pendingSize, id))
        controller.widgetGallery = false
        pendingId = -1
    }

    val configure = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == android.app.Activity.RESULT_OK && pendingId >= 0) addAndroid(pendingId)
        else if (pendingId >= 0) { host?.deleteAppWidgetId(pendingId); pendingId = -1 }
    }
    fun configureOrAdd(id: Int) {
        val info = awm.getAppWidgetInfo(id)
        if (info?.configure != null) {
            val i = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).setComponent(info.configure).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            runCatching { configure.launch(i) }.onFailure { addAndroid(id) }
        } else addAndroid(id)
    }
    val bind = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == android.app.Activity.RESULT_OK && pendingId >= 0) configureOrAdd(pendingId)
        else if (pendingId >= 0) { host?.deleteAppWidgetId(pendingId); pendingId = -1 }
    }
    fun pickAndroid(info: AppWidgetProviderInfo, size: WidgetSize) {
        val h = host ?: return
        pendingSize = size
        val id = h.allocateAppWidgetId(); pendingId = id
        if (awm.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)) configureOrAdd(id)
        else bind.launch(Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile))
    }

    AnimatedVisibility(controller.widgetGallery, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
        Box(Modifier.fillMaxSize().background(Color(0x66000000)).pointerInput(Unit) { detectTapGestures { controller.widgetGallery = false } }) {
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.9f)
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .background(if (p.dark) Color(0xFF1C1C1E) else Color(0xFFF2F2F7))
                    .pointerInput(Unit) { detectTapGestures { } }
                    .navigationBarsPadding()
            ) {
                Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(36.dp, 5.dp).clip(CircleShape).background(p.separator))
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Widgets", color = p.label, fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 28.sp, modifier = Modifier.weight(1f))
                    Text("Fermer", color = CristalColors.Blue, fontFamily = Inter, fontSize = 17.sp, modifier = Modifier.clickable { controller.widgetGallery = false })
                }
                val providers = remember { runCatching { awm.installedProviders }.getOrDefault(emptyList()).sortedBy { it.loadLabel(context.packageManager).lowercase() } }
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                    item { Text("CRISTAL", color = p.secondaryLabel, fontFamily = Inter, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp)) }
                    items(builtins) { (kind, label) ->
                        GalleryRow(label, null) { size ->
                            controller.addToHome(HomeItem.Widget(controller.newId(), kind, size))
                            controller.widgetGallery = false
                        }
                    }
                    item { Text("WIDGETS ANDROID", color = p.secondaryLabel, fontFamily = Inter, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp, top = 18.dp, bottom = 6.dp)) }
                    items(providers, key = { it.provider.flattenToString() }) { info ->
                        val icon = remember(info) {
                            runCatching { info.loadIcon(context, 0)?.toBitmap(96, 96)?.asImageBitmap() }.getOrNull()
                        }
                        GalleryRow(info.loadLabel(context.packageManager), icon) { size -> pickAndroid(info, size) }
                    }
                    item { Spacer(Modifier.height(30.dp)) }
                }
            }
        }
    }
}

@Composable
private fun GalleryRow(label: String, icon: androidx.compose.ui.graphics.ImageBitmap?, onAdd: (WidgetSize) -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp))
            .background(if (p.dark) Color(0xFF2C2C2E) else Color.White).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Image(icon, null, Modifier.size(32.dp)); Spacer(Modifier.width(10.dp)) }
        Text(label, color = p.label, fontFamily = Inter, fontSize = 16.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        WidgetSize.entries.forEach { s ->
            Text(s.label, color = CristalColors.Blue, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 13.sp,
                modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(50)).background(p.fill).clickable { onAdd(s) }.padding(horizontal = 9.dp, vertical = 6.dp))
        }
    }
}
