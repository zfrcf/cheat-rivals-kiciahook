package app.cristal.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import app.cristal.CristalApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class Blob(val color: Color, val x: Float, val y: Float, val r: Float)
data class WallVariant(val top: Color, val bottom: Color, val blobs: List<Blob>)
data class WallPreset(val id: String, val name: String, val light: WallVariant, val dark: WallVariant)

/** Fonds d'écran originaux (dégradés abstraits), chacun avec une variante claire et sombre. */
object Wallpapers {
    val presets = listOf(
        WallPreset("aurore", "Aurore",
            WallVariant(Color(0xFFFFD6C9), Color(0xFFB9A6FF), listOf(Blob(Color(0xFFFF8A65), 0.15f, 0.2f, 0.75f), Blob(Color(0xFFFF5FA2), 0.9f, 0.45f, 0.7f), Blob(Color(0xFF7C6CFF), 0.3f, 0.9f, 0.8f))),
            WallVariant(Color(0xFF1B0F2E), Color(0xFF050512), listOf(Blob(Color(0xFF8A2F6B), 0.15f, 0.2f, 0.75f), Blob(Color(0xFF5B2BB5), 0.9f, 0.5f, 0.7f), Blob(Color(0xFF2A1F7A), 0.3f, 0.9f, 0.8f)))),
        WallPreset("lagon", "Lagon",
            WallVariant(Color(0xFFBDF3EE), Color(0xFF6FB6FF), listOf(Blob(Color(0xFF2ED3B7), 0.1f, 0.3f, 0.7f), Blob(Color(0xFF3A8DFF), 0.85f, 0.2f, 0.6f), Blob(Color(0xFF00C2FF), 0.6f, 0.85f, 0.8f))),
            WallVariant(Color(0xFF02161C), Color(0xFF020814), listOf(Blob(Color(0xFF0C6B66), 0.1f, 0.3f, 0.7f), Blob(Color(0xFF173E9E), 0.85f, 0.2f, 0.6f), Blob(Color(0xFF0B5378), 0.6f, 0.85f, 0.8f)))),
        WallPreset("sable", "Sable",
            WallVariant(Color(0xFFFFF1DC), Color(0xFFFFC796), listOf(Blob(Color(0xFFFFB067), 0.2f, 0.25f, 0.7f), Blob(Color(0xFFFF7E5F), 0.9f, 0.7f, 0.7f), Blob(Color(0xFFFFE0A3), 0.4f, 0.6f, 0.6f))),
            WallVariant(Color(0xFF1E1208), Color(0xFF0B0704), listOf(Blob(Color(0xFF7A4114), 0.2f, 0.25f, 0.7f), Blob(Color(0xFF7A2E1E), 0.9f, 0.7f, 0.7f), Blob(Color(0xFF4A3410), 0.4f, 0.6f, 0.6f)))),
        WallPreset("nebuleuse", "Nébuleuse",
            WallVariant(Color(0xFFD8D4FF), Color(0xFF9FB4FF), listOf(Blob(Color(0xFF8E7CFF), 0.8f, 0.15f, 0.7f), Blob(Color(0xFFE38BFF), 0.15f, 0.55f, 0.7f), Blob(Color(0xFF5D8BFF), 0.7f, 0.9f, 0.7f))),
            WallVariant(Color(0xFF0C0A24), Color(0xFF02020A), listOf(Blob(Color(0xFF3A2C9E), 0.8f, 0.15f, 0.7f), Blob(Color(0xFF6E2384), 0.15f, 0.55f, 0.7f), Blob(Color(0xFF1C3C8F), 0.7f, 0.9f, 0.7f)))),
        WallPreset("prairie", "Prairie",
            WallVariant(Color(0xFFE6F8C8), Color(0xFF9DE3B0), listOf(Blob(Color(0xFFB8E86B), 0.2f, 0.2f, 0.7f), Blob(Color(0xFF4CD08A), 0.85f, 0.55f, 0.7f), Blob(Color(0xFFFFE07A), 0.3f, 0.85f, 0.6f))),
            WallVariant(Color(0xFF07160C), Color(0xFF020804), listOf(Blob(Color(0xFF2F5E1A), 0.2f, 0.2f, 0.7f), Blob(Color(0xFF0F5A36), 0.85f, 0.55f, 0.7f), Blob(Color(0xFF4F4A14), 0.3f, 0.85f, 0.6f)))),
        WallPreset("graphite", "Graphite",
            WallVariant(Color(0xFFF0F0F3), Color(0xFFC9CBD3), listOf(Blob(Color(0xFFDADDE6), 0.2f, 0.3f, 0.7f), Blob(Color(0xFFB3B8C6), 0.85f, 0.7f, 0.7f))),
            WallVariant(Color(0xFF16161A), Color(0xFF050506), listOf(Blob(Color(0xFF2B2C33), 0.2f, 0.3f, 0.7f), Blob(Color(0xFF1E2028), 0.85f, 0.7f, 0.7f)))),
    )

    fun preset(id: String) = presets.firstOrNull { it.id == id } ?: presets[0]
    fun imageFile(context: Context) = File(context.filesDir, "fond_ecran.jpg")

    /** Copie l'image choisie par l'utilisateur dans le stockage de l'app (taille raisonnable). */
    fun importImage(context: Context, uri: Uri): Boolean = runCatching {
        val dm = context.resources.displayMetrics
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        var sample = 1
        while (opts.outWidth / (sample * 2) >= dm.widthPixels && opts.outHeight / (sample * 2) >= dm.heightPixels) sample *= 2
        val bmp = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return false
        imageFile(context).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        true
    }.getOrDefault(false)

    /** Rendu bitmap d'un préréglage (pour l'appliquer aussi comme fond d'écran Android). */
    fun renderBitmap(preset: WallPreset, dark: Boolean, w: Int, h: Int): Bitmap {
        val v = if (dark) preset.dark else preset.light
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), v.top.toArgb(), v.bottom.toArgb(), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        for (b in v.blobs) {
            val r = b.r * w * 1.2f
            p.shader = RadialGradient(b.x * w, b.y * h, r, b.color.toArgb(), b.color.copy(alpha = 0f).toArgb(), Shader.TileMode.CLAMP)
            c.drawCircle(b.x * w, b.y * h, r, p)
        }
        return bmp
    }
}

@Composable
fun WallpaperBackground(modifier: Modifier = Modifier, dim: Float = 0f) {
    val prefs = CristalApp.instance.prefs
    val id by prefs.wallpaper.flow.collectAsState()
    val dark = LocalPalette.current.dark
    Box(modifier.fillMaxSize()) {
        if (id == "image") {
            val ctx = LocalContext.current
            var img by remember { mutableStateOf<ImageBitmap?>(null) }
            LaunchedEffect(id) {
                img = withContext(Dispatchers.IO) {
                    runCatching { BitmapFactory.decodeFile(Wallpapers.imageFile(ctx).absolutePath)?.asImageBitmap() }.getOrNull()
                }
            }
            img?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                ?: PresetCanvas(Wallpapers.presets[0], dark)
            if (dark) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
        } else {
            PresetCanvas(Wallpapers.preset(id), dark)
        }
        if (dim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
    }
}


@Composable
fun PresetCanvas(preset: WallPreset, dark: Boolean, modifier: Modifier = Modifier.fillMaxSize()) {
    val v = if (dark) preset.dark else preset.light
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(listOf(v.top, v.bottom)))
        for (b in v.blobs) {
            val r = b.r * size.width * 1.2f
            val c = Offset(b.x * size.width, b.y * size.height)
            drawCircle(Brush.radialGradient(listOf(b.color, b.color.copy(alpha = 0f)), c, r), r, c)
        }
    }
}
