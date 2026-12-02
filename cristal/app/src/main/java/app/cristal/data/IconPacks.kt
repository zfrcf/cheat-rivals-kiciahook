package app.cristal.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/** Prise en charge des packs d'icônes tiers au format courant (appfilter.xml, compatibles Nova/ADW). */
class IconPacks(private val context: Context) {
    data class Pack(val packageName: String, val label: String)

    private val maps = HashMap<String, Map<String, String>>()

    fun installed(): List<Pack> {
        val pm = context.packageManager
        val actions = listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME", "com.gau.go.launcherex.theme", "com.teslacoilsw.launcher.THEME")
        return actions.flatMap { a -> pm.queryIntentActivities(Intent(a), PackageManager.GET_META_DATA) }
            .map { it.activityInfo.packageName }
            .distinct()
            .map { Pack(it, runCatching { pm.getApplicationLabel(pm.getApplicationInfo(it, 0)).toString() }.getOrDefault(it)) }
            .sortedBy { it.label.lowercase() }
    }

    fun drawableFor(pack: String, component: ComponentName): Drawable? = runCatching {
        val res = context.packageManager.getResourcesForApplication(pack)
        val map = synchronized(maps) { maps.getOrPut(pack) { parse(pack, res) } }
        val name = map["ComponentInfo{${component.packageName}/${component.className}}"] ?: return null
        val id = res.getIdentifier(name, "drawable", pack)
        if (id == 0) null else res.getDrawable(id, null)
    }.getOrNull()

    private fun parse(pack: String, res: Resources): Map<String, String> {
        val out = HashMap<String, String>()
        val parser: XmlPullParser = run {
            val id = res.getIdentifier("appfilter", "xml", pack)
            if (id != 0) res.getXml(id) else {
                val f = XmlPullParserFactory.newInstance().newPullParser()
                f.setInput(res.assets.open("appfilter.xml"), "utf-8"); f
            }
        }
        var ev = parser.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG && parser.name == "item") {
                val comp = parser.getAttributeValue(null, "component")
                val draw = parser.getAttributeValue(null, "drawable")
                if (comp != null && draw != null) out[comp] = draw
            }
            ev = parser.next()
        }
        return out
    }
}
