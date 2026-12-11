package pl.librarium.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.librarium.reader.CbzArchive
import pl.librarium.reader.EpubArchive
import java.io.File
import java.security.MessageDigest

/**
 * Converts EPUB embedded covers, PDF first pages, and CBZ first images into local, bounded thumbnails
 * (JPEG for raw covers, lossless PNG for 16-bit pixelized covers).
 * Never fetches remote content. Coil decodes these thumbnails asynchronously on the shelf.
 */
object LocalCoverThumbnails {
    private const val PREFS_LIBRARY_VIEW = "library_view"
    const val PREF_PIXEL_COVERS = "pixel_covers_16bit"

    fun isPixelCoversEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_LIBRARY_VIEW, Context.MODE_PRIVATE)
            .getBoolean(PREF_PIXEL_COVERS, true)

    fun setPixelCoversEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_LIBRARY_VIEW, Context.MODE_PRIVATE).edit {
            putBoolean(PREF_PIXEL_COVERS, enabled)
        }
    }

    suspend fun get(context: Context, book: LocalBook, pixelized: Boolean = false): File? =
        withContext(Dispatchers.IO) {
            runCatching {
                val source = File(book.filePath)
                if (!source.isFile) return@runCatching null
                val folder = File(context.cacheDir, "librarium-cover-cache")
                if (!folder.exists() && !folder.mkdirs()) return@runCatching null
                val rawKey = book.filePath + "|" + source.length() + "|" + source.lastModified() + "|" + book.format
                val hash = MessageDigest.getInstance("SHA-256")
                    .digest(rawKey.toByteArray(Charsets.UTF_8))
                    .joinToString("") { b -> "%02x".format(b.toInt() and 0xff) }
                val target = File(folder, if (pixelized) "${hash}_px16.png" else "$hash.jpg")
                if (target.isFile && target.length() > 128) {
                    target.setLastModified(System.currentTimeMillis())
                    return@runCatching target
                }

            val bitmap: Bitmap = if (book.format == "epub") {
                val data = EpubArchive(source).use { it.coverBytes() } ?: return@runCatching null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                val sample = maxOf(1, bounds.outWidth / 500, bounds.outHeight / 750)
                BitmapFactory.decodeByteArray(
                    data, 0, data.size, BitmapFactory.Options().apply { inSampleSize = sample }
                ) ?: return@runCatching null
            } else if (book.format == "pdf") {
                ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                    PdfRenderer(fd).use { renderer ->
                        if (renderer.pageCount == 0) return@runCatching null
                        renderer.openPage(0).use { page ->
                            val scale = minOf(480f / page.width.coerceAtLeast(1),
                                750f / page.height.coerceAtLeast(1), 1.5f)
                            val output = createBitmap(
                                (page.width * scale).toInt().coerceAtLeast(1),
                                (page.height * scale).toInt().coerceAtLeast(1)
                            )
                            Canvas(output).drawColor(Color.WHITE)
                            page.render(output, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            output
                        }
                    }
                }
            } else if (book.format == "cbz") {
                CbzArchive(source).use { it.renderPage(0, 500, 750) } ?: return@runCatching null
            } else return@runCatching null

            val outputBitmap = if (pixelized) {
                PixelCoverFilter.pixelize16Bit(bitmap)
            } else {
                bitmap
            }
            try {
                val temp = File.createTempFile(hash, ".tmp", folder)
                try {
                    temp.outputStream().use { output ->
                        val format = if (pixelized) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                        val quality = if (pixelized) 100 else 86
                        check(outputBitmap.compress(format, quality, output)) {
                            if (pixelized) "Could not write PNG thumbnail" else "Could not write JPEG thumbnail"
                        }
                    }
                    if (!temp.renameTo(target)) {
                        if (!target.exists()) return@runCatching null
                    }
                } finally {
                    temp.delete()
                }
            } finally {
                if (outputBitmap !== bitmap) {
                    outputBitmap.recycle()
                }
                bitmap.recycle()
            }

            // Housekeeping, capped to 300 entries and roughly 70 MB.
            val saved = folder.listFiles { f -> f.extension == "jpg" || f.extension == "png" }
                ?.sortedByDescending { it.lastModified() }.orEmpty()
            var total = 0L
            saved.forEachIndexed { index, file ->
                total += file.length()
                if (index >= 300 || total > 70L * 1024L * 1024L) {
                    file.delete()
                    total -= file.length()
                }
            }
                target.takeIf { it.isFile }
            }.getOrNull()
        }
}
