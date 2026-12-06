package app.castlibre.android

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.exifinterface.media.ExifInterface
import app.castlibre.core.LazyBytesSource
import app.castlibre.core.MediaRegistry
import app.castlibre.core.MediaSource
import java.io.ByteArrayOutputStream
import java.io.FileInputStream
import java.io.InputStream

/** Fichier du téléphone (galerie, gestionnaire de fichiers…) servi à la TV, avec accès direct à n'importe quelle position. */
class ContentUriSource(
    private val context: Context,
    val uri: Uri,
    override val mimeType: String,
    override val length: Long,
) : MediaSource {
    override fun open(offset: Long): InputStream {
        val afd = context.contentResolver.openAssetFileDescriptor(uri, "r")
        if (afd != null) {
            val stream = afd.createInputStream()
            if (offset > 0) {
                val ok = runCatching { (stream as FileInputStream).channel.position(afd.startOffset + offset); true }.getOrDefault(false)
                if (!ok) skipFully(stream, offset)
            }
            return stream
        }
        val s = context.contentResolver.openInputStream(uri) ?: throw java.io.IOException("Fichier illisible")
        skipFully(s, offset)
        return s
    }

    private fun skipFully(s: InputStream, n: Long) {
        var left = n
        while (left > 0) {
            val k = s.skip(left)
            if (k <= 0) { if (s.read() < 0) break else left-- } else left -= k
        }
    }
}

data class FileInfo(val name: String, val mime: String, val size: Long)

object Sources {
    fun info(context: Context, uri: Uri, fallbackMime: String? = null): FileInfo {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "fichier"
        var size = -1L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    c.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { i -> c.getString(i)?.let { name = it } }
                    c.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 }?.let { i -> if (!c.isNull(i)) size = c.getLong(i) }
                }
            }
        }
        if (size < 0) size = runCatching { context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } }.getOrNull() ?: -1L
        var mime = context.contentResolver.getType(uri)
        if (mime == null || mime == "application/octet-stream" || mime == "*/*") {
            mime = MediaRegistry.mimeFromName(name)
                ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
                ?: fallbackMime ?: "application/octet-stream"
        }
        return FileInfo(name, mime!!, size)
    }

    fun media(context: Context, uri: Uri, info: FileInfo): MediaSource = ContentUriSource(context, uri, normalizeMime(info.mime), info.size)

    /** Les TV préfèrent certains libellés MIME. */
    fun normalizeMime(m: String): String = when (m.lowercase()) {
        "audio/x-m4a", "audio/m4a" -> "audio/mp4"
        "audio/mp3" -> "audio/mpeg"
        "video/avi" -> "video/x-msvideo"
        "audio/x-wav" -> "audio/wav"
        else -> m
    }

    /**
     * Photo recompressée en JPEG 1920 px, rotation corrigée : les TV refusent souvent les
     * photos de 12 Mpx, le HEIC ou les PNG transparents.
     */
    fun photo(context: Context, uri: Uri, maxDim: Int = 1920): MediaSource = LazyBytesSource("image/jpeg") {
        val bmp = decodeScaled(context, uri, maxDim)
        val out = ByteArrayOutputStream()
        val opaque = if (bmp.hasAlpha()) {
            Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888).also { o ->
                Canvas(o).apply { drawColor(Color.BLACK); drawBitmap(bmp, 0f, 0f, null) }
            }
        } else bmp
        opaque.compress(Bitmap.CompressFormat.JPEG, 90, out)
        if (opaque !== bmp) opaque.recycle()
        bmp.recycle()
        out.toByteArray()
    }

    fun decodeScaled(context: Context, uri: Uri, maxDim: Int): Bitmap {
        if (Build.VERSION.SDK_INT >= 28) {
            val src = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                val w = info.size.width; val h = info.size.height
                val scale = minOf(1f, maxDim.toFloat() / maxOf(w, h))
                if (scale < 1f) decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) sample *= 2
        val raw = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: throw IllegalStateException("Image illisible")
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
        }
        val scale = minOf(1f, maxDim.toFloat() / maxOf(raw.width, raw.height))
        if (scale < 1f) m.postScale(scale, scale)
        if (m.isIdentity) return raw
        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true).also { if (it !== raw) raw.recycle() }
    }
}

/** Document PDF découpé en pages-images pour la TV (diaporama). */
class PdfDocument(private val context: Context, uri: Uri) : AutoCloseable {
    private val pfd: ParcelFileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
        ?: throw IllegalStateException("PDF illisible")
    private val renderer = PdfRenderer(pfd)
    val pageCount: Int get() = renderer.pageCount

    fun page(index: Int, width: Int = 1920): MediaSource = LazyBytesSource("image/jpeg") {
        synchronized(renderer) {
            renderer.openPage(index).use { p ->
                val scale = width.toFloat() / p.width
                val w = width
                val h = (p.height * scale).toInt().coerceAtMost(4000)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                p.render(bmp, null, Matrix().apply { postScale(scale, scale) }, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                val out = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                bmp.recycle()
                out.toByteArray()
            }
        }
    }

    override fun close() {
        runCatching { renderer.close() }
        runCatching { pfd.close() }
    }
}
