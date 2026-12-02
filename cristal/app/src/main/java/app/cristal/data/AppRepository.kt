package app.cristal.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.MediaStore
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.pow

enum class AppCategory(val label: String) {
    SOCIAL("Réseaux sociaux"),
    PRODUCTIVITE("Productivité et finance"),
    CREATIVITE("Créativité"),
    DIVERTISSEMENT("Divertissement"),
    JEUX("Jeux"),
    INFOS("Infos et lecture"),
    VOYAGES("Voyages"),
    SANTE("Santé et forme"),
    SHOPPING("Shopping et cuisine"),
    UTILITAIRES("Utilitaires"),
    AUTRES("Autres"),
}

@Immutable
data class AppInfo(
    val key: String,
    val packageName: String,
    val className: String,
    val label: String,
    val user: UserHandle,
    val category: AppCategory,
    val installTime: Long,
    val isSystem: Boolean,
) {
    val component get() = ComponentName(packageName, className)
    val sortLabel: String = Normalizer.normalize(label, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase()
}

class AppRepository(
    private val context: Context,
    private val prefs: Prefs,
    private val scope: CoroutineScope,
) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> get() = _apps
    private val infos = HashMap<String, LauncherActivityInfo>()

    /** Version incrémentée quand les icônes doivent être recalculées (pack changé, appli mise à jour). */
    private val _iconVersion = MutableStateFlow(0)
    val iconVersion: StateFlow<Int> get() = _iconVersion

    private val iconCache = object : LruCache<String, ImageBitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }
    val iconPacks = IconPacks(context)

    init {
        launcherApps.registerCallback(object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) = reload(packageName)
            override fun onPackageAdded(packageName: String, user: UserHandle) = reload(packageName)
            override fun onPackageChanged(packageName: String, user: UserHandle) = reload(packageName)
            override fun onPackagesAvailable(p: Array<out String>, user: UserHandle, replacing: Boolean) = reload(null)
            override fun onPackagesUnavailable(p: Array<out String>, user: UserHandle, replacing: Boolean) = reload(null)
        })
        reload(null)
        scope.launch { prefs.iconPack.flow.collect { clearIcons() } }
    }

    fun byKey(key: String): AppInfo? = _apps.value.firstOrNull { it.key == key }
    fun byPackage(pkg: String): AppInfo? = _apps.value.firstOrNull { it.packageName == pkg }

    private fun clearIcons() {
        iconCache.evictAll()
        _iconVersion.value++
    }

    fun reload(changedPackage: String?) {
        scope.launch {
            val list = withContext(Dispatchers.Default) { loadAll() }
            _apps.value = list
            if (changedPackage != null) {
                iconCache.snapshot().keys.filter { it.contains(changedPackage) }.forEach { iconCache.remove(it) }
                _iconVersion.value++
            }
        }
    }

    private fun loadAll(): List<AppInfo> {
        val result = ArrayList<AppInfo>()
        val newInfos = HashMap<String, LauncherActivityInfo>()
        for (user in userManager.userProfiles) {
            val serial = userManager.getSerialNumberForUser(user)
            for (lai in launcherApps.getActivityList(null, user)) {
                if (lai.componentName.packageName == context.packageName) continue
                val key = "${lai.componentName.flattenToShortString()}#$serial"
                newInfos[key] = lai
                val ai = lai.applicationInfo
                val label = lai.label?.toString()?.trim().orEmpty().ifEmpty { lai.componentName.packageName }
                result += AppInfo(
                    key = key,
                    packageName = lai.componentName.packageName,
                    className = lai.componentName.className,
                    label = label,
                    user = user,
                    category = categorize(ai, label),
                    installTime = lai.firstInstallTime,
                    isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                )
            }
        }
        synchronized(infos) { infos.clear(); infos.putAll(newInfos) }
        return result.sortedBy { it.sortLabel }
    }

    // ---------- Icônes ----------

    fun cachedIcon(key: String, sizePx: Int): ImageBitmap? = iconCache.get("$key@$sizePx")

    suspend fun icon(app: AppInfo, sizePx: Int): ImageBitmap = withContext(Dispatchers.Default) {
        val cacheKey = "${app.key}@$sizePx"
        iconCache.get(cacheKey)?.let { return@withContext it }
        val lai = synchronized(infos) { infos[app.key] }
        val pack = prefs.iconPack.value
        val packDrawable = if (pack != "cristal" && pack != "systeme") iconPacks.drawableFor(pack, app.component) else null
        val bmp = when {
            packDrawable != null -> drawPlain(packDrawable, sizePx)
            lai == null -> fallbackBitmap(app.label, sizePx)
            pack == "systeme" -> drawPlain(lai.getIcon(context.resources.displayMetrics.densityDpi) ?: return@withContext fallbackBitmap(app.label, sizePx).asImageBitmap(), sizePx)
            else -> renderSquircle(lai.getIcon(context.resources.displayMetrics.densityDpi), sizePx)
        }
        val img = bmp.asImageBitmap().also { it.prepareToDraw() }
        iconCache.put(cacheKey, img)
        img
    }

    private fun drawPlain(d: Drawable, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        d.setBounds(0, 0, size, size)
        d.draw(c)
        return bmp
    }

    private fun fallbackBitmap(label: String, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(142, 142, 147)
        c.drawPath(squirclePath(size.toFloat()), p)
        p.color = Color.WHITE
        p.textSize = size * 0.45f
        p.textAlign = Paint.Align.CENTER
        c.drawText(label.take(1).uppercase(), size / 2f, size / 2f - (p.descent() + p.ascent()) / 2, p)
        return bmp
    }

    /** Rend l'icône dans un carré aux coins continus (style « squircle »), pleine largeur si possible. */
    private fun renderSquircle(d: Drawable, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val path = squirclePath(size.toFloat())
        c.clipPath(path)
        if (d is AdaptiveIconDrawable) {
            val ext = (size * 0.25f).toInt()
            d.background?.let { it.setBounds(-ext, -ext, size + ext, size + ext); it.draw(c) }
            d.foreground?.let { it.setBounds(-ext, -ext, size + ext, size + ext); it.draw(c) }
            return bmp
        }
        // Icône « legacy » : on l'analyse pour décider comment remplir le carré.
        val probeSize = 96
        val probe = Bitmap.createBitmap(probeSize, probeSize, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, probeSize, probeSize)
        d.draw(Canvas(probe))
        fun a(x: Int, y: Int) = Color.alpha(probe.getPixel(x.coerceIn(0, probeSize - 1), y.coerceIn(0, probeSize - 1)))
        val m = probeSize / 2
        val edgesOpaque = a(4, m) > 200 && a(probeSize - 5, m) > 200 && a(m, 4) > 200 && a(m, probeSize - 5) > 200
        val cornersOpaque = a(3, 3) > 200 && a(probeSize - 4, probeSize - 4) > 200
        // Recherche de la boîte englobante opaque
        var minX = probeSize; var minY = probeSize; var maxX = 0; var maxY = 0
        for (y in 0 until probeSize step 2) for (x in 0 until probeSize step 2) {
            if (Color.alpha(probe.getPixel(x, y)) > 40) {
                if (x < minX) minX = x; if (y < minY) minY = y; if (x > maxX) maxX = x; if (y > maxY) maxY = y
            }
        }
        val bw = (maxX - minX).coerceAtLeast(1); val bh = (maxY - minY).coerceAtLeast(1)
        val shapeLike = run {
            // forme pleine (cercle, carré arrondi) : les milieux des bords de la boîte sont opaques
            val cx = (minX + maxX) / 2; val cy = (minY + maxY) / 2
            a(minX + 3, cy) > 200 && a(maxX - 3, cy) > 200 && a(cx, minY + 3) > 200 && a(cx, maxY - 3) > 200 &&
                abs(bw - bh) < probeSize / 10
        }
        when {
            cornersOpaque && edgesOpaque -> {
                d.setBounds(0, 0, size, size); d.draw(c)
            }
            shapeLike -> {
                val cx = (minX + maxX) / 2
                val bg = probe.getPixel(minX + 4, (minY + maxY) / 2).let { col -> if (Color.alpha(col) > 200) col else Color.WHITE }
                c.drawColor(bg or (0xFF shl 24))
                // agrandit la forme pour qu'elle déborde du masque
                val scale = size / (bw.toFloat() / probeSize * size) * 1.12f
                val drawSize = (size * scale).toInt()
                val offX = ((cx.toFloat() / probeSize) * drawSize - size / 2f).toInt()
                val offY = (((minY + maxY) / 2f / probeSize) * drawSize - size / 2f).toInt()
                d.setBounds(-offX, -offY, drawSize - offX, drawSize - offY); d.draw(c)
            }
            else -> {
                c.drawColor(Color.WHITE)
                val inset = (size * 0.16f).toInt()
                d.setBounds(inset, inset, size - inset, size - inset); d.draw(c)
            }
        }
        probe.recycle()
        return bmp
    }

    // ---------- Applications par défaut ----------

    fun defaultFor(intent: Intent): AppInfo? {
        val pm = context.packageManager
        val ri = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        val pkg = ri?.activityInfo?.packageName?.takeIf { it != "android" }
            ?: pm.queryIntentActivities(intent, 0).firstOrNull()?.activityInfo?.packageName
        return pkg?.let { p -> _apps.value.firstOrNull { it.packageName == p && it.user == Process.myUserHandle() } }
    }

    fun defaultDock(): List<AppInfo> {
        val list = listOfNotNull(
            defaultFor(Intent(Intent.ACTION_DIAL)),
            defaultFor(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING)),
            defaultFor(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER)),
            defaultFor(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)),
        ).distinctBy { it.key }
        return list
    }

    companion object {
        private val pathCache = HashMap<Float, Path>()

        /** Superellipse (n=5) : coins continus, plus doux qu'un simple arrondi. */
        fun squirclePath(size: Float): Path = synchronized(pathCache) {
            pathCache.getOrPut(size) {
                val p = Path()
                val r = size / 2f
                val n = 5.0
                val steps = 120
                for (i in 0..steps) {
                    val t = 2 * Math.PI * i / steps
                    val ct = Math.cos(t); val st = Math.sin(t)
                    val x = r + r * Math.signum(ct) * abs(ct).pow(2 / n)
                    val y = r + r * Math.signum(st) * abs(st).pow(2 / n)
                    if (i == 0) p.moveTo(x.toFloat(), y.toFloat()) else p.lineTo(x.toFloat(), y.toFloat())
                }
                p.close(); p
            }.let { Path(it) }
        }

        private val rules: List<Pair<AppCategory, List<String>>> = listOf(
            AppCategory.JEUX to listOf("game", "jeu", "play.games", "supercell", "king.", "rovio", "gameloft", "mojang", "epicgames", "roblox", "chess"),
            AppCategory.SOCIAL to listOf("whatsapp", "telegram", "messag", "facebook", "instagram", "snapchat", "twitter", "tiktok", "zhiliaoapp", "linkedin", "discord", "signal", "skype", "viber", "mms", "contacts", "dialer", "phone", "teams", "slack", "threads", "bereal", "mail", "gmail", "email", "outlook"),
            AppCategory.DIVERTISSEMENT to listOf("youtube", "netflix", "spotify", "deezer", "music", "musique", "video", "vidéo", "twitch", "primevideo", "disney", "canal", "molotov", "tv", "podcast", "radio", "soundcloud", "player"),
            AppCategory.CREATIVITE to listOf("camera", "photo", "gallery", "galerie", "album", "snapseed", "lightroom", "picsart", "canva", "capcut", "editor", "draw", "sketch", "vsco"),
            AppCategory.PRODUCTIVITE to listOf("bank", "banque", "boursorama", "revolut", "paypal", "lydia", "credit", "caisse", "bnp", "societegenerale", "lcl", "docs", "sheets", "office", "word", "excel", "notion", "drive", "calendar", "agenda", "calendrier", "notes", "keep", "todo", "trello", "pdf", "scanner", "files", "fichiers", "zoom", "meet", "dropbox", "wallet"),
            AppCategory.INFOS to listOf("news", "info", "actu", "lemonde", "figaro", "liberation", "ouest", "sudouest", "kindle", "book", "livre", "reader", "lecture", "rss", "medium", "wikipedia", "weather", "meteo", "météo"),
            AppCategory.VOYAGES to listOf("maps", "plans", "waze", "uber", "bolt", "sncf", "blablacar", "airbnb", "booking", "trip", "flight", "airfrance", "citymapper", "tbm", "navigation", "transit", "petal"),
            AppCategory.SANTE to listOf("health", "sante", "santé", "fit", "sport", "strava", "run", "workout", "doctolib", "ameli", "sleep", "meditation", "yoga", "gym", "tracker"),
            AppCategory.SHOPPING to listOf("amazon", "shop", "vinted", "leboncoin", "cdiscount", "fnac", "aliexpress", "shein", "temu", "ubereats", "deliveroo", "food", "recette", "marmiton", "carrefour", "lidl", "auchan", "leclerc", "store", "market"),
            AppCategory.UTILITAIRES to listOf("settings", "reglages", "réglages", "clock", "horloge", "calculator", "calculatrice", "compass", "boussole", "flashlight", "torch", "recorder", "enregistr", "systemmanager", "launcher", "keyboard", "clavier", "vpn", "authenticator", "backup", "huawei", "hihonor", "android", "google", "phonemanager", "termux"),
        )

        fun categorize(ai: ApplicationInfo, label: String): AppCategory {
            when (ai.category) {
                ApplicationInfo.CATEGORY_GAME -> return AppCategory.JEUX
                ApplicationInfo.CATEGORY_SOCIAL -> return AppCategory.SOCIAL
                ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO -> return AppCategory.DIVERTISSEMENT
                ApplicationInfo.CATEGORY_IMAGE -> return AppCategory.CREATIVITE
                ApplicationInfo.CATEGORY_NEWS -> return AppCategory.INFOS
                ApplicationInfo.CATEGORY_MAPS -> return AppCategory.VOYAGES
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> return AppCategory.PRODUCTIVITE
            }
            val hay = (ai.packageName + " " + label).lowercase()
            for ((cat, keys) in rules) if (keys.any { hay.contains(it) }) return cat
            return AppCategory.AUTRES
        }
    }
}
