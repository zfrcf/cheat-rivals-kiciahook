package app.cristal.ui.home

import android.graphics.Rect as AndroidRect
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cristal.CristalApp
import app.cristal.ui.theme.CristalStatusBar
import app.cristal.data.AppInfo
import app.cristal.data.GridPacker
import app.cristal.data.HomeItem
import app.cristal.ui.theme.Inter
import app.cristal.ui.theme.LocalPalette
import app.cristal.ui.theme.WallpaperBackground
import app.cristal.util.Launcher
import kotlin.math.roundToInt

val ICON_SIZE = 60.dp

@Composable
fun HomeScreen(controller: HomeController) {
    val app = CristalApp.instance
    val layout by app.layout.layout.collectAsState()
    val apps by app.apps.apps.collectAsState()
    val cols by app.prefs.gridCols.flow.collectAsState()
    val rows by app.prefs.gridRows.flow.collectAsState()
    val appsByKey = remember(apps) { apps.associateBy { it.key } }
    // Page 0 = vue « Aujourd'hui », puis les pages d'accueil, puis la bibliothèque d'apps
    val pager = rememberPagerState(initialPage = 1) { layout.pages.size + 2 }
    controller.pager = pager
    val density = LocalDensity.current
    val filter = rememberIconFilter()

    BackHandler(enabled = controller.jiggle || controller.openFolderId != null || controller.spotlightOpen ||
        controller.menu != null || controller.widgetGallery) { controller.closeAll() }

    val libraryPage = layout.pages.size + 1
    val pos = pager.currentPage + pager.currentPageOffsetFraction
    val libFraction = maxOf((pos - (libraryPage - 1)).coerceIn(0f, 1f), (1f - pos).coerceIn(0f, 1f))

    BoxWithConstraints(Modifier.fillMaxSize()) {
        controller.screenWidth = constraints.maxWidth.toFloat()
        controller.edgePx = with(density) { 28.dp.toPx() }
        WallpaperBackground(dim = 0.25f * libFraction)

        val iosBar by app.prefs.modStatusBar.flow.collectAsState()
        val statusTop = maxOf(WindowInsets.statusBars.asPaddingValues().calculateTopPadding(), if (iosBar) 30.dp else 0.dp)
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        Column(Modifier.fillMaxSize().padding(top = statusTop + 8.dp, bottom = navBottom + 6.dp)) {
            // Grille paginée + recherche (glisser vers le bas)
            Box(Modifier.weight(1f).fillMaxWidth()
                .pointerInput(controller.jiggle) {
                    if (controller.jiggle) return@pointerInput
                    detectVerticalDragGestures(
                        onDragEnd = { if (controller.spotlightPull > 0.3f) { controller.spotlightOpen = true }; controller.spotlightPull = 0f },
                        onDragCancel = { controller.spotlightPull = 0f },
                    ) { change, dy ->
                        if (pager.currentPage in 1 until libraryPage) {
                            controller.spotlightPull = (controller.spotlightPull + dy / 400f).coerceIn(0f, 1f)
                            change.consume()
                        }
                    }
                }
            ) {
                HorizontalPager(
                    state = pager,
                    modifier = Modifier.fillMaxSize(),
                    userScrollEnabled = controller.dragItem == null,
                    beyondViewportPageCount = 1,
                    key = { it },
                ) { page ->
                    if (page == 0) {
                        TodayView(controller)
                    } else if (page <= layout.pages.size) {
                        HomePage(controller, layout.pages[page - 1], appsByKey, cols, rows, filter)
                    } else {
                        AppLibrary(controller, apps, filter)
                    }
                }
            }
            // Points de pagination
            Box(Modifier.fillMaxWidth().height(26.dp).graphicsLayer { alpha = 1f - libFraction }, contentAlignment = Alignment.Center) {
                PageDots(layout.pages.size, pager.currentPage - 1)
            }
            // Dock
            Box(Modifier.graphicsLayer { alpha = 1f - libFraction; translationY = libFraction * 300f }) {
                Dock(controller, layout.dock, appsByKey, filter)
            }
        }

        if (iosBar) CristalStatusBar()

        // Boutons du mode édition
        AnimatedVisibility(controller.jiggle && controller.dragItem == null, enter = fadeIn(), exit = fadeOut(),
            modifier = Modifier.padding(top = statusTop + 4.dp).fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                PillButton("+") { controller.widgetGallery = true }
                Spacer(Modifier.weight(1f))
                PillButton("OK") { controller.exitJiggle() }
            }
        }

        // Élément en cours de déplacement
        controller.dragItem?.let { item ->
            val s = controller.dragSize
            Box(
                Modifier
                    .offset { (controller.dragPointer - controller.dragGrab).let { IntOffset(it.x.roundToInt(), it.y.roundToInt()) } }
                    .size(with(density) { s.width.toDp() }, with(density) { s.height.toDp() })
                    .graphicsLayer { scaleX = 1.08f; scaleY = 1.08f; alpha = 0.95f }
            ) {
                ItemContent(item, appsByKey, filter, showLabel = item !is HomeItem.App || true, jiggle = false, dragging = true)
            }
        }

        FolderOverlay(controller, layout, appsByKey, filter)
        SpotlightOverlay(controller, apps, filter)
        ContextMenuOverlay(controller, appsByKey, filter)
        WidgetGallery(controller)
    }
}

@Composable
fun PillButton(text: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(if (p.dark) Color(0x99505055) else Color(0xB3F2F2F7))
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 7.dp)
    ) {
        Text(text, color = p.label, fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

@Composable
fun PageDots(count: Int, current: Int) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { i ->
            Box(
                Modifier.padding(horizontal = 4.dp).size(7.dp).clip(CircleShape)
                    .background(if (i == current) Color.White else Color.White.copy(alpha = 0.35f))
            )
        }
    }
}

@Composable
fun HomePage(
    controller: HomeController,
    items: List<HomeItem>,
    appsByKey: Map<String, AppInfo>,
    cols: Int,
    rows: Int,
    filter: ColorFilter?,
) {
    val haptic = LocalHapticFeedback.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    val currentItems by rememberUpdatedState(items)
    BoxWithConstraints(
        Modifier.fillMaxSize().padding(horizontal = 8.dp)
            .onGloballyPositioned { origin = it.boundsInRoot().topLeft }
            .pointerInput(controller.jiggle) {
                detectTapGestures(
                    onLongPress = { o ->
                        // Appui long sur une zone vide uniquement (sur une icône : menu contextuel)
                        val pt = origin + o
                        val onItem = currentItems.any { controller.bounds[it.id]?.contains(pt) == true }
                        if (!controller.jiggle && !onItem) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); controller.enterJiggle() }
                    },
                    onTap = { if (controller.jiggle) controller.exitJiggle() },
                )
            }
    ) {
        val cellW = maxWidth / cols
        val cellH = maxHeight / rows
        val (placed, _) = remember(items, cols, rows) { GridPacker.pack(items, cols, rows) }
        val density = LocalDensity.current
        for (pl in placed) {
            key(pl.item.id) {
                val target = with(density) { IntOffset((cellW * pl.col).roundToPx(), (cellH * pl.row).roundToPx()) }
                val off by animateIntOffsetAsState(target, spring(stiffness = 500f), label = "pos")
                Box(
                    Modifier.offset { off }.size(cellW * pl.item.spanW, cellH * pl.item.spanH),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    HomeItemCell(controller, pl.item, appsByKey, filter, cellW, inDock = false)
                }
            }
        }
    }
}

@Composable
fun Dock(controller: HomeController, dock: List<HomeItem>, appsByKey: Map<String, AppInfo>, filter: ColorFilter?) {
    val p = LocalPalette.current
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(94.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(if (p.dark) Color(0x59303036) else Color(0x66FFFFFF))
            .onGloballyPositioned { controller.dockRect = it.boundsInRoot() },
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 6.dp)) {
            val slotW = maxWidth / 4
            val density = LocalDensity.current
            val startX = (maxWidth - slotW * dock.size) / 2
            dock.forEachIndexed { i, item ->
                key(item.id) {
                    val target = with(density) { IntOffset((startX + slotW * i).roundToPx(), 0) }
                    val off by animateIntOffsetAsState(target, spring(stiffness = 500f), label = "dock")
                    Box(Modifier.offset { off }.size(slotW, maxHeight), contentAlignment = Alignment.Center) {
                        HomeItemCell(controller, item, appsByKey, filter, slotW, inDock = true)
                    }
                }
            }
        }
    }
}

/** Cellule interactive : appui, appui long (menu), glisser (mode édition). */
@Composable
fun HomeItemCell(
    controller: HomeController,
    item: HomeItem,
    appsByKey: Map<String, AppInfo>,
    filter: ColorFilter?,
    cellW: Dp,
    inDock: Boolean,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val current by rememberUpdatedState(item)
    var pressed by remember { mutableStateOf(false) }
    var myRect by remember { mutableStateOf(Rect.Zero) }
    val isDragged = controller.dragItem?.id == item.id
    val pressScale by animateFloatAsState(if (pressed && !controller.jiggle) 0.92f else 1f, label = "press")

    Box(
        Modifier
            .onGloballyPositioned { val r = it.boundsInRoot(); myRect = r; controller.bounds[item.id] = r }
            .graphicsLayer { alpha = if (isDragged) 0f else 1f; scaleX = pressScale; scaleY = pressScale }
            .pointerInput(item.id, controller.jiggle) {
                detectTapGestures(
                    onPress = { pressed = true; tryAwaitRelease(); pressed = false },
                    onTap = {
                        when (val it = current) {
                            is HomeItem.App -> if (!controller.jiggle) appsByKey[it.appKey]?.let { a ->
                                Launcher.launch(context, a, view, AndroidRect(myRect.left.toInt(), myRect.top.toInt(), myRect.right.toInt(), myRect.bottom.toInt()))
                            }
                            is HomeItem.Folder -> { controller.folderOrigin = myRect; controller.openFolderId = it.id }
                            is HomeItem.Widget -> if (controller.jiggle) Unit
                        }
                    },
                )
            }
            .pointerInput(item.id) {
                var moved = 0f
                var started = false
                var grab = Offset.Zero
                detectDragGesturesAfterLongPress(
                    onDragStart = { o -> moved = 0f; started = false; grab = o; haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                    onDrag = { change, amount ->
                        change.consume()
                        moved += amount.getDistance()
                        if (!started && (moved > 14f || controller.jiggle)) {
                            started = true
                            controller.startDrag(current, myRect, grab)
                        }
                        if (started) controller.dragBy(amount)
                    },
                    onDragEnd = {
                        if (started) controller.endDrag()
                        else if (!controller.jiggle) controller.menu = MenuTarget(current, myRect, inDock)
                    },
                    onDragCancel = { if (started) controller.endDrag() },
                )
            }
    ) {
        ItemContent(item, appsByKey, filter, showLabel = !inDock, jiggle = controller.jiggle && !isDragged,
            highlighted = controller.mergeTarget == item.id,
            onMinus = { controller.confirmRemove = item })
    }
}

/** Rendu visuel d'un élément (icône + nom, dossier ou widget). */
@Composable
fun ItemContent(
    item: HomeItem,
    appsByKey: Map<String, AppInfo>,
    filter: ColorFilter?,
    showLabel: Boolean,
    jiggle: Boolean,
    dragging: Boolean = false,
    highlighted: Boolean = false,
    onMinus: () -> Unit = {},
) {
    val prefs = CristalApp.instance.prefs
    val labels by prefs.showLabels.flow.collectAsState()
    val badgesOn by prefs.badges.flow.collectAsState()
    val badges by CristalApp.instance.notifications.badges.collectAsState()
    when (item) {
        is HomeItem.Widget -> {
            Box(Modifier.jiggleIf(jiggle, item.id).padding(horizontal = 12.dp, vertical = 6.dp)) {
                WidgetView(item)
                if (jiggle) MinusButton(onMinus, Modifier.offset((-8).dp, (-8).dp))
            }
        }
        else -> {
            Column(Modifier.jiggleIf(jiggle, item.id).padding(top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box {
                    when (item) {
                        is HomeItem.App -> IconImage(appsByKey[item.appKey], ICON_SIZE, filter)
                        is HomeItem.Folder -> FolderIcon(item.apps, ICON_SIZE, filter, highlighted)
                        else -> {}
                    }
                    if (highlighted && item is HomeItem.App) Box(Modifier.size(ICON_SIZE).graphicsLayer { scaleX = 1.15f; scaleY = 1.15f }.clip(app.cristal.ui.theme.SquircleShape).background(Color(0x33FFFFFF)))
                    val count = when (item) {
                        is HomeItem.App -> appsByKey[item.appKey]?.packageName?.let { badges[it] } ?: 0
                        is HomeItem.Folder -> item.apps.sumOf { k -> appsByKey[k]?.packageName?.let { badges[it] } ?: 0 }
                        else -> 0
                    }
                    if (badgesOn && count > 0 && !jiggle) Badge(count, Modifier.align(Alignment.TopEnd).offset(8.dp, (-6).dp))
                    if (jiggle) MinusButton(onMinus, Modifier.align(Alignment.TopStart).offset((-7).dp, (-7).dp))
                }
                if (showLabel && labels && !dragging) {
                    Spacer(Modifier.height(5.dp))
                    val name = when (item) {
                        is HomeItem.App -> appsByKey[item.appKey]?.label ?: ""
                        is HomeItem.Folder -> item.name
                        else -> ""
                    }
                    Text(name, style = LabelStyle, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(ICON_SIZE + 18.dp))
                }
            }
        }
    }
}
