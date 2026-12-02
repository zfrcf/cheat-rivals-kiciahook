package app.cristal.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cristal.CristalApp
import app.cristal.data.AppInfo
import app.cristal.ui.theme.Inter
import app.cristal.ui.theme.LocalPalette
import app.cristal.ui.theme.SquircleShape

/** Filtre de couleur pour les styles d'icônes « sombre » et « teinté » (inspirés du rendu iOS 18). */
@Composable
fun rememberIconFilter(): ColorFilter? {
    val prefs = CristalApp.instance.prefs
    val style by prefs.iconStyle.flow.collectAsState()
    val tint by prefs.tintColor.flow.collectAsState()
    val dark = LocalPalette.current.dark
    return remember(style, tint, dark) {
        when (if (style == "auto") (if (dark) "sombre" else "clair") else style) {
            "sombre" -> ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
                0.78f, 0f, 0f, 0f, -12f,
                0f, 0.78f, 0f, 0f, -12f,
                0f, 0f, 0.78f, 0f, -12f,
                0f, 0f, 0f, 1f, 0f)))
            "teinte" -> {
                val r = ((tint shr 16) and 0xFF) / 255f; val g = ((tint shr 8) and 0xFF) / 255f; val b = (tint and 0xFF) / 255f
                val m = ColorMatrix().apply { setToSaturation(0f) }
                val t = ColorMatrix(floatArrayOf(r * 1.1f, 0f, 0f, 0f, 0f, 0f, g * 1.1f, 0f, 0f, 0f, 0f, 0f, b * 1.1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f))
                m.timesAssign(t); ColorFilter.colorMatrix(m)
            }
            else -> null
        }
    }
}

@Composable
fun rememberAppIcon(app: AppInfo?, size: Dp): ImageBitmap? {
    val repo = CristalApp.instance.apps
    val px = with(LocalDensity.current) { size.roundToPx() }
    val version by repo.iconVersion.collectAsState()
    val icon by produceState(app?.let { repo.cachedIcon(it.key, px) }, app?.key, px, version) {
        if (app != null) value = repo.icon(app, px)
    }
    return icon
}

@Composable
fun IconImage(app: AppInfo?, size: Dp, filter: ColorFilter?, modifier: Modifier = Modifier) {
    val img = rememberAppIcon(app, size)
    val p = LocalPalette.current
    Box(modifier.size(size)) {
        if (img != null) Image(img, app?.label, Modifier.size(size), colorFilter = filter)
        else Box(Modifier.size(size).clip(SquircleShape).background(p.fill))
    }
}

val LabelStyle = TextStyle(
    fontFamily = Inter, fontSize = 11.5.sp, fontWeight = FontWeight.Normal, color = Color.White,
    textAlign = TextAlign.Center, shadow = Shadow(Color(0x66000000), blurRadius = 4f),
)

/** Animation « jiggle » : oscillation légère et décalée selon l'élément. */
@Composable
private fun JiggleModifierHolder(seed: Long): Modifier {
    val t = rememberInfiniteTransition(label = "jiggle")
    val dur = 260 + (seed % 5).toInt() * 14
    val a by t.animateFloat(-1.6f, 1.6f, infiniteRepeatable(tween(dur, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "rot")
    return Modifier.graphicsLayer { rotationZ = if (seed % 2 == 0L) a else -a }
}

@Composable
fun Modifier.jiggleIf(enabled: Boolean, seed: Long): Modifier = if (enabled) this.then(JiggleModifierHolder(seed)) else this

@Composable
fun Badge(count: Int, modifier: Modifier = Modifier) {
    Box(
        modifier.height(22.dp).widthIn(min = 22.dp).clip(CircleShape).background(Color(0xFFFF3B30)).padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (count > 99) "99+" else "$count", color = Color.White, fontSize = 13.sp, fontFamily = Inter, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun MinusButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(
        modifier.size(22.dp).clip(CircleShape)
            .background(if (p.dark) Color(0xFF48484A) else Color(0xFFE5E5EA))
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(width = 10.dp, height = 2.dp).background(p.label))
    }
}

/** Icône de dossier : carré translucide contenant jusqu'à 9 mini-icônes. */
@Composable
fun FolderIcon(appKeys: List<String>, size: Dp, filter: ColorFilter?, highlighted: Boolean = false) {
    val repo = CristalApp.instance.apps
    val p = LocalPalette.current
    val scale by animateFloatAsState(if (highlighted) 1.12f else 1f, label = "folderScale")
    Box(
        Modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale }.clip(SquircleShape)
            .background(if (p.dark) Color(0x66555560) else Color(0x80FFFFFF)),
        contentAlignment = Alignment.Center,
    ) {
        val mini = size * 0.23f
        val gap = size * 0.055f
        Column {
            for (r in 0 until 3) {
                Row {
                    for (c in 0 until 3) {
                        val k = appKeys.getOrNull(r * 3 + c)
                        if (k != null) IconImage(repo.byKey(k), mini, filter) else Spacer(Modifier.size(mini))
                        if (c < 2) Spacer(Modifier.width(gap))
                    }
                }
                if (r < 2) Spacer(Modifier.height(gap))
            }
        }
    }
}
