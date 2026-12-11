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

/** Original 32x32 pixel-art mascot SVGs must parse and render offline on Android 35. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class PremiumMascotArtTest {
    @Test fun allEightMascotsRenderAsDistinctNonEmptyImages() {
        assertEquals(8, PremiumMascotArt.speciesSvg.size)
        assertEquals(8, PremiumMascotArt.speciesSvg.distinct().size)
        PremiumMascotArt.speciesSvg.forEachIndexed { index, xml ->
            assertTrue("Mascot $index must remain a local SVG", xml.startsWith("<svg"))
            assertTrue("Mascot $index must use 32x32 pixel grid", xml.contains("""viewBox="0 0 32 32""""))
            assertTrue("Mascot $index must use crispEdges", xml.contains("""shape-rendering="crispEdges""""))
            assertFalse(xml.contains("http://www.w3.org", ignoreCase = false) &&
                xml.contains("<script", ignoreCase = true))
            val svg = SVG.getFromString(xml)
            val bitmap = Bitmap.createBitmap(288, 288, Bitmap.Config.ARGB_8888)
            svg.renderToCanvas(Canvas(bitmap))
            val colored = (40 until 246 step 16).sumOf { y ->
                (40 until 246 step 16).count { x -> bitmap.getPixel(x, y) ushr 24 > 0 }
            }
            assertTrue("Mascot $index must render visible details (got $colored)", colored > 20)
        }
    }

    @Test fun pixelGridsAreExact32By32() {
        assertEquals(8, PremiumMascotArt.speciesSprites.size)
        PremiumMascotArt.speciesSprites.forEach { sprite ->
            sprite.layers.forEach { layer ->
                assertEquals("Species ${sprite.id} layer ${layer.cssClass} must have 32 rows", 32, layer.rows.size)
                layer.rows.forEachIndexed { rowIndex, row ->
                    assertEquals(
                        "Species ${sprite.id} layer ${layer.cssClass} row $rowIndex must be 32 chars",
                        32,
                        row.length
                    )
                }
            }
        }
        for (evo in 1..7) {
            val layer = PremiumMascotArt.ornamentLayer(evo)!!
            assertEquals(32, layer.rows.size)
            layer.rows.forEach { assertEquals(32, it.length) }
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
        assertTrue(html.contains("mascotZzz"))
        assertTrue(html.contains("reactPet"))
        assertTrue(html.contains("setPose"))
        assertTrue(html.contains("reduce-motion"))
        assertTrue(html.contains("""viewBox="0 0 32 32""""))
        assertTrue(html.contains("crispEdges"))
        assertTrue(html.contains("pixelated"))
        assertFalse(html.contains("<iframe", ignoreCase = true))
        assertFalse(html.contains("<script src=", ignoreCase = true))
    }

    @Test fun evolvedPetsPreserveBaseAndRenderOrnamentsOffline() {
        val basePet = ReaderPet(1, "Kot Koko", species = 0, evolution = 0)
        assertEquals(PremiumMascotArt.speciesSvg[0], PremiumMascotArt.svgForPet(basePet))

        val sameSpeciesEvolutions = (1..7).map { evo ->
            PremiumMascotArt.svgForPet(ReaderPet(1 + evo * 8, "Koko $evo", species = 0, evolution = evo))
        }
        assertEquals(7, sameSpeciesEvolutions.distinct().size)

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

    @Test fun allSixAccessoriesHaveExact32By32GridsAndRenderCleanly() {
        val expected = listOf(
            "wizard_hat",
            "scholar_glasses",
            "cozy_scarf",
            "scribe_crown",
            "floating_lantern",
            "mini_grimoire"
        )
        assertEquals(expected, PremiumMascotArt.accessoryIds)
        val basePet = ReaderPet(1, "Kot Koko", species = 0, evolution = 0)
        val evolvedPet = ReaderPet(18, "Nocny Lis Figa", species = 1, evolution = 2)
        val renderedSvgs = mutableSetOf<String>()

        for (gear in expected) {
            val layer = PremiumMascotArt.gearLayer(gear)
            assertNotNull("Gear $gear must exist", layer)
            assertEquals("mascot-gear", layer!!.cssClass)
            assertEquals(32, layer.rows.size)
            layer.rows.forEach { row -> assertEquals(32, row.length) }

            val withGear = PremiumMascotArt.svgForPet(basePet, gear)
            assertTrue("SVG for $gear must contain mascot-gear", withGear.contains("""<g class="mascot-gear">"""))
            assertNotEquals(PremiumMascotArt.speciesSvg[0], withGear)
            renderedSvgs += withGear

            val evolvedWithGear = PremiumMascotArt.svgForPet(evolvedPet, gear)
            assertTrue(evolvedWithGear.contains("mascot-ornament"))
            assertTrue(evolvedWithGear.contains("mascot-gear"))

            val svg = SVG.getFromString(withGear)
            val bitmap = Bitmap.createBitmap(288, 288, Bitmap.Config.ARGB_8888)
            svg.renderToCanvas(Canvas(bitmap))
            val colored = (10 until 276 step 16).sumOf { y ->
                (10 until 276 step 16).count { x -> bitmap.getPixel(x, y) ushr 24 > 0 }
            }
            assertTrue("Pet with $gear must render pixels", colored > 20)
        }
        assertEquals(6, renderedSvgs.size)
    }

    @Test fun runtimeHtmlSupportsAllSixGearLayersAndSetGear() {
        val context = RuntimeEnvironment.getApplication()
        val html = context.assets.open("companions/librarium_mascot_runtime.html")
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        assertTrue(html.contains("mascot-gear"))
        assertTrue(html.contains("setGear"))
        for (gear in PremiumMascotArt.accessoryIds) {
            assertTrue("Runtime HTML missing gear $gear", html.contains(gear))
        }
    }
}
