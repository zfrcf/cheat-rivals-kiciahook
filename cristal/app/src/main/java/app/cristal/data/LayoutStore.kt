package app.cristal.data

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

enum class WidgetSize(val w: Int, val h: Int, val label: String) {
    PETIT(2, 2, "Petit"), MOYEN(4, 2, "Moyen"), GRAND(4, 4, "Grand")
}

@Immutable
sealed class HomeItem {
    abstract val id: Long

    @Immutable data class App(override val id: Long, val appKey: String) : HomeItem()
    @Immutable data class Folder(override val id: Long, val name: String, val apps: List<String>) : HomeItem()
    /** kind = "horloge", "calendrier", "batterie", "suggestions", "musique" ou "android" (appWidgetId). */
    @Immutable data class Widget(override val id: Long, val kind: String, val size: WidgetSize, val appWidgetId: Int = -1) : HomeItem()

    val spanW get() = if (this is Widget) size.w else 1
    val spanH get() = if (this is Widget) size.h else 1
}

@Immutable
data class HomeLayout(val pages: List<List<HomeItem>>, val dock: List<HomeItem>)

/** Position calculée d'un élément dans la grille d'une page. */
data class Placement(val item: HomeItem, val col: Int, val row: Int)

object GridPacker {
    /** Place les éléments dans l'ordre, au premier emplacement libre (comme iOS). Renvoie placés + débordement. */
    fun pack(items: List<HomeItem>, cols: Int, rows: Int): Pair<List<Placement>, List<HomeItem>> {
        val occ = Array(rows) { BooleanArray(cols) }
        val placed = ArrayList<Placement>()
        val overflow = ArrayList<HomeItem>()
        for (item in items) {
            val w = item.spanW.coerceAtMost(cols); val h = item.spanH.coerceAtMost(rows)
            var done = false
            loop@ for (r in 0..rows - h) for (c in 0..cols - w) {
                var free = true
                for (dr in 0 until h) for (dc in 0 until w) if (occ[r + dr][c + dc]) free = false
                if (free) {
                    for (dr in 0 until h) for (dc in 0 until w) occ[r + dr][c + dc] = true
                    placed += Placement(item, c, r); done = true; break@loop
                }
            }
            if (!done) overflow += item
        }
        return placed to overflow
    }
}

class LayoutStore(
    private val context: Context,
    private val apps: AppRepository,
    private val prefs: Prefs,
    private val scope: CoroutineScope,
) {
    private val file = File(context.filesDir, "home_layout.json")
    private val _layout = MutableStateFlow(HomeLayout(emptyList(), emptyList()))
    val layout: StateFlow<HomeLayout> get() = _layout
    private var nextId = 1L
    private var loaded = false
    private var knownApps: Set<String> = emptySet()

    init {
        scope.launch {
            apps.apps.collect { list -> if (list.isNotEmpty()) onAppsChanged(list) }
        }
        scope.launch { prefs.gridCols.flow.collect { if (loaded) set(_layout.value) } }
        scope.launch { prefs.gridRows.flow.collect { if (loaded) set(_layout.value) } }
    }

    fun newId() = nextId++

    private fun onAppsChanged(list: List<AppInfo>) {
        if (!loaded) {
            loaded = true
            val restored = runCatching { if (file.exists()) fromJson(JSONObject(file.readText())) else null }.getOrNull()
            if (restored != null) { _layout.value = restored; knownApps = list.map { it.key }.toSet(); set(cleanup(restored, list)) }
            else { set(defaultLayout(list)); knownApps = list.map { it.key }.toSet() }
            return
        }
        // Nouvelles apps : ajoutées à la fin de la dernière page (comme iOS par défaut)
        val keys = list.map { it.key }.toSet()
        val added = keys - knownApps
        knownApps = keys
        var l = cleanup(_layout.value, list)
        if (added.isNotEmpty()) {
            val pages = l.pages.toMutableList()
            val newItems = added.map { HomeItem.App(newId(), it) }
            if (pages.isEmpty()) pages += emptyList<HomeItem>()
            pages[pages.lastIndex] = pages.last() + newItems
            l = l.copy(pages = pages)
        }
        set(l)
    }


    /** Retire les apps désinstallées. */
    private fun cleanup(l: HomeLayout, list: List<AppInfo>): HomeLayout {
        val keys = list.map { it.key }.toSet()
        fun fix(items: List<HomeItem>) = items.mapNotNull { i ->
            when (i) {
                is HomeItem.App -> i.takeIf { it.appKey in keys }
                is HomeItem.Folder -> {
                    val a = i.apps.filter { it in keys }
                    when (a.size) { 0 -> null; 1 -> HomeItem.App(i.id, a[0]); else -> i.copy(apps = a) }
                }
                is HomeItem.Widget -> i
            }
        }
        return HomeLayout(l.pages.map { fix(it) }, fix(l.dock))
    }

    private fun defaultLayout(list: List<AppInfo>): HomeLayout {
        val dock = apps.defaultDock().map { HomeItem.App(newId(), it.key) }
        val dockKeys = dock.map { it.appKey }.toSet()
        val favorites = listOf("settings", "gallery", "photo", "calendar", "clock", "deskclock", "camera", "maps", "mail", "email", "vending", "weather", "notepad", "notes", "calculator", "music", "youtube", "whatsapp")
        val rest = list.filter { it.key !in dockKeys }
        val first = rest.filter { a -> favorites.any { a.packageName.contains(it) } }.take(16)
        val page1 = listOf<HomeItem>(
            HomeItem.Widget(newId(), "horloge", WidgetSize.PETIT),
            HomeItem.Widget(newId(), "calendrier", WidgetSize.PETIT),
        ) + first.map { HomeItem.App(newId(), it.key) }
        val others = rest.filter { it !in first }.map { HomeItem.App(newId(), it.key) }
        return HomeLayout(listOf(page1, others), dock)
    }

    /** Normalise : cascade du débordement vers les pages suivantes, pages vides supprimées. */
    fun normalize(l: HomeLayout, keepEmpty: Boolean = false): HomeLayout {
        val cols = prefs.gridCols.value; val rows = prefs.gridRows.value
        val pages = l.pages.map { it.toMutableList() }.toMutableList()
        var i = 0
        while (i < pages.size) {
            val (_, overflow) = GridPacker.pack(pages[i], cols, rows)
            if (overflow.isNotEmpty()) {
                pages[i].removeAll(overflow.toSet())
                if (i + 1 >= pages.size) pages += mutableListOf<HomeItem>()
                pages[i + 1].addAll(0, overflow)
            }
            i++
        }
        val cleaned = pages.filterIndexed { idx, p -> keepEmpty || p.isNotEmpty() || idx == 0 }.map { it.toList() }
        return HomeLayout(cleaned.ifEmpty { listOf(emptyList()) }, l.dock.take(4))
    }

    fun set(l: HomeLayout, normalizeIt: Boolean = true) {
        val n = if (normalizeIt) normalize(l) else l
        _layout.value = n
        save(n)
    }

    /** Mise à jour pendant un glisser-déposer (sans supprimer la page vide en cours). */
    fun setLive(l: HomeLayout) { _layout.value = normalize(l, keepEmpty = true) }

    private fun save(l: HomeLayout) {
        val json = toJson(l).toString()
        scope.launch(Dispatchers.IO) { runCatching { file.writeText(json) } }
    }

    fun resetToDefault() { set(defaultLayout(apps.apps.value)) }

    // ---------- JSON ----------

    private fun itemToJson(i: HomeItem): JSONObject = JSONObject().apply {
        put("id", i.id)
        when (i) {
            is HomeItem.App -> { put("t", "app"); put("k", i.appKey) }
            is HomeItem.Folder -> { put("t", "folder"); put("n", i.name); put("a", JSONArray(i.apps)) }
            is HomeItem.Widget -> { put("t", "widget"); put("kind", i.kind); put("s", i.size.name); put("w", i.appWidgetId) }
        }
    }

    private fun itemFromJson(o: JSONObject): HomeItem? {
        val id = o.getLong("id"); if (id >= nextId) nextId = id + 1
        return when (o.getString("t")) {
            "app" -> HomeItem.App(id, o.getString("k"))
            "folder" -> { val a = o.getJSONArray("a"); HomeItem.Folder(id, o.getString("n"), List(a.length()) { a.getString(it) }) }
            "widget" -> HomeItem.Widget(id, o.getString("kind"), WidgetSize.valueOf(o.getString("s")), o.optInt("w", -1))
            else -> null
        }
    }

    private fun toJson(l: HomeLayout) = JSONObject().apply {
        put("pages", JSONArray(l.pages.map { p -> JSONArray(p.map { itemToJson(it) }) }))
        put("dock", JSONArray(l.dock.map { itemToJson(it) }))
    }

    private fun fromJson(o: JSONObject): HomeLayout {
        val pa = o.getJSONArray("pages")
        val pages = List(pa.length()) { i -> val a = pa.getJSONArray(i); List(a.length()) { a.getJSONObject(it) }.mapNotNull { itemFromJson(it) } }
        val da = o.getJSONArray("dock")
        val dock = List(da.length()) { da.getJSONObject(it) }.mapNotNull { itemFromJson(it) }
        return HomeLayout(pages, dock)
    }
}
