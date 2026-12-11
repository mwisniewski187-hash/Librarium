package pl.librarium.reader

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Canvas
import android.graphics.Paint
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PdfTextToolsTest {
    @Test fun blankPageIsNotNeedlesslyCropped() {
        val bmp=Bitmap.createBitmap(500,700,Bitmap.Config.ARGB_8888)
        try {
            bmp.eraseColor(Color.WHITE)
            assertEquals(0f, PdfTextTools.suggestedCrop(bmp), .01f)
        } finally { bmp.recycle() }
    }
    @Test fun darkTextInsideWhiteMarginSuggestsConservativeCrop() {
        val bmp=Bitmap.createBitmap(500,700,Bitmap.Config.ARGB_8888)
        try {
            bmp.eraseColor(Color.WHITE)
            Canvas(bmp).drawRect(Rect(30,40,470,660),Paint().apply{color=Color.BLACK})
            val crop=PdfTextTools.suggestedCrop(bmp)
            assertTrue(crop>=0f)
            assertTrue(crop<=11f)
        } finally { bmp.recycle() }
    }
}
