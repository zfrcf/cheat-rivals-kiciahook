package app.cristal.ui.home

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.provider.CalendarContract
import android.provider.MediaStore
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cristal.CristalApp
import app.cristal.data.Weather
import app.cristal.data.WidgetSize
import app.cristal.ui.theme.CristalColors
import app.cristal.ui.theme.Inter
import app.cristal.ui.theme.InterDisplay
import app.cristal.ui.theme.LocalPalette
import app.cristal.util.Launcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

fun Context.has(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

// ---------------------------------------------------------------- Météo

@Composable
fun WeatherWidget(size: WidgetSize) {
    val app = CristalApp.instance
    val data by app.weather.data.collectAsState()
    val err by app.weather.error.collectAsState()
    val city by app.prefs.weatherCity.flow.collectAsState()
    LaunchedEffect(city) { while (true) { app.weather.refresh(force = city.isNotEmpty() && app.weather.data.value?.place?.equals(city, true) == false); delay(30 * 60_000) } }
    val w = data
    val day = w?.isDay ?: true
    val bg = Brush.verticalGradient(if (day) listOf(Color(0xFF3A8DDE), Color(0xFF6FB3F2)) else listOf(Color(0xFF0E1A3A), Color(0xFF2A3B6B)))
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).background(bg).padding(14.dp)) {
        if (w == null) {
            Text(err ?: "Chargement de la météo…", color = Color.White, fontFamily = Inter, fontSize = 13.sp)
            return@Box
        }
        Column(Modifier.fillMaxSize()) {
            Row {
                Column(Modifier.weight(1f)) {
                    Text(w.place, color = Color.White, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${w.temp}°", color = Color.White, fontFamily = InterDisplay, fontWeight = FontWeight.Light, fontSize = if (size == WidgetSize.PETIT) 40.sp else 46.sp)
                }
                if (size != WidgetSize.PETIT) Column(horizontalAlignment = Alignment.End) {
                    Text(Weather.emoji(w.code, day), fontSize = 20.sp)
                    Text(Weather.label(w.code), color = Color.White, fontFamily = Inter, fontSize = 13.sp)
                    Text("H : ${w.max}°  B : ${w.min}°", color = Color.White, fontFamily = Inter, fontSize = 13.sp)
                }
            }
            if (size == WidgetSize.PETIT) {
                Spacer(Modifier.weight(1f))
                Text(Weather.emoji(w.code, day), fontSize = 16.sp)
                Text(Weather.label(w.code), color = Color.White, fontFamily = Inter, fontSize = 12.sp, maxLines = 1)
                Text("H : ${w.max}°  B : ${w.min}°", color = Color.White, fontFamily = Inter, fontSize = 12.sp)
            } else {
                Spacer(Modifier.weight(1f))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    w.hours.forEach { h ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(h.time, color = Color(0xE6FFFFFF), fontFamily = Inter, fontSize = 12.sp)
                            Text(Weather.emoji(h.code), fontSize = 16.sp)
                            Text("${h.temp}°", color = Color.White, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                    }
                }
                if (size == WidgetSize.GRAND) {
                    Spacer(Modifier.height(10.dp))
                    w.days.take(5).forEach { d ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(d.name, color = Color.White, fontFamily = Inter, fontSize = 15.sp, modifier = Modifier.width(56.dp))
                            Text(Weather.emoji(d.code), fontSize = 16.sp, modifier = Modifier.width(36.dp))
                            Text("${d.min}°", color = Color(0xB3FFFFFF), fontFamily = Inter, fontSize = 15.sp, modifier = Modifier.width(40.dp))
                            Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(50)).background(Brush.horizontalGradient(listOf(Color(0xFF8BE0FF), Color(0xFFFFD25A)))))
                            Text("${d.max}°", color = Color.White, fontFamily = Inter, fontSize = 15.sp, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Agenda (événements du jour)

data class Event(val title: String, val begin: Long, val end: Long, val allDay: Boolean, val color: Int)

fun todayEvents(context: Context, days: Int = 1): List<Event> {
    if (!context.has(Manifest.permission.READ_CALENDAR)) return emptyList()
    val start = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }.timeInMillis
    val end = start + days * 86_400_000L
    val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also { ContentUris.appendId(it, start); ContentUris.appendId(it, end) }.build()
    val out = ArrayList<Event>()
    runCatching {
        context.contentResolver.query(uri, arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.DISPLAY_COLOR), null, null, CalendarContract.Instances.BEGIN + " ASC")?.use { c ->
            while (c.moveToNext()) out += Event(c.getString(0) ?: "(sans titre)", c.getLong(1), c.getLong(2), c.getInt(3) == 1, c.getInt(4))
        }
    }
    return out.filter { it.end >= System.currentTimeMillis() || it.allDay }
}

@Composable
fun rememberEvents(days: Int = 1): List<Event>? {
    val context = LocalContext.current
    val list by produceState<List<Event>?>(null) {
        while (true) { value = withContext(Dispatchers.IO) { if (context.has(Manifest.permission.READ_CALENDAR)) todayEvents(context, days) else null }; delay(5 * 60_000) }
    }
    return list
}

@Composable
fun EventsList(events: List<Event>?, max: Int) {
    val p = LocalPalette.current
    when {
        events == null -> Text("Autorisez l'agenda dans Réglages Cristal → Autorisations", color = p.secondaryLabel, fontFamily = Inter, fontSize = 12.sp)
        events.isEmpty() -> Text("Aucun événement aujourd'hui", color = p.secondaryLabel, fontFamily = Inter, fontSize = 12.sp)
        else -> events.take(max).forEach { e ->
            Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(4.dp).height(30.dp).clip(RoundedCornerShape(50)).background(Color(e.color or (0xFF shl 24))))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(e.title, color = p.label, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (e.allDay) "Toute la journée" else SimpleDateFormat("HH:mm", Locale.FRANCE).format(e.begin) + " – " + SimpleDateFormat("HH:mm", Locale.FRANCE).format(e.end),
                        color = p.secondaryLabel, fontFamily = Inter, fontSize = 12.sp)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Photos

@Composable
fun PhotosWidget() {
    val context = LocalContext.current
    val p = LocalPalette.current
    val bmp by produceState<Bitmap?>(null) {
        while (true) {
            value = withContext(Dispatchers.IO) {
                if (!context.has(Manifest.permission.READ_EXTERNAL_STORAGE)) null else runCatching {
                    val ids = ArrayList<Long>()
                    context.contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, arrayOf(MediaStore.Images.Media._ID), null, null,
                        MediaStore.Images.Media.DATE_ADDED + " DESC")?.use { c -> while (c.moveToNext() && ids.size < 200) ids += c.getLong(0) }
                    val id = ids.getOrNull(((System.currentTimeMillis() / 3_600_000) % ids.size.coerceAtLeast(1)).toInt()) ?: return@runCatching null
                    context.contentResolver.loadThumbnail(ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id), Size(640, 640), null)
                }.getOrNull()
            }
            delay(3_600_000)
        }
    }
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).background(p.glass)
        .clickable { Launcher.safeStart(context, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_GALLERY)) }, contentAlignment = Alignment.BottomStart) {
        val b = bmp
        if (b != null) Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Text(if (b != null) "Souvenir" else "Photos : autorisez l'accès dans Réglages Cristal", color = Color.White, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
            modifier = Modifier.padding(12.dp))
    }
}

// ---------------------------------------------------------------- Notes rapides

@Composable
fun NotesWidget() {
    val prefs = CristalApp.instance.prefs
    val saved by prefs.quickNote.flow.collectAsState()
    var text by remember { mutableStateOf(saved) }
    Column(Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)).background(Color(0xFFFFF4B8)).padding(14.dp)) {
        Text("Notes", color = Color(0xFFB8860B), fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxSize()) {
            if (text.isEmpty()) Text("Touchez pour écrire…", color = Color(0x80000000), fontFamily = Inter, fontSize = 14.sp)
            BasicTextField(text, { text = it; prefs.quickNote.value = it },
                textStyle = TextStyle(fontFamily = Inter, fontSize = 14.sp, color = Color.Black),
                cursorBrush = SolidColor(Color(0xFFB8860B)), modifier = Modifier.fillMaxSize())
        }
    }
}

// ---------------------------------------------------------------- Vue « Aujourd'hui » (page de gauche)

@Composable
fun TodayView(controller: HomeController) {
    val p = LocalPalette.current
    val now = rememberNow(60_000)
    val events = rememberEvents(2)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp).height(42.dp).clip(RoundedCornerShape(12.dp))
                .background(if (p.dark) Color(0x80303035) else Color(0x80FFFFFF)).clickable { controller.spotlightOpen = true }.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Search, null, tint = p.secondaryLabel, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text("Rechercher", color = p.secondaryLabel, fontFamily = Inter, fontSize = 17.sp)
        }
        Text(SimpleDateFormat("EEEE d MMMM", Locale.FRANCE).format(now.time).replaceFirstChar { it.uppercase() },
            color = Color.White, fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 28.sp, modifier = Modifier.padding(vertical = 10.dp))
        val tile = Modifier.fillMaxWidth().aspectRatio(2.1f)
        Box(tile) { WeatherWidget(WidgetSize.MOYEN) }
        Spacer(Modifier.height(14.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(if (p.dark) Color(0xFF1C1C1E) else Color.White).padding(14.dp)) {
            Text("À VENIR", color = CristalColors.Red, fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
            EventsList(events, 6)
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.weight(1f).aspectRatio(1f)) { WidgetView(app.cristal.data.HomeItem.Widget(-10, "batterie", WidgetSize.PETIT)) }
            Box(Modifier.weight(1f).aspectRatio(1f)) { PhotosWidget() }
        }
        Spacer(Modifier.height(14.dp))
        Box(tile) { WidgetView(app.cristal.data.HomeItem.Widget(-11, "suggestions", WidgetSize.MOYEN)) }
        Spacer(Modifier.height(14.dp))
        Box(tile) { NotesWidget() }
        Spacer(Modifier.height(30.dp))
    }
}
