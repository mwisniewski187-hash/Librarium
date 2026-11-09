package pl.librarium.reader

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.min

/** Render only the requested page into memory. No PDF or OCR data leaves the device. */
object PdfTextTools {
    fun render(file: File, page: Int, maxWidth: Int = 1800): Bitmap {
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { renderer ->
                require(page in 0 until renderer.pageCount) { "Strona poza dokumentem" }
                renderer.openPage(page).use { p ->
                    val scale = min(3f, maxWidth.toFloat() / p.width).coerceAtLeast(.2f)
                    val image = Bitmap.createBitmap(
                        (p.width * scale).toInt().coerceAtLeast(1),
                        (p.height * scale).toInt().coerceAtLeast(1),
                        Bitmap.Config.ARGB_8888
                    )
                    Canvas(image).drawColor(Color.WHITE)
                    p.render(image, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    image
                }
            }
        }
    }

    /** Symmetric trim, deliberately conservative to protect footnotes and edge illustrations. */
    fun suggestedCrop(bitmap: Bitmap): Float {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 100 || h < 100) return 0f
        val xStep = (w / 160).coerceAtLeast(1)
        val yStep = (h / 160).coerceAtLeast(1)
        fun darkAt(x: Int, y: Int): Boolean {
            val p = bitmap.getPixel(x, y)
            val red = Color.red(p); val green = Color.green(p); val blue = Color.blue(p)
            return red < 225 || green < 225 || blue < 225
        }
        fun activeColumn(x: Int): Boolean {
            var dark = 0
            var count = 0
            for (y in h / 40 until h - h / 40 step yStep) {
                if (darkAt(x, y)) dark++
                count++
            }
            return dark >= (count / 60).coerceAtLeast(2)
        }
        fun activeRow(y: Int): Boolean {
            var dark = 0
            var count = 0
            for (x in w / 40 until w - w / 40 step xStep) {
                if (darkAt(x, y)) dark++
                count++
            }
            return dark >= (count / 65).coerceAtLeast(2)
        }
        val maxX = (w * .12f).toInt()
        val maxY = (h * .12f).toInt()
        val left = (0..maxX step xStep).firstOrNull(::activeColumn) ?: 0
        val right = (0..maxX step xStep).firstOrNull { activeColumn(w - 1 - it) } ?: 0
        val top = (0..maxY step yStep).firstOrNull(::activeRow) ?: 0
        val bottom = (0..maxY step yStep).firstOrNull { activeRow(h - 1 - it) } ?: 0
        return (min(min(left.toFloat() / w, right.toFloat() / w),
            min(top.toFloat() / h, bottom.toFloat() / h)) * 100f - .5f)
            .coerceIn(0f, 11f)
    }

    suspend fun recognizeLatinPage(file: File, page: Int): String {
        val bitmap = withContext(Dispatchers.IO) { render(file, page) }
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            suspendCancellableCoroutine { cont ->
                val task = recognizer.process(InputImage.fromBitmap(bitmap, 0))
                task.addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result.text)
                }.addOnFailureListener { error ->
                    if (cont.isActive) cont.resumeWithException(error)
                }
            }
        } finally {
            recognizer.close()
            bitmap.recycle()
        }
    }
}
