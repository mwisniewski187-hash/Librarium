package pl.librarium.reader

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.graphics.scale
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.StringReader
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.ZipFile
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Safe DRM-free CBZ comic/manga archive reader.
 * Rejects ZIP traversal paths and oversized decompression bombs, sorts pages naturally,
 * and decodes bounded Bitmaps for 13-inch tablet spreads and thumbnails.
 */
class CbzArchive(file: File) : Closeable {
    private val zip = ZipFile(file)
    val pages: List<String>
    val pageCount: Int get() = pages.size
    private val comicInfoEntry: String?

    init {
        try {
            if (zip.size() > 10_000) throw IOException("Archiwum CBZ zawiera zbyt wiele plików")
            val entries = zip.entries()
            var declaredTotal = 0L
            val foundImages = mutableListOf<String>()
            var foundInfo: String? = null

            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                val rawName = entry.name.removeSuffix("/")
                val normalized = EpubArchive.safeEntry(rawName)
                    ?: throw IOException("Niebezpieczna ścieżka w CBZ")
                if (normalized != rawName && !entry.isDirectory) {
                    throw IOException("Niebezpieczna ścieżka w CBZ")
                }
                if (entry.size > MAX_ENTRY_BYTES) throw IOException("Za duży element w CBZ")
                if (entry.size >= 0) {
                    declaredTotal += entry.size
                    if (declaredTotal > MAX_TOTAL_BYTES) {
                        throw IOException("Archiwum CBZ przekracza limit rozpakowania")
                    }
                }
                if (entry.isDirectory) continue
                val lower = normalized.lowercase(Locale.ROOT)
                val fileName = lower.substringAfterLast('/')
                if (lower.startsWith("__macosx/") || fileName.startsWith('.')) continue
                if (fileName == "comicinfo.xml" && foundInfo == null) {
                    foundInfo = normalized
                } else if (isSupportedImagePath(lower)) {
                    foundImages.add(normalized)
                }
            }

            if (foundImages.isEmpty()) throw IOException("Archiwum CBZ nie zawiera obrazów")
            pages = foundImages.sortedWith { a, b -> naturalCompare(a, b) }
            comicInfoEntry = foundInfo
        } catch (e: Exception) {
            zip.close()
            throw e
        }
    }

    @Synchronized
    fun metadata(): Pair<String, String> {
        val infoPath = comicInfoEntry ?: return "" to ""
        return runCatching {
            val bytes = readEntryBounded(infoPath, 2 * 1024 * 1024)
            if (String(bytes, StandardCharsets.UTF_8).contains("<!DOCTYPE", ignoreCase = true)) {
                return@runCatching "" to ""
            }
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                setExpandEntityReferences(false)
                runCatching { isXIncludeAware = false }
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
                runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
            }
            val builder = factory.newDocumentBuilder()
            builder.setEntityResolver { _, _ -> org.xml.sax.InputSource(StringReader("")) }
            val doc = builder.parse(ByteArrayInputStream(bytes))
            fun tagText(name: String): String =
                (doc.getElementsByTagName(name).item(0) as? Element)?.textContent
                    ?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
            val title = tagText("Title").ifBlank { tagText("Series") }
            val author = tagText("Writer").ifBlank { tagText("Author") }.ifBlank { tagText("Penciller") }
            title to author
        }.getOrDefault("" to "")
    }

    @Synchronized
    fun readPageBytes(index: Int): ByteArray {
        require(index in pages.indices) { "Strona CBZ poza zakresem" }
        return readEntryBounded(pages[index], MAX_ENTRY_BYTES)
    }

    fun coverBytes(): ByteArray? =
        if (pages.isEmpty()) null else runCatching { readPageBytes(0) }.getOrNull()

    @Synchronized
    fun renderPage(index: Int, maxWidth: Int, maxHeight: Int): Bitmap? {
        if (index !in pages.indices || maxWidth <= 0 || maxHeight <= 0) return null
        val bytes = runCatching { readPageBytes(index) }.getOrNull() ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val srcW = bounds.outWidth
        val srcH = bounds.outHeight
        if (srcW <= 0 || srcH <= 0) return null

        val targetW = maxWidth.coerceIn(1, PdfRenderBudget.MAX_EDGE)
        val targetH = maxHeight.coerceIn(1, PdfRenderBudget.MAX_EDGE)
        var sample = 1
        while ((srcW / sample) > targetW * 2 || (srcH / sample) > targetH * 2 ||
            ((srcW.toLong() / sample) * (srcH.toLong() / sample)) > PdfRenderBudget.MAX_PIXELS
        ) {
            sample *= 2
        }

        val decoded = BitmapFactory.decodeByteArray(
            bytes, 0, bytes.size,
            BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        ) ?: return null

        if (decoded.width <= targetW && decoded.height <= targetH) return decoded
        val scale = minOf(
            targetW.toFloat() / decoded.width.coerceAtLeast(1),
            targetH.toFloat() / decoded.height.coerceAtLeast(1)
        )
        val scaledW = (decoded.width * scale).toInt().coerceAtLeast(1)
        val scaledH = (decoded.height * scale).toInt().coerceAtLeast(1)
        val scaled = decoded.scale(scaledW, scaledH)
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    private fun readEntryBounded(path: String, limit: Long): ByteArray {
        val normalized = EpubArchive.safeEntry(path) ?: throw IOException("Zabroniona ścieżka w CBZ")
        val entry = zip.getEntry(normalized) ?: throw IOException("Brak strony w CBZ: $normalized")
        if (entry.size > limit) throw IOException("Strona CBZ przekracza limit rozmiaru")
        zip.getInputStream(entry).use { source ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            while (true) {
                val n = source.read(buf)
                if (n < 0) break
                if (out.size().toLong() + n > limit) throw IOException("Strona CBZ przekracza limit rozmiaru")
                out.write(buf, 0, n)
            }
            return out.toByteArray()
        }
    }

    @Synchronized
    override fun close() {
        zip.close()
    }

    companion object {
        private const val MAX_ENTRY_BYTES = 32L * 1024L * 1024L
        private const val MAX_TOTAL_BYTES = 500L * 1024L * 1024L
        private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif")

        fun isSupportedImagePath(path: String): Boolean {
            val ext = path.substringAfterLast('.', "").lowercase(Locale.ROOT)
            return ext in IMAGE_EXTENSIONS
        }

        /**
         * Deterministically trims uniform light/white scanner margins from a comic/manga page.
         * Returns the original bitmap untouched when the page is blank, has no trimmable borders,
         * or the resulting content box would be implausibly small.
         */
        @JvmStatic
        fun autoCropMargins(bitmap: Bitmap, whiteThreshold: Int = 242): Bitmap {
            if (bitmap.isRecycled) return bitmap
            val w = bitmap.width
            val h = bitmap.height
            if (w < 16 || h < 16) return bitmap

            val threshold = whiteThreshold.coerceIn(180, 255)
            val row = IntArray(w)
            var top = -1
            var bottom = -1
            var left = w
            var right = -1

            for (y in 0 until h) {
                bitmap.getPixels(row, 0, w, 0, y, w, 1)
                var rowLeft = -1
                var rowRight = -1
                for (x in 0 until w) {
                    if (!isLightPixel(row[x], threshold)) {
                        if (rowLeft < 0) rowLeft = x
                        rowRight = x
                    }
                }
                if (rowLeft >= 0) {
                    if (top < 0) top = y
                    bottom = y
                    if (rowLeft < left) left = rowLeft
                    if (rowRight > right) right = rowRight
                }
            }

            if (top < 0 || bottom < top || left > right) return bitmap
            val cropW = right - left + 1
            val cropH = bottom - top + 1
            if (cropW < 8 || cropH < 8 || cropW * 5 < w || cropH * 5 < h) return bitmap
            if (left == 0 && top == 0 && right == w - 1 && bottom == h - 1) return bitmap

            return Bitmap.createBitmap(bitmap, left, top, cropW, cropH)
        }

        private fun isLightPixel(argb: Int, threshold: Int): Boolean {
            val a = (argb ushr 24) and 0xFF
            if (a < 16) return true
            val r = (argb ushr 16) and 0xFF
            val g = (argb ushr 8) and 0xFF
            val b = argb and 0xFF
            return r >= threshold && g >= threshold && b >= threshold
        }

        /** Natural numeric sorting so page_2.jpg comes before page_10.jpg. */
        fun naturalCompare(a: String, b: String): Int {
            var ia = 0
            var ib = 0
            val la = a.length
            val lb = b.length
            while (ia < la && ib < lb) {
                val ca = a[ia]
                val cb = b[ib]
                if (ca in '0'..'9' && cb in '0'..'9') {
                    val startA = ia
                    val startB = ib
                    while (ia < la && a[ia] in '0'..'9') ia++
                    while (ib < lb && b[ib] in '0'..'9') ib++
                    val numA = a.substring(startA, ia).trimStart('0')
                    val numB = b.substring(startB, ib).trimStart('0')
                    if (numA.length != numB.length) return numA.length.compareTo(numB.length)
                    val cmp = numA.compareTo(numB)
                    if (cmp != 0) return cmp
                    // Shorter leading-zero count first if numerically identical
                    val rawLenCmp = (ia - startA).compareTo(ib - startB)
                    if (rawLenCmp != 0) return rawLenCmp
                } else {
                    val cmp = ca.lowercaseChar().compareTo(cb.lowercaseChar())
                    if (cmp != 0) return cmp
                    ia++
                    ib++
                }
            }
            return (la - ia).compareTo(lb - ib)
        }
    }
}

fun autoCropMargins(bitmap: Bitmap, whiteThreshold: Int = 242): Bitmap =
    CbzArchive.autoCropMargins(bitmap, whiteThreshold)
