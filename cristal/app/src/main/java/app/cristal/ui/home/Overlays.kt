package app.cristal.ui.home

import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.os.Process
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.graphics.drawable.toBitmap
import app.cristal.CristalApp
import app.cristal.data.AppInfo
import app.cristal.data.HomeItem
import app.cristal.data.HomeLayout
import app.cristal.data.WidgetSize
import app.cristal.ui.theme.CristalColors
import app.cristal.ui.theme.Inter
import app.cristal.ui.theme.LocalPalette
import app.cristal.ui.theme.WallpaperBackground
import app.cristal.util.Calc
import app.cristal.util.Launcher
import kotlin.math.roundToInt

// ------------------------------------------------------------ Dossier ouvert

@Composable
fun FolderOverlay(controller: HomeController, layout: HomeLayout, appsByKey: Map<String, AppInfo>, filter: ColorFilter?) {
    val folder = (layout.pages.flatten() + layout.dock).firstOrNull { it.id == controller.openFolderId } as? HomeItem.Folder
    var last by remember { mutableStateOf<HomeItem.Folder?>(null) }
    if (folder != null) last = folder
    val origin = controller.folderOrigin
    AnimatedVisibility(folder != null, enter = fadeIn(), exit = fadeOut()) {
        val f = folder ?: last ?: return@AnimatedVisibility
        val context = LocalContext.current
        BoxWithConstraints(
            Modifier.fillMaxSize()
                .pointerInput(Unit) { detectTapGestures { controller.openFolderId = null } }
        ) {
            WallpaperBackground(dim = 0.18f)
            val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
            val pivot = TransformOrigin(
                if (origin == Rect.Zero) 0.5f else (origin.center.x / w).coerceIn(0f, 1f),
                if (origin == Rect.Zero) 0.5f else (origin.center.y / h).coerceIn(0f, 1f))
            var appeared by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { appeared = true }
            val sc by animateFloatAsState(if (appeared) 1f else 0.2f, spring(dampingRatio = 0.78f, stiffness = 420f), label = "folder")
            Column(
                Modifier.fillMaxSize().graphicsLayer { scaleX = sc; scaleY = sc; transformOrigin = pivot },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (controller.jiggle) {
                    var name by remember(f.id) { mutableStateOf(f.name) }
                    BasicTextField(
                        name, { name = it; controller.renameFolder(f.id, it) },
                        singleLine = true,
                        textStyle = TextStyle(fontFamily = Inter, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center),
                        cursorBrush = SolidColor(Color.White),
                        modifier = Modifier.padding(horizontal = 40.dp).clip(RoundedCornerShape(14.dp)).background(Color(0x33FFFFFF)).padding(10.dp).fillMaxWidth(),
                    )
                } else {
                    Text(f.name, color = Color.White, fontFamily = Inter, fontSize = 30.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.pointerInput(Unit) { detectTapGestures(onLongPress = { controller.enterJiggle() }) })
                }
                Spacer(Modifier.height(22.dp))
                val pages = f.apps.chunked(9)
                val pState = rememberPagerState { pages.size }
                Box(
                    Modifier.padding(horizontal = 34.dp).fillMaxWidth().aspectRatio(1f)
                        .clip(RoundedCornerShape(38.dp))
                        .background(if (LocalPalette.current.dark) Color(0x80303035) else Color(0x80FFFFFF))
                        .pointerInput(Unit) { detectTapGestures { } }
                ) {
                    HorizontalPager(pState, Modifier.fillMaxSize()) { pi ->
                        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceEvenly) {
                            pages[pi].chunked(3).forEach { row ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    row.forEach { key -> FolderAppCell(controller, f.id, key, appsByKey[key], filter) }
                                    repeat(3 - row.size) { Spacer(Modifier.width(ICON_SIZE + 12.dp)) }
                                }
                            }
                            repeat(3 - pages[pi].chunked(3).size) { Spacer(Modifier.height(ICON_SIZE + 20.dp)) }
                        }
                    }
                }
                if (pages.size > 1) {
                    Spacer(Modifier.height(12.dp)); PageDots(pages.size, pState.currentPage)
                }
            }
        }
    }
}

@Composable
private fun FolderAppCell(controller: HomeController, folderId: Long, key: String, app: AppInfo?, filter: ColorFilter?) {
    val context = LocalContext.current
    var rect by remember { mutableStateOf(Rect.Zero) }
    val badges by CristalApp.instance.notifications.badges.collectAsState()
    Column(
        Modifier.width(ICON_SIZE + 12.dp)
            .onGloballyPositioned { rect = it.boundsInRoot() }
            .jiggleIf(controller.jiggle, key.hashCode().toLong())
            .pointerInput(key) {
                detectTapGestures(onTap = { if (!controller.jiggle && app != null) { controller.openFolderId = null; Launcher.launch(context, app) } })
            }
            .pointerInput(key) {
                var started = false; var grab = Offset.Zero
                detectDragGesturesAfterLongPress(
                    onDragStart = { grab = it; started = false; controller.enterJiggle() },
                    onDrag = { c, a ->
                        c.consume()
                        if (!started) { started = true; controller.dragOutOfFolder(folderId, key, rect, grab) }
                        controller.dragBy(a)
                    },
                    onDragEnd = { if (started) controller.endDrag() },
                    onDragCancel = { if (started) controller.endDrag() },
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            IconImage(app, ICON_SIZE, filter)
            val n = app?.packageName?.let { badges[it] } ?: 0
            if (n > 0 && !controller.jiggle) Badge(n, Modifier.align(Alignment.TopEnd).offset(8.dp, (-6).dp))
        }
        Spacer(Modifier.height(5.dp))
        Text(app?.label ?: "", style = LabelStyle.copy(color = LocalPalette.current.label, shadow = null), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ------------------------------------------------------------ Recherche (Spotlight)

@Composable
fun SpotlightOverlay(controller: HomeController, apps: List<AppInfo>, filter: ColorFilter?) {
    val visible = controller.spotlightOpen || controller.spotlightPull > 0f
    if (!visible) return
    val context = LocalContext.current
    val p = LocalPalette.current
    val progress = if (controller.spotlightOpen) 1f else controller.spotlightPull
    val anim by animateFloatAsState(progress, label = "spot")
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val kb = LocalSoftwareKeyboardController.current
    LaunchedEffect(controller.spotlightOpen) {
        if (controller.spotlightOpen) { runCatching { focus.requestFocus() }; kb?.show() } else query = ""
    }
    val prefs = CristalApp.instance.prefs
    fun close() { controller.spotlightOpen = false; controller.spotlightPull = 0f; kb?.hide() }
    fun open(a: AppInfo) { close(); Launcher.launch(context, a) }

    Box(Modifier.fillMaxSize().graphicsLayer { alpha = anim }) {
        WallpaperBackground(dim = 0f)
        Box(Modifier.fillMaxSize().background(if (p.dark) Color(0xB3000000) else Color(0x8CF2F2F7)))
        Column(Modifier.fillMaxSize().statusBarsPadding().windowInsetsPadding(WindowInsets.ime)
            .graphicsLayer { translationY = (1f - anim) * -120f }) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(12.dp)).background(p.fill).padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Search, null, tint = p.secondaryLabel, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) Text("Rechercher", color = p.secondaryLabel, fontFamily = Inter, fontSize = 17.sp)
                        BasicTextField(
                            query, { query = it }, singleLine = true,
                            textStyle = TextStyle(fontFamily = Inter, fontSize = 17.sp, color = p.label),
                            cursorBrush = SolidColor(CristalColors.Blue),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                val first = searchApps(apps, query).firstOrNull()
                                if (first != null) open(first) else if (query.isNotBlank()) { close(); Launcher.webSearch(context, query) }
                            }),
                            modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text("Annuler", color = CristalColors.Blue, fontFamily = Inter, fontSize = 17.sp, modifier = Modifier.clickable { close() })
            }
            val results = remember(query, apps) { searchApps(apps, query) }
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
                if (query.isBlank()) {
                    item { SectionTitle("Suggestions d'apps") }
                    item {
                        val sugg = apps.sortedByDescending { prefs.launchCount(it.key) * 1000 + (prefs.lastLaunch(it.key) / 3_600_000) }.take(8)
                        GlassCard {
                            sugg.chunked(4).forEach { row ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    row.forEach { a -> SmallAppTile(a, filter) { open(a) } }
                                    repeat(4 - row.size) { Spacer(Modifier.width(72.dp)) }
                                }
                            }
                        }
                    }
                } else {
                    Calc.evaluate(query)?.let { v ->
                        item { SectionTitle("Calculatrice") }
                        item { GlassCard { ResultRow(Icons.Outlined.Calculate, "$query = $v") {} } }
                    }
                    if (results.isNotEmpty()) {
                        item { SectionTitle("Applications") }
                        item {
                            GlassCard {
                                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    results.take(4).forEach { a -> SmallAppTile(a, filter) { open(a) } }
                                    repeat(4 - results.take(4).size) { Spacer(Modifier.width(72.dp)) }
                                }
                            }
                        }
                    }
                    val contacts = searchContacts(context, query)
                    if (contacts.isNotEmpty()) {
                        item { SectionTitle("Contacts") }
                        item { GlassCard { contacts.forEach { (name, uri) -> ResultRow(Icons.Outlined.Person, name) { close(); Launcher.safeStart(context, android.content.Intent(android.content.Intent.ACTION_VIEW, uri)) } } } }
                    }
                    val settings = Launcher.settingsShortcuts.filter { norm(it.first).contains(norm(query)) }
                    if (settings.isNotEmpty()) {
                        item { SectionTitle("Réglages") }
                        item { GlassCard { settings.forEach { s -> ResultRow(Icons.Outlined.Settings, s.first) { close(); Launcher.openSetting(context, s.second) } } } }
                    }
                    item { SectionTitle("Web") }
                    item { GlassCard { ResultRow(Icons.Outlined.Language, "Rechercher « $query » sur le web") { close(); Launcher.webSearch(context, query) } } }
                }
                item { Spacer(Modifier.height(40.dp)) }
            }
        }
    }
}

fun searchContacts(context: android.content.Context, q: String): List<Pair<String, android.net.Uri>> {
    if (q.isBlank() || context.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return emptyList()
    val out = ArrayList<Pair<String, android.net.Uri>>()
    runCatching {
        val uri = android.net.Uri.withAppendedPath(android.provider.ContactsContract.Contacts.CONTENT_FILTER_URI, android.net.Uri.encode(q))
        context.contentResolver.query(uri, arrayOf(android.provider.ContactsContract.Contacts._ID, android.provider.ContactsContract.Contacts.LOOKUP_KEY,
            android.provider.ContactsContract.Contacts.DISPLAY_NAME_PRIMARY), null, null, null)?.use { c ->
            while (c.moveToNext() && out.size < 5) out += (c.getString(2) ?: "") to android.provider.ContactsContract.Contacts.getLookupUri(c.getLong(0), c.getString(1))
        }
    }
    return out
}

fun norm(s: String) = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase().trim()

fun searchApps(apps: List<AppInfo>, q: String): List<AppInfo> {
    val n = norm(q); if (n.isEmpty()) return emptyList()
    return apps.filter { it.sortLabel.contains(n) }
        .sortedWith(compareBy({ !it.sortLabel.startsWith(n) }, { !it.sortLabel.split(' ').any { w -> w.startsWith(n) } }, { it.sortLabel }))
}

@Composable
fun SectionTitle(t: String) {
    Text(t, color = LocalPalette.current.label, fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 20.sp,
        modifier = Modifier.padding(top = 18.dp, bottom = 8.dp, start = 4.dp))
}

@Composable
fun GlassCard(content: @Composable () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (p.dark) Color(0x99262628) else Color(0xB3FFFFFF))) { content() }
}

@Composable
fun ResultRow(icon: ImageVector, text: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = CristalColors.Blue, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, color = p.label, fontFamily = Inter, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun SmallAppTile(a: AppInfo, filter: ColorFilter?, onClick: () -> Unit) {
    Column(Modifier.width(72.dp).clickable(remember { MutableInteractionSource() }, null, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        IconImage(a, 56.dp, filter)
        Spacer(Modifier.height(4.dp))
        Text(a.label, style = LabelStyle.copy(color = LocalPalette.current.label, shadow = null), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ------------------------------------------------------------ Menu contextuel et alertes

private data class MenuEntry(val label: String, val icon: ImageVector?, val destructive: Boolean = false, val image: androidx.compose.ui.graphics.ImageBitmap? = null, val action: () -> Unit)

@Composable
fun ContextMenuOverlay(controller: HomeController, appsByKey: Map<String, AppInfo>, filter: ColorFilter?) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val target = controller.menu
    AnimatedVisibility(target != null, enter = fadeIn(), exit = fadeOut()) {
        val t = target ?: return@AnimatedVisibility
        val item = t.item
        val entries = remember(t) {
            val list = ArrayList<MenuEntry>()
            when (item) {
                is HomeItem.App -> {
                    val app = appsByKey[item.appKey]
                    if (app != null) {
                        val la = context.getSystemService(LauncherApps::class.java)
                        val shortcuts: List<ShortcutInfo> = runCatching {
                            if (!la.hasShortcutHostPermission()) emptyList() else la.getShortcuts(
                                LauncherApps.ShortcutQuery().setPackage(app.packageName)
                                    .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST),
                                app.user) ?: emptyList()
                        }.getOrDefault(emptyList()).sortedBy { it.rank }.take(4)
                        shortcuts.forEach { s ->
                            val img = runCatching { la.getShortcutIconDrawable(s, density.density.toInt() * 160)?.toBitmap(96, 96)?.asImageBitmap() }.getOrNull()
                            list += MenuEntry(s.shortLabel?.toString() ?: "", null, image = img) {
                                controller.menu = null
                                runCatching { la.startShortcut(s, null, null) }
                            }
                        }
                        list += MenuEntry("Modifier l'écran d'accueil", Icons.Outlined.AspectRatio) { controller.enterJiggle() }
                        list += MenuEntry("Infos sur l'app", Icons.Outlined.Info) { controller.menu = null; Launcher.appInfo(context, app) }
                        list += MenuEntry("Retirer de l'écran d'accueil", Icons.Outlined.RemoveCircleOutline) { controller.menu = null; controller.removeItem(item.id) }
                        if (!app.isSystem) list += MenuEntry("Supprimer l'app", Icons.Outlined.Delete, destructive = true) { controller.menu = null; Launcher.uninstall(context, app) }
                    }
                }
                is HomeItem.Folder -> {
                    list += MenuEntry("Renommer", Icons.Outlined.Edit) { controller.menu = null; controller.renameFolder = item.id }
                    list += MenuEntry("Modifier l'écran d'accueil", Icons.Outlined.AspectRatio) { controller.enterJiggle() }
                }
                is HomeItem.Widget -> {
                    WidgetSize.entries.filter { it != item.size }.forEach { s ->
                        list += MenuEntry("Taille : ${s.label.lowercase()}", Icons.Outlined.AspectRatio) { controller.menu = null; controller.resizeWidget(item.id, s) }
                    }
                    list += MenuEntry("Modifier l'écran d'accueil", Icons.Outlined.Bolt) { controller.enterJiggle() }
                    list += MenuEntry("Supprimer le widget", Icons.Outlined.Delete, destructive = true) { controller.menu = null; controller.removeItem(item.id) }
                }
            }
            list
        }
        BoxWithConstraints(Modifier.fillMaxSize().background(Color(0x59000000)).pointerInput(Unit) { detectTapGestures { controller.menu = null } }) {
            val h = constraints.maxHeight
            val r = t.rect
            // Élément mis en avant à sa place
            Box(Modifier.offset { IntOffset(r.left.roundToInt(), r.top.roundToInt()) }
                .size(with(density) { r.width.toDp() }, with(density) { r.height.toDp() })) {
                ItemContent(item, appsByKey, filter, showLabel = false, jiggle = false)
            }
            val menuH = with(density) { (entries.size * 48 + 8).dp.toPx() }
            val below = r.bottom + menuH + 40 < h
            val menuW = with(density) { 250.dp.toPx() }
            val x = (r.left).coerceIn(with(density) { 12.dp.toPx() }, constraints.maxWidth - menuW - with(density) { 12.dp.toPx() })
            val y = if (below) r.bottom + with(density) { 4.dp.toPx() } else r.top - menuH - with(density) { 8.dp.toPx() }
            val p = LocalPalette.current
            Column(
                Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }.width(250.dp)
                    .clip(RoundedCornerShape(14.dp)).background(p.glassStrong)
                    .pointerInput(Unit) { detectTapGestures { } }
            ) {
                entries.forEachIndexed { i, e ->
                    Row(Modifier.fillMaxWidth().height(48.dp).clickable(onClick = e.action).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(e.label, color = if (e.destructive) CristalColors.Red else p.label, fontFamily = Inter, fontSize = 16.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (e.image != null) Image(e.image, null, Modifier.size(22.dp))
                        else if (e.icon != null) Icon(e.icon, null, tint = if (e.destructive) CristalColors.Red else p.label, modifier = Modifier.size(20.dp))
                    }
                    if (i < entries.lastIndex) Box(Modifier.fillMaxWidth().height(0.5.dp).background(p.separator))
                }
            }
        }
    }

    // Confirmation de suppression (bouton « − » du mode édition)
    controller.confirmRemove?.let { item ->
        val app = (item as? HomeItem.App)?.let { appsByKey[it.appKey] }
        when (item) {
            is HomeItem.App -> IosAlert(
                title = "Supprimer « ${app?.label ?: "l'app"} » ?",
                message = "Supprimer l'app efface aussi ses données. Si vous la retirez seulement de l'écran d'accueil, elle reste dans la bibliothèque d'apps.",
                buttons = listOfNotNull(
                    if (app != null && !app.isSystem) Triple("Supprimer l'app", true) { controller.confirmRemove = null; Launcher.uninstall(context, app) } else null,
                    Triple("Retirer de l'écran d'accueil", false) { controller.confirmRemove = null; controller.removeItem(item.id) },
                    Triple("Annuler", false) { controller.confirmRemove = null },
                ),
                onDismiss = { controller.confirmRemove = null },
            )
            is HomeItem.Folder -> IosAlert(
                title = "Retirer « ${item.name} » ?",
                message = "Les apps du dossier resteront disponibles dans la bibliothèque d'apps.",
                buttons = listOf(
                    Triple("Retirer de l'écran d'accueil", true) { controller.confirmRemove = null; controller.removeItem(item.id) },
                    Triple("Annuler", false) { controller.confirmRemove = null },
                ),
                onDismiss = { controller.confirmRemove = null },
            )
            is HomeItem.Widget -> IosAlert(
                title = "Supprimer le widget ?",
                message = "Ce widget sera retiré de l'écran d'accueil.",
                buttons = listOf(
                    Triple("Supprimer", true) { controller.confirmRemove = null; controller.removeItem(item.id) },
                    Triple("Annuler", false) { controller.confirmRemove = null },
                ),
                onDismiss = { controller.confirmRemove = null },
            )
        }
    }

    controller.renameFolder?.let { id ->
        val folder = (controller.layout.pages.flatten() + controller.layout.dock).firstOrNull { it.id == id } as? HomeItem.Folder
        var name by remember(id) { mutableStateOf(folder?.name ?: "") }
        IosAlert(
            title = "Renommer le dossier",
            message = null,
            field = { BasicTextField(name, { name = it }, singleLine = true,
                textStyle = TextStyle(fontFamily = Inter, fontSize = 16.sp, color = LocalPalette.current.label),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(LocalPalette.current.fill).padding(10.dp)) },
            buttons = listOf(
                Triple("Enregistrer", false) { controller.renameFolder(id, name); controller.renameFolder = null },
                Triple("Annuler", false) { controller.renameFolder = null },
            ),
            onDismiss = { controller.renameFolder = null },
        )
    }
}

/** Alerte au style iOS : carte centrée, boutons empilés. */
@Composable
fun IosAlert(
    title: String,
    message: String?,
    buttons: List<Triple<String, Boolean, () -> Unit>>,
    onDismiss: () -> Unit,
    field: (@Composable () -> Unit)? = null,
) {
    val p = LocalPalette.current
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.width(280.dp).clip(RoundedCornerShape(16.dp)).background(p.glassStrong)) {
            Column(Modifier.padding(16.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, color = p.label, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, textAlign = TextAlign.Center)
                if (message != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(message, color = p.label, fontFamily = Inter, fontSize = 13.sp, textAlign = TextAlign.Center)
                }
                if (field != null) { Spacer(Modifier.height(12.dp)); field() }
            }
            buttons.forEach { (label, destructive, action) ->
                Box(Modifier.fillMaxWidth().height(0.5.dp).background(p.separator))
                Box(Modifier.fillMaxWidth().height(46.dp).clickable(onClick = action), contentAlignment = Alignment.Center) {
                    Text(label, color = if (destructive) CristalColors.Red else CristalColors.Blue, fontFamily = Inter, fontSize = 17.sp,
                        fontWeight = if (label == "Annuler") FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
    }
}
