package app.cristal.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cristal.CristalApp
import app.cristal.data.AppCategory
import app.cristal.data.AppInfo
import app.cristal.ui.theme.CristalColors
import app.cristal.ui.theme.Inter
import app.cristal.ui.theme.LocalPalette
import app.cristal.util.Launcher

data class LibraryGroup(val title: String, val apps: List<AppInfo>)

fun buildLibrary(apps: List<AppInfo>): List<LibraryGroup> {
    val prefs = CristalApp.instance.prefs
    val used = apps.filter { prefs.launchCount(it.key) > 0 }.sortedByDescending { prefs.lastLaunch(it.key) }
    val suggestions = (used + apps).distinctBy { it.key }.take(8)
    val recent = apps.filter { !it.isSystem }.sortedByDescending { it.installTime }.take(8)
    val cats = AppCategory.entries.map { c -> LibraryGroup(c.label, apps.filter { it.category == c }.sortedByDescending { prefs.launchCount(it.key) }) }
        .filter { it.apps.isNotEmpty() }
        .sortedWith(compareBy({ it.title == AppCategory.AUTRES.label }, { -it.apps.size }))
    return listOf(LibraryGroup("Suggestions", suggestions), LibraryGroup("Ajouts récents", recent)).filter { it.apps.isNotEmpty() } + cats
}

/** Bibliothèque d'apps : dernière page, apps rangées automatiquement par catégorie. */
@Composable
fun AppLibrary(controller: HomeController, apps: List<AppInfo>, filter: ColorFilter?) {
    val context = LocalContext.current
    val p = LocalPalette.current
    val groups = remember(apps) { buildLibrary(apps) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var openGroup by remember { mutableStateOf<LibraryGroup?>(null) }
    val focus = remember { FocusRequester() }
    val kb = LocalSoftwareKeyboardController.current
    BackHandler(searching || openGroup != null) { searching = false; query = ""; openGroup = null; kb?.hide() }
    LaunchedEffect(searching) { if (searching) runCatching { focus.requestFocus() } }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp).height(42.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (p.dark) Color(0x80303035) else Color(0x80FFFFFF))
                    .clickable { searching = true }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Search, null, tint = p.secondaryLabel, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Bibliothèque d'apps", color = p.secondaryLabel, fontFamily = Inter, fontSize = 17.sp,
                        modifier = Modifier.fillMaxWidth(), textAlign = if (searching) TextAlign.Start else TextAlign.Center)
                    if (searching) BasicTextField(query, { query = it }, singleLine = true,
                        textStyle = TextStyle(fontFamily = Inter, fontSize = 17.sp, color = p.label),
                        cursorBrush = SolidColor(CristalColors.Blue), modifier = Modifier.fillMaxWidth().focusRequester(focus))
                }
                if (searching) Text("Annuler", color = CristalColors.Blue, fontFamily = Inter, fontSize = 16.sp,
                    modifier = Modifier.padding(start = 8.dp).clickable { searching = false; query = ""; kb?.hide() })
            }
            if (searching) {
                val list = if (query.isBlank()) apps else searchApps(apps, query)
                val grouped = list.groupBy { it.sortLabel.firstOrNull()?.uppercaseChar()?.takeIf { c -> c.isLetter() } ?: '#' }
                LazyColumn(Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)).background(if (p.dark) Color(0xCC1C1C1E) else Color(0xCCFFFFFF))) {
                    grouped.toSortedMap().forEach { (letter, items) ->
                        item(key = "h$letter") { Text("$letter", color = p.secondaryLabel, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.padding(start = 14.dp, top = 10.dp)) }
                        items(items, key = { it.key }) { a ->
                            Row(Modifier.fillMaxWidth().clickable { kb?.hide(); Launcher.launch(context, a) }.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                IconImage(a, 40.dp, filter)
                                Spacer(Modifier.width(12.dp))
                                Text(a.label, color = p.label, fontFamily = Inter, fontSize = 16.sp)
                            }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(GridCells.Fixed(2), Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(groups, key = { it.title }) { g -> LibraryTile(g, filter, { openGroup = g }) { Launcher.launch(context, it) } }
                    item(span = { GridItemSpan(2) }) { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
        AnimatedVisibility(openGroup != null, enter = fadeIn(), exit = fadeOut()) {
            val g = openGroup ?: return@AnimatedVisibility
            Box(Modifier.fillMaxSize().background(Color(0x99000000)).pointerInput(Unit) { detectTapGestures { openGroup = null } }) {
                Column(Modifier.align(Alignment.Center).padding(24.dp).fillMaxWidth().clip(RoundedCornerShape(30.dp))
                    .background(if (p.dark) Color(0xE61C1C1E) else Color(0xE6F7F7FA)).pointerInput(Unit) { detectTapGestures { } }.padding(16.dp)) {
                    Text(g.title, color = p.label, fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 22.sp, modifier = Modifier.padding(bottom = 12.dp))
                    LazyVerticalGrid(GridCells.Fixed(4), Modifier.fillMaxWidth().height(380.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(g.apps, key = { it.key }) { a -> SmallAppTile(a, filter) { openGroup = null; Launcher.launch(context, a) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryTile(g: LibraryGroup, filter: ColorFilter?, onOpen: () -> Unit, onLaunch: (AppInfo) -> Unit) {
    val p = LocalPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(26.dp))
                .background(if (p.dark) Color(0x66303036) else Color(0x66FFFFFF)).padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            for (r in 0 until 2) {
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.SpaceBetween) {
                    for (c in 0 until 2) {
                        val idx = r * 2 + c
                        Box(Modifier.weight(1f).aspectRatio(1f).padding(4.dp), contentAlignment = Alignment.Center) {
                            if (idx < 3 || g.apps.size == 4) {
                                g.apps.getOrNull(idx)?.let { a -> Box(Modifier.clickable { onLaunch(a) }) { IconImage(a, 58.dp, filter) } }
                            } else if (g.apps.size > 3) {
                                // Grappe de 4 mini-icônes : ouvre la catégorie
                                Column(Modifier.clickable(onClick = onOpen), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    g.apps.drop(3).take(4).chunked(2).forEach { row ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { row.forEach { IconImage(it, 27.dp, filter) } }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(g.title, style = LabelStyle.copy(fontSize = 12.5.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
