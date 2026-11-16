package pl.librarium

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PixelUiSkinTest {
    private lateinit var context: Context

    @Before
    fun resetPrefs() {
        context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun appUiSkinFromIdRoundTripsAndFallsBackToPixelGrimoire() {
        AppUiSkin.entries.forEach { skin ->
            assertEquals(skin, AppUiSkin.fromId(skin.id))
            assertEquals(skin, AppUiSkin.fromId("  ${skin.id.uppercase()}  "))
        }
        assertEquals(AppUiSkin.PIXEL_GRIMOIRE, AppUiSkin.fromId(null))
        assertEquals(AppUiSkin.PIXEL_GRIMOIRE, AppUiSkin.fromId(""))
        assertEquals(AppUiSkin.PIXEL_GRIMOIRE, AppUiSkin.fromId("nonexistent_skin"))

        assertTrue(AppUiSkin.PIXEL_GRIMOIRE.isPixelStyled)
        assertTrue(AppUiSkin.COZY_PIXEL_WOOD.isPixelStyled)
        assertTrue(AppUiSkin.RETRO_EINK_DITHER.isPixelStyled)
        assertFalse(AppUiSkin.CLASSIC_EDITORIAL.isPixelStyled)
    }

    @Test
    fun uiSkinStoreDefaultsToPixelGrimoireAndPersistsSelection() {
        assertEquals(AppUiSkin.PIXEL_GRIMOIRE, UiSkinStore.load(context))

        AppUiSkin.entries.forEach { skin ->
            UiSkinStore.save(context, skin)
            assertEquals(skin, UiSkinStore.load(context))
        }

        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .edit().putString("uiSkin", "corrupt_value").commit()
        assertEquals(AppUiSkin.PIXEL_GRIMOIRE, UiSkinStore.load(context))
    }

    @Test
    fun allSixteenPixelIconGridsAreExact16x16WithValidTokens() {
        val allowed = setOf('.', '1', '2')
        assertEquals(16, PixelIconKind.entries.size)
        val grids = PixelIconKind.entries.map { kind ->
            val grid = pixelIconGrid(kind)
            assertEquals("Icon $kind must have 16 rows", 16, grid.size)
            grid.forEachIndexed { rowIndex, row ->
                assertEquals("Icon $kind row $rowIndex must have 16 cols", 16, row.length)
                assertTrue(
                    "Icon $kind row $rowIndex has invalid token",
                    row.all { it in allowed }
                )
            }
            assertTrue("Icon $kind must draw primary pixels", grid.any { '1' in it })
            grid
        }
        assertEquals(16, grids.distinct().size)
    }

    @Test
    fun proceduralCoverGridCoversAllSixDeterministicSeedsIn16x16() {
        val allowed = setOf('.', '1', '2')
        val sampleTitles = listOf(
            "Quo Vadis",
            "Pan Tadeusz",
            "Hobbit",
            "Kamienie na szaniec",
            "Atlas rzeczy utraconych",
            "Lalka"
        )
        val buckets = sampleTitles.map { Math.floorMod(it.hashCode(), 6) }.toSet()
        assertEquals(setOf(0, 1, 2, 3, 4, 5), buckets)

        val covers = sampleTitles.map { title ->
            val first = proceduralCoverGrid(title)
            val second = proceduralCoverGrid(title)
            assertEquals(first, second)
            assertEquals(16, first.size)
            first.forEachIndexed { rowIndex, row ->
                assertEquals("Cover '$title' row $rowIndex must have 16 cols", 16, row.length)
                assertTrue(row.all { it in allowed })
            }
            assertTrue(first.any { '1' in it })
            first
        }
        assertEquals(6, covers.distinct().size)

        // Ensure negative hashCode titles and blank titles remain safe and 16x16
        listOf("", "   ", "Zażółć gęślą jaźń", "polygenelubricants").forEach { edgeTitle ->
            val grid = proceduralCoverGrid(edgeTitle)
            assertEquals(16, grid.size)
            assertTrue(grid.all { it.length == 16 && it.all { ch -> ch in allowed } })
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1100dp-h700dp-land")
class PixelUiSkinComposeTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun themePropagatesSkinAndPixelChromeRendersOnTablet() {
        var observedDefaultSkin: AppUiSkin? = null
        var observedCornerDp = -1f
        rule.setContent {
            LibrariumTheme(dark = false) {
                observedDefaultSkin = LocalUiSkin.current
                observedCornerDp = if (MaterialTheme.shapes.medium == androidx.compose.foundation.shape.RoundedCornerShape(0.dp)) {
                    0f
                } else {
                    1f
                }
                EditorialNavigationFrame(selected = 0, onSelect = {}) {
                    Column(Modifier.padding(16.dp)) {
                        EditorialSectionHeading("01", "SKÓRKA 16-BIT", "Pixel Grimoire")
                        PixelPanelSurface(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                Text("Karta testowa")
                                PixelSegmentedProgress(fraction = 0.65f, modifier = Modifier.fillMaxWidth())
                                PixelIcon16(kind = PixelIconKind.CANDLE, modifier = Modifier.size(20.dp))
                                ProceduralPixelBookCover(
                                    title = "Atlas rzeczy utraconych",
                                    format = "epub",
                                    isSeries = true,
                                    modifier = Modifier.size(width = 120.dp, height = 170.dp)
                                )
                            }
                        }
                        PixelDitherBackdrop(modifier = Modifier.fillMaxWidth().height(24.dp))
                    }
                }
            }
        }
        rule.waitForIdle()
        assertEquals(AppUiSkin.PIXEL_GRIMOIRE, observedDefaultSkin)
        assertEquals(0f, observedCornerDp, 0.001f)
        rule.onNodeWithText("Biblioteka").assertExists()
        rule.onNodeWithText("Klub RPG").assertExists()
        rule.onNodeWithText("Katalogi").assertExists()
        rule.onNodeWithText("Pobrania").assertExists()
        rule.onNodeWithText("Ustawienia").assertExists()
        rule.onNodeWithText("Librarium").assertExists()
        rule.onNodeWithText("CYFROWA BIBLIOTEKA").assertExists()
        rule.onNodeWithText("LIBRARIUM • v0.45").assertExists()
    }

    @Test
    fun cozyWoodAndRetroEinkAndClassicEditorialSwitchCleanly() {
        var observedWood: AppUiSkin? = null
        var observedEink: AppUiSkin? = null
        var observedClassic: AppUiSkin? = null
        rule.setContent {
            Column {
                LibrariumTheme(dark = false, palette = 0, skin = AppUiSkin.COZY_PIXEL_WOOD) {
                    observedWood = LocalUiSkin.current
                    PixelPanelSurface(onClick = {}) {
                        Text("Dębowa półka", Modifier.padding(8.dp))
                    }
                }
                LibrariumTheme(dark = true, palette = 0, skin = AppUiSkin.RETRO_EINK_DITHER) {
                    observedEink = LocalUiSkin.current
                    PixelPanelSurface {
                        Text("Retro E-Ink", Modifier.padding(8.dp))
                    }
                }
                LibrariumTheme(dark = false, palette = 0, skin = AppUiSkin.CLASSIC_EDITORIAL) {
                    observedClassic = LocalUiSkin.current
                    PixelPanelSurface {
                        Text("Klasyczny M3", Modifier.padding(8.dp))
                    }
                }
            }
        }
        rule.waitForIdle()
        assertEquals(AppUiSkin.COZY_PIXEL_WOOD, observedWood)
        assertEquals(AppUiSkin.RETRO_EINK_DITHER, observedEink)
        assertEquals(AppUiSkin.CLASSIC_EDITORIAL, observedClassic)
        rule.onNodeWithText("Dębowa półka").assertExists()
        rule.onNodeWithText("Retro E-Ink").assertExists()
        rule.onNodeWithText("Klasyczny M3").assertExists()
    }
}
