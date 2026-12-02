package app.cristal.ui.home

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import app.cristal.CristalApp
import app.cristal.data.AppCategory
import app.cristal.data.HomeItem
import app.cristal.data.HomeLayout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Cible d'un menu contextuel (appui long sans déplacement). */
data class MenuTarget(val item: HomeItem, val rect: Rect, val inDock: Boolean)

/** État de l'écran d'accueil : mode édition, dossiers, recherche, glisser-déposer. */
class HomeController(val scope: CoroutineScope) {
    private val store = CristalApp.instance.layout
    private val apps = CristalApp.instance.apps

    var jiggle by mutableStateOf(false)
    var openFolderId by mutableStateOf<Long?>(null)
    var folderOrigin by mutableStateOf(Rect.Zero)
    var spotlightOpen by mutableStateOf(false)
    var spotlightPull by mutableStateOf(0f)
    var menu by mutableStateOf<MenuTarget?>(null)
    var widgetGallery by mutableStateOf(false)
    var renameFolder by mutableStateOf<Long?>(null)
    var confirmRemove by mutableStateOf<HomeItem?>(null)

    lateinit var pager: PagerState
    var screenWidth = 0f
    var edgePx = 40f
    var dockRect = Rect.Zero

    // --- Glisser-déposer ---
    var dragItem by mutableStateOf<HomeItem?>(null)
    var dragPointer by mutableStateOf(Offset.Zero)
    var dragGrab = Offset.Zero
    var dragSize by mutableStateOf(Size.Zero)
    var mergeTarget by mutableStateOf<Long?>(null)
    val bounds = HashMap<Long, Rect>()
    private var dwellKey: String? = null
    private var dwellJob: Job? = null
    private var edgeJob: Job? = null

    val layout get() = store.layout.value
    /** Index de la page d'accueil affichée (la page 0 du pager est la vue « Aujourd'hui »). */
    val homePage get() = (pager.currentPage - 1).coerceIn(0, (layout.pages.size - 1).coerceAtLeast(0))

    fun closeAll(): Boolean {
        val any = jiggle || openFolderId != null || spotlightOpen || menu != null || widgetGallery || renameFolder != null || confirmRemove != null
        menu = null; openFolderId = null; spotlightOpen = false; spotlightPull = 0f; widgetGallery = false
        renameFolder = null; confirmRemove = null
        if (jiggle) { jiggle = false; store.set(layout) }
        return any
    }

    fun onHomePressed() {
        if (!closeAll()) scope.launch { if (pager.currentPage != 1) pager.animateScrollToPage(1) }
    }

    fun enterJiggle() { menu = null; jiggle = true }
    fun exitJiggle() { jiggle = false; store.set(layout) }

    // ---------- Glisser ----------

    fun startDrag(item: HomeItem, rect: Rect, grab: Offset) {
        menu = null
        jiggle = true
        dragItem = item
        dragGrab = grab
        dragSize = rect.size
        dragPointer = rect.topLeft + grab
        mergeTarget = null
    }

    /** Sortie d'une app d'un dossier ouvert : elle devient un élément libre de la page courante. */
    fun dragOutOfFolder(folderId: Long, appKey: String, rect: Rect, grab: Offset) {
        val l = layout
        val newItem = HomeItem.App(store.newId(), appKey)
        fun fix(items: List<HomeItem>) = items.map { i ->
            if (i is HomeItem.Folder && i.id == folderId) {
                val rest = i.apps - appKey
                if (rest.size == 1) HomeItem.App(i.id, rest[0]) else i.copy(apps = rest)
            } else i
        }
        val page = homePage
        val pages = l.pages.map { fix(it) }.toMutableList()
        pages[page] = pages[page] + newItem
        store.setLive(HomeLayout(pages, fix(l.dock)))
        openFolderId = null
        startDrag(newItem, rect, grab)
    }

    fun dragBy(delta: Offset) {
        dragPointer += delta
        evaluate()
    }

    private fun locate(l: HomeLayout, id: Long): Pair<Int, Int>? { // (container : -1 = dock, sinon page), index
        l.dock.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let { return -1 to it }
        l.pages.forEachIndexed { p, items -> items.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let { return p to it } }
        return null
    }

    private fun dwell(key: String, ms: Long, action: () -> Unit) {
        if (dwellKey == key) return
        dwellKey = key
        dwellJob?.cancel()
        dwellJob = scope.launch { delay(ms); action() }
    }

    private fun evaluate() {
        val item = dragItem ?: return
        val l = layout
        val p = dragPointer
        // Bords de l'écran : changement de page
        val atEdge = p.x < edgePx || p.x > screenWidth - edgePx
        if (atEdge && edgeJob?.isActive != true && p.y < dockRect.top) {
            edgeJob = scope.launch {
                delay(650)
                while (dragItem != null) {
                    val pt = dragPointer
                    if (!(pt.x < edgePx || pt.x > screenWidth - edgePx)) break
                    val dir = if (pt.x < edgePx) -1 else 1
                    val target = (pager.currentPage - 1) + dir
                    val cur = layout
                    if (target < 0) break
                    val pages = cur.pages.toMutableList()
                    if (target >= pages.size) {
                        if (pages.last().none { it.id != item.id }) break // pas de page vide en double
                        pages += emptyList<HomeItem>()
                    }
                    val removed = removeEverywhere(HomeLayout(pages, cur.dock), item.id)
                    val np = removed.pages.toMutableList()
                    np[target] = np[target] + item
                    store.setLive(HomeLayout(np, removed.dock))
                    pager.animateScrollToPage(target + 1)
                    delay(900)
                }
            }
        } else if (!atEdge) edgeJob?.cancel()

        val inDock = p.y >= dockRect.top - 10f && item !is HomeItem.Widget
        val page = pager.currentPage - 1
        val container: List<HomeItem> = if (inDock) l.dock else l.pages.getOrNull(page) ?: return
        val hovered = container.firstOrNull { it.id != item.id && bounds[it.id]?.contains(p) == true }
        if (hovered != null) {
            val r = bounds[hovered.id]!!
            val iconSide = r.width * 0.62f
            val iconRect = Rect(Offset(r.center.x - iconSide / 2, r.top + r.height * 0.06f), Size(iconSide, iconSide))
            val canMerge = item is HomeItem.App && (hovered is HomeItem.App || hovered is HomeItem.Folder) &&
                iconRect.deflate(iconSide * 0.15f).contains(p)
            if (canMerge) {
                dwell("merge:${hovered.id}", 380) { mergeTarget = hovered.id }
                return
            }
            mergeTarget = null
            dwell("move:${hovered.id}:$inDock", 140) { moveNear(hovered.id, if (inDock) -1 else page) }
        } else {
            mergeTarget = null
            if (inDock) {
                val loc = locate(l, item.id)
                if (loc?.first != -1 && l.dock.size < 4) dwell("dock-end", 160) { moveTo(-1, Int.MAX_VALUE) }
            } else {
                val lastBottom = container.filter { it.id != item.id }.mapNotNull { bounds[it.id]?.bottom }.maxOrNull() ?: 0f
                val loc = locate(l, item.id)
                if ((p.y > lastBottom || container.none { it.id != item.id }) && !(loc?.first == page && loc.second == container.lastIndex))
                    dwell("end:$page", 200) { moveTo(page, Int.MAX_VALUE) }
                else dwellKey = null
            }
        }
    }

    private fun removeEverywhere(l: HomeLayout, id: Long) =
        HomeLayout(l.pages.map { it.filter { i -> i.id != id } }, l.dock.filter { it.id != id })

    private fun moveNear(targetId: Long, container: Int) {
        val item = dragItem ?: return
        val l = layout
        val from = locate(l, item.id) ?: return
        val removed = removeEverywhere(l, item.id)
        val list = (if (container == -1) removed.dock else removed.pages.getOrNull(container) ?: return).toMutableList()
        if (container == -1 && from.first != -1 && list.size >= 4) return
        val tIdx = list.indexOfFirst { it.id == targetId }.takeIf { it >= 0 } ?: return
        val origTargetIdx = (if (container == -1) l.dock else l.pages[container]).indexOfFirst { it.id == targetId }
        val after = from.first == container && from.second < origTargetIdx
        list.add(if (after) tIdx + 1 else tIdx, item)
        commitLive(removed, container, list)
    }

    private fun moveTo(container: Int, index: Int) {
        val item = dragItem ?: return
        val removed = removeEverywhere(layout, item.id)
        val list = (if (container == -1) removed.dock else removed.pages.getOrNull(container) ?: return).toMutableList()
        if (container == -1 && list.size >= 4) return
        list.add(index.coerceAtMost(list.size), item)
        commitLive(removed, container, list)
    }

    private fun commitLive(base: HomeLayout, container: Int, list: List<HomeItem>) {
        val l = if (container == -1) base.copy(dock = list)
        else base.copy(pages = base.pages.toMutableList().also { it[container] = list })
        store.setLive(l)
    }

    fun endDrag() {
        val item = dragItem ?: return
        edgeJob?.cancel(); dwellJob?.cancel(); dwellKey = null
        val target = mergeTarget
        var l = layout
        if (target != null && item is HomeItem.App) {
            l = removeEverywhere(l, item.id)
            fun merge(items: List<HomeItem>) = items.map { i ->
                when {
                    i.id != target -> i
                    i is HomeItem.App -> HomeItem.Folder(i.id, folderName(i.appKey, item.appKey), listOf(i.appKey, item.appKey))
                    i is HomeItem.Folder -> i.copy(apps = i.apps + item.appKey)
                    else -> i
                }
            }
            l = HomeLayout(l.pages.map { merge(it) }, merge(l.dock))
        }
        dragItem = null
        mergeTarget = null
        store.set(l)
        val maxPage = store.layout.value.pages.lastIndex
        if (pager.currentPage - 1 > maxPage) scope.launch { pager.scrollToPage(maxPage + 1) }
    }

    private fun folderName(a: String, b: String): String {
        val ca = apps.byKey(a)?.category; val cb = apps.byKey(b)?.category
        return if (ca != null && ca == cb && ca != AppCategory.AUTRES) ca.label else "Dossier"
    }

    // ---------- Modifications directes ----------

    fun removeItem(id: Long) {
        store.set(removeEverywhere(layout, id))
    }

    fun renameFolder(id: Long, name: String) {
        fun f(items: List<HomeItem>) = items.map { if (it is HomeItem.Folder && it.id == id) it.copy(name = name.ifBlank { "Dossier" }) else it }
        store.set(HomeLayout(layout.pages.map { f(it) }, f(layout.dock)))
    }

    fun resizeWidget(id: Long, size: app.cristal.data.WidgetSize) {
        fun f(items: List<HomeItem>) = items.map { if (it is HomeItem.Widget && it.id == id) it.copy(size = size) else it }
        store.set(HomeLayout(layout.pages.map { f(it) }, layout.dock))
    }

    fun addToHome(item: HomeItem, page: Int = homePage) {
        val l = layout
        val p = page.coerceIn(0, l.pages.lastIndex)
        val pages = l.pages.toMutableList()
        pages[p] = listOf(item) + pages[p]
        store.set(HomeLayout(pages, l.dock))
    }

    fun addAppToHome(appKey: String) {
        val l = layout
        val pages = l.pages.toMutableList()
        pages[pages.lastIndex] = pages.last() + HomeItem.App(store.newId(), appKey)
        store.set(HomeLayout(pages, l.dock))
    }

    fun newId() = store.newId()
}
