package app.cristal.ui.theme

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Typography
import app.cristal.CristalApp
import app.cristal.R
import app.cristal.data.AppRepository
import kotlinx.coroutines.delay
import java.util.Calendar

/** Police libre Inter (licence OFL) — aucune police propriétaire. */
val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)
val InterDisplay = FontFamily(
    Font(R.font.inter_display_light, FontWeight.Light),
    Font(R.font.inter_display_semibold, FontWeight.SemiBold),
)

object CristalColors {
    val Blue = Color(0xFF0A7AFF)
    val Green = Color(0xFF30C759)
    val Red = Color(0xFFFF3B30)
    val Orange = Color(0xFFFF9500)
    val Yellow = Color(0xFFFFCC00)
    val Purple = Color(0xFFAF52DE)
    val Gray = Color(0xFF8E8E93)
    val BadgeRed = Color(0xFFFF3B30)
}

data class Palette(
    val dark: Boolean,
    val label: Color,
    val secondaryLabel: Color,
    val background: Color,
    val groupedBackground: Color,
    val cell: Color,
    val separator: Color,
    val glass: Color,       // panneaux translucides (dossiers, widgets)
    val glassStrong: Color, // menus
    val fill: Color,
)

val LightPalette = Palette(false, Color(0xFF000000), Color(0x993C3C43), Color.White, Color(0xFFF2F2F7), Color.White, Color(0x4A3C3C43), Color(0xB3F2F2F7), Color(0xE6F7F7FA), Color(0x1F787880))
val DarkPalette = Palette(true, Color.White, Color(0x99EBEBF5), Color.Black, Color.Black, Color(0xFF1C1C1E), Color(0x5C545458), Color(0x99303033), Color(0xE62C2C2E), Color(0x3D767680))

val LocalPalette = staticCompositionLocalOf { LightPalette }

/** Détermine le mode sombre selon le réglage : système, automatique (19h–7h), clair, sombre. */
@Composable
fun rememberDarkMode(): Boolean {
    val prefs = CristalApp.instance.prefs
    val mode by prefs.themeMode.flow.collectAsState()
    val system = isSystemInDarkTheme()
    val tick = remember { mutableIntStateOf(0) }
    LaunchedEffect(mode) { while (mode == "auto") { delay(60_000); tick.intValue++ } }
    return when (mode) {
        "clair" -> false
        "sombre" -> true
        "auto" -> { tick.intValue; val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY); h >= 19 || h < 7 }
        else -> system
    }
}

@Composable
fun CristalTheme(content: @Composable () -> Unit) {
    val dark = rememberDarkMode()
    val palette = if (dark) DarkPalette else LightPalette
    val typo = Typography().let { t ->
        Typography(
            bodyLarge = t.bodyLarge.copy(fontFamily = Inter),
            bodyMedium = t.bodyMedium.copy(fontFamily = Inter),
            bodySmall = t.bodySmall.copy(fontFamily = Inter),
            titleLarge = t.titleLarge.copy(fontFamily = Inter, fontWeight = FontWeight.Bold),
            titleMedium = t.titleMedium.copy(fontFamily = Inter, fontWeight = FontWeight.SemiBold),
            titleSmall = t.titleSmall.copy(fontFamily = Inter),
            labelLarge = t.labelLarge.copy(fontFamily = Inter),
            labelMedium = t.labelMedium.copy(fontFamily = Inter),
            labelSmall = t.labelSmall.copy(fontFamily = Inter),
            headlineLarge = t.headlineLarge.copy(fontFamily = Inter, fontWeight = FontWeight.Bold),
            headlineMedium = t.headlineMedium.copy(fontFamily = Inter, fontWeight = FontWeight.Bold),
            displayLarge = t.displayLarge.copy(fontFamily = InterDisplay),
        )
    }
    val scheme = if (dark) darkColorScheme(primary = CristalColors.Blue, background = Color.Black, surface = Color(0xFF1C1C1E))
    else lightColorScheme(primary = CristalColors.Blue, background = Color(0xFFF2F2F7), surface = Color.White)
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(colorScheme = scheme, typography = typo, content = content)
    }
}

val TextIconLabel = TextStyle(fontFamily = Inter, fontSize = 11.5.sp, fontWeight = FontWeight.Normal)

/** Forme « squircle » (superellipse) pour icônes, widgets et dossiers. */
object SquircleShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val p = AppRepository.squirclePath(size.width)
        if (size.height != size.width) {
            val m = android.graphics.Matrix(); m.setScale(1f, size.height / size.width); p.transform(m)
        }
        return Outline.Generic(p.asComposePath())
    }
}

fun Configuration.isNight() = (uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
