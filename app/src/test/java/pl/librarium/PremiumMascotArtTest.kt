package pl.librarium

import android.graphics.Bitmap
import android.graphics.Canvas
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.caverock.androidsvg.SVG

/** Original mascot SVGs must parse and render offline on Android 35. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class PremiumMascotArtTest {
    @Test fun allEightMascotsRenderAsDistinctNonEmptyImages() {
        assertEquals(8, PremiumMascotArt.speciesSvg.size)
        assertEquals(8, PremiumMascotArt.speciesSvg.distinct().size)
        PremiumMascotArt.speciesSvg.forEachIndexed { index, xml ->
            assertTrue("Mascot $index must remain a local SVG", xml.startsWith("<svg"))
            assertFalse(xml.contains("http://www.w3.org", ignoreCase = false) &&
                xml.contains("<script", ignoreCase = true))
            val svg = SVG.getFromString(xml)
            val bitmap = Bitmap.createBitmap(288, 288, Bitmap.Config.ARGB_8888)
            svg.renderToCanvas(Canvas(bitmap))
            val colored = (40 until 246 step 16).sumOf { y ->
                (40 until 246 step 16).count { x -> bitmap.getPixel(x, y) ushr 24 > 0 }
            }
            assertTrue("Mascot $index must render visible details", colored > 20)
        }
    }

    @Test fun offlineAnimatedSvgRuntimeContainsArticulationAndNoRemoteUrls() {
        val context = RuntimeEnvironment.getApplication()
        val html = context.assets.open("companions/librarium_mascot_runtime.html")
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        assertTrue(html.contains("mascotBreath"))
        assertTrue(html.contains("mascotWing"))
        assertTrue(html.contains("mascotTail"))
        assertTrue(html.contains("mascotBlink"))
        assertTrue(html.contains("reactPet"))
        assertTrue(html.contains("setPose"))
        assertTrue(html.contains("reduce-motion"))
        assertFalse(html.contains("<iframe", ignoreCase = true))
        assertFalse(html.contains("<script src=", ignoreCase = true))
    }

    @Test fun evolvedPetsPreserveBaseAndRenderOrnamentsOffline() {
        val basePet = ReaderPet(1, "Kot Koko", species = 0, evolution = 0)
        assertEquals(PremiumMascotArt.speciesSvg[0], PremiumMascotArt.svgForPet(basePet))

        for (evolution in 1..7) {
            val evolvedPet = ReaderPet(1 + evolution * 8, "Evolved $evolution", species = evolution % 8, evolution = evolution)
            val evolvedXml = PremiumMascotArt.svgForPet(evolvedPet)
            assertNotEquals(PremiumMascotArt.speciesSvg[evolvedPet.species], evolvedXml)
            assertTrue("Evolved svg $evolution must contain mascot-ornament", evolvedXml.contains("mascot-ornament"))
            val svg = SVG.getFromString(evolvedXml)
            val bitmap = Bitmap.createBitmap(288, 288, Bitmap.Config.ARGB_8888)
            svg.renderToCanvas(Canvas(bitmap))
            val colored = (20 until 246 step 16).sumOf { y ->
                (20 until 246 step 16).count { x -> bitmap.getPixel(x, y) ushr 24 > 0 }
            }
            assertTrue("Evolved mascot $evolution must render visible details", colored > 20)
        }
    }
}
