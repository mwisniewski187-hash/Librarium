package pl.librarium

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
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
    fun appUiSkinFromIdRoundTripsAndAllWorldsArePixelStyled() {
        AppUiSkin.entries.forEach { skin ->
            assertEquals(skin, AppUiSkin.fromId(skin.id))
            assertEquals(skin, AppUiSkin.fromId("  ${skin.id.uppercase()}  "))
            assertTrue("Skin $skin must be 16-bit pixel styled", skin.isPixelStyled)
        }
        assertEquals(AppUiSkin.PIXEL_GRIMOIRE, AppUiSkin.fromId(null))
        assertEquals(AppUiSkin.PIXEL_GRIMOIRE, AppUiSkin.fromId(""))
        assertEquals(AppUiSkin.PIXEL_GRIMOIRE, AppUiSkin.fromId("nonexistent_skin"))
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
    fun allThirtyFivePixelIconGridsAreExact16x16WithValidTokens() {
        val allowed = setOf('.', '1', '2')
        assertEquals(35, PixelIconKind.entries.size)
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
        assertEquals(35, grids.distinct().size)
    }

    @Test
    fun pixelBitmapTextGlyphCoverageIncludesPolishCharacters() {
        val requiredChars = ('A'..'Z').joinToString("") +
            ('0'..'9').joinToString("") +
            "ĄĆĘŁŃÓŚŹŻ" +
            "ąćęłńóśźż" +
            ".:-+/!?✦♥· "
        requiredChars.forEach { ch ->
            val glyph = pixelBitmapGlyph(ch)
            assertNotNull("Missing 5x7 glyph for '$ch'", glyph)
            assertEquals("Glyph '$ch' must have 7 rows", 7, glyph!!.size)
            glyph.forEach { row ->
                assertEquals("Glyph '$ch' row must have 5 columns", 5, row.length)
                assertTrue(row.all { it == '.' || it == '#' })
            }
        }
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
    fun pixelGrimoireAndAllWorldThemesAvoidPureWhiteAndUseZeroCornerRadius() {
        val zeroShape = RoundedCornerShape(0.dp)
        val observedWorldColors = mutableListOf<Triple<AppUiSkin, Color, Color>>()
        var lightGrimoireBg: Color? = null
        var lightGrimoireSurface: Color? = null
        var darkGrimoireBg: Color? = null
        var darkGrimoireSurface: Color? = null
        var allZeroShapes = true
        var allMonospace = true

        rule.setContent {
            Column {
                AppUiSkin.entries.forEach { skin ->
                    listOf(false, true).forEach { dark ->
                        LibrariumTheme(dark = dark, palette = 0, skin = skin) {
                            val scheme = MaterialTheme.colorScheme
                            val shapes = MaterialTheme.shapes
                            val typo = MaterialTheme.typography
                            observedWorldColors += Triple(skin, scheme.background, scheme.surface)
                            if (skin == AppUiSkin.PIXEL_GRIMOIRE && !dark) {
                                lightGrimoireBg = scheme.background
                                lightGrimoireSurface = scheme.surface
                            }
                            if (skin == AppUiSkin.PIXEL_GRIMOIRE && dark) {
                                darkGrimoireBg = scheme.background
                                darkGrimoireSurface = scheme.surface
                            }
                            if (shapes.extraSmall != zeroShape ||
                                shapes.small != zeroShape ||
                                shapes.medium != zeroShape ||
                                shapes.large != zeroShape ||
                                shapes.extraLarge != zeroShape
                            ) {
                                allZeroShapes = false
                            }
                            val families = listOf(
                                typo.displayLarge.fontFamily,
                                typo.displayMedium.fontFamily,
                                typo.displaySmall.fontFamily,
                                typo.headlineLarge.fontFamily,
                                typo.headlineMedium.fontFamily,
                                typo.headlineSmall.fontFamily,
                                typo.titleLarge.fontFamily,
                                typo.titleMedium.fontFamily,
                                typo.titleSmall.fontFamily,
                                typo.bodyLarge.fontFamily,
                                typo.bodyMedium.fontFamily,
                                typo.bodySmall.fontFamily,
                                typo.labelLarge.fontFamily,
                                typo.labelMedium.fontFamily,
                                typo.labelSmall.fontFamily
                            )
                            if (families.any { it != FontFamily.Monospace }) {
                                allMonospace = false
                            }
                        }
                    }
                }
                for (p in 1..11) {
                    LibrariumTheme(dark = false, palette = p) {
                        observedWorldColors += Triple(
                            AppUiSkin.PIXEL_GRIMOIRE,
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.surface
                        )
                    }
                }
            }
        }
        rule.waitForIdle()

        assertEquals(Color(0xFFDDC7A4), lightGrimoireBg)
        assertEquals(Color(0xFFECDDC0), lightGrimoireSurface)
        assertEquals(Color(0xFF141624), darkGrimoireBg)
        assertEquals(Color(0xFF1E2338), darkGrimoireSurface)
        assertTrue("All Material shapes must be sharp 0.dp corners", allZeroShapes)
        assertTrue("All Typography slots must use FontFamily.Monospace", allMonospace)
        observedWorldColors.forEach { (skin, bg, surface) ->
            assertNotEquals("Skin $skin background must not be pure white", Color.White, bg)
            assertNotEquals("Skin $skin surface must not be pure white", Color.White, surface)
            assertNotEquals("Skin $skin background must not be generic #F3F5F9", Color(0xFFF3F5F9), bg)
        }
    }

    @Test
    fun themePropagatesSkinAndPixelChromeWithPartyHudRendersOnTablet() {
        var observedDefaultSkin: AppUiSkin? = null
        var observedCornerZero = false
        rule.setContent {
            LibrariumTheme(dark = false) {
                observedDefaultSkin = LocalUiSkin.current
                observedCornerZero = MaterialTheme.shapes.medium == RoundedCornerShape(0.dp)
                EditorialNavigationFrame(
                    selected = 0,
                    onSelect = {},
                    partyHud = {
                        PixelRpgPartyHudBar(
                            level = ReadingRewards.progress(4500L),
                            selectedPetLevel = 1,
                            sparks = 42,
                            moodPercent = 92,
                            todayMinutes = 20,
                            dailyGoalMinutes = 30,
                            streakDays = 5,
                            onQuickPomodoro = {},
                            onQuickAmbient = {},
                            ambientActive = true
                        )
                    }
                ) {
                    Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
                        EditorialSectionHeading("01", "SKÓRKA 16-BIT", "Gildia Skrybów")
                        PixelBitmapText("ZAŻÓŁĆ GĘŚLĄ JAŹŃ ✦")
                        Spacer(Modifier.height(8.dp))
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
        assertTrue(observedCornerZero)
        rule.onNodeWithText("Biblioteka").assertExists()
        rule.onNodeWithText("Klub RPG").assertExists()
        rule.onNodeWithText("Katalogi").assertExists()
        rule.onNodeWithText("Pobrania").assertExists()
        rule.onNodeWithText("Ustawienia").assertExists()
        rule.onNodeWithText("Librarium").assertExists()
        rule.onNodeWithText("CYFROWA BIBLIOTEKA").assertExists()
        rule.onNodeWithText("LIBRARIUM • v0.48").assertExists()
        rule.onNodeWithText("EXP").assertExists()
        rule.onNodeWithText("MANA").assertExists()
        rule.onNodeWithText("42").assertExists()
        rule.onNodeWithText("ZAŻÓŁĆ GĘŚLĄ JAŹŃ ✦").assertExists()
    }

    @Test
    fun rpgControlsSliderSwitchButtonChipSearchTextFieldAndDisabledPanel() {
        var sliderVal by mutableFloatStateOf(5f)
        var switchOn by mutableStateOf(false)
        var buttonClicks = 0
        var chipSelected by mutableStateOf(false)
        var searchQuery by mutableStateOf("")
        var fieldText by mutableStateOf("")

        rule.setContent {
            LibrariumTheme(dark = false) {
                Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
                    PixelPanelSurface(enabled = false, onClick = { buttonClicks += 99 }) {
                        Text("Zablokowany", Modifier.padding(8.dp))
                    }
                    PixelRpgButton(
                        text = "Zapisz",
                        onClick = { buttonClicks++ },
                        icon = PixelIconKind.SCROLL
                    )
                    PixelRpgButton(
                        text = "Niedostępny",
                        onClick = { buttonClicks += 99 },
                        enabled = false
                    )
                    PixelRpgSwitch(
                        checked = switchOn,
                        onCheckedChange = { switchOn = it }
                    )
                    PixelRpgSlider(
                        value = sliderVal,
                        onValueChange = { sliderVal = it },
                        valueRange = 0f..10f,
                        segments = 10
                    )
                    PixelRpgChip(
                        label = "Runa",
                        selected = chipSelected,
                        onClick = { chipSelected = !chipSelected },
                        leadingIcon = PixelIconKind.SPARK
                    )
                    PixelRpgIconButton(
                        icon = PixelIconKind.BOSS_SKULL,
                        contentDescription = "Boss Gildii",
                        onClick = { buttonClicks++ }
                    )
                    PixelRpgSearchBar(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "Szukaj ksiąg"
                    )
                    PixelRpgTextField(
                        value = fieldText,
                        onValueChange = { fieldText = it },
                        label = "Nazwa półki"
                    )
                }
            }
        }
        rule.waitForIdle()

        rule.onNodeWithText("Zablokowany").assertIsNotEnabled()
        rule.onNodeWithText("Niedostępny").assertIsNotEnabled()
        rule.onNodeWithText("Zapisz").assertIsEnabled().performClick()
        assertEquals(1, buttonClicks)

        rule.onNodeWithText("WYŁ").performClick()
        rule.waitForIdle()
        assertTrue(switchOn)
        rule.onNodeWithText("WŁ").assertExists()

        rule.onNodeWithContentDescription("Zwiększ").performClick()
        rule.waitForIdle()
        assertEquals(6f, sliderVal, 0.01f)
        rule.onNodeWithContentDescription("Zmniejsz").performClick()
        rule.waitForIdle()
        assertEquals(5f, sliderVal, 0.01f)

        rule.onNodeWithText("Runa").performClick()
        assertTrue(chipSelected)

        rule.onNodeWithContentDescription("Boss Gildii").performClick()
        assertEquals(2, buttonClicks)

        rule.onNodeWithContentDescription("Szukaj ksiąg").performTextInput("Wiedźmin")
        rule.waitForIdle()
        assertEquals("Wiedźmin", searchQuery)
        rule.onNodeWithContentDescription("Wyczyść").performClick()
        rule.waitForIdle()
        assertEquals("", searchQuery)

        rule.onNodeWithContentDescription("Nazwa półki").performTextInput("Grimuary")
        rule.waitForIdle()
        assertEquals("Grimuary", fieldText)
    }

    @Test
    fun allFourRpgWorldSkinsSwitchCleanly() {
        var observedWood: AppUiSkin? = null
        var observedCrimson: AppUiSkin? = null
        var observedElven: AppUiSkin? = null
        rule.setContent {
            Column {
                LibrariumTheme(dark = false, palette = 0, skin = AppUiSkin.COZY_PIXEL_WOOD) {
                    observedWood = LocalUiSkin.current
                    PixelPanelSurface(onClick = {}) {
                        Text("Dębowa Tawerna", Modifier.padding(8.dp))
                    }
                }
                LibrariumTheme(dark = true, palette = 0, skin = AppUiSkin.RETRO_EINK_DITHER) {
                    observedCrimson = LocalUiSkin.current
                    PixelPanelSurface {
                        Text("Karmazynowy Grimuar", Modifier.padding(8.dp))
                    }
                }
                LibrariumTheme(dark = false, palette = 0, skin = AppUiSkin.CLASSIC_EDITORIAL) {
                    observedElven = LocalUiSkin.current
                    PixelPanelSurface {
                        Text("Las Elfickich Kronik", Modifier.padding(8.dp))
                    }
                }
            }
        }
        rule.waitForIdle()
        assertEquals(AppUiSkin.COZY_PIXEL_WOOD, observedWood)
        assertEquals(AppUiSkin.RETRO_EINK_DITHER, observedCrimson)
        assertEquals(AppUiSkin.CLASSIC_EDITORIAL, observedElven)
        rule.onNodeWithText("Dębowa Tawerna").assertExists()
        rule.onNodeWithText("Karmazynowy Grimuar").assertExists()
        rule.onNodeWithText("Las Elfickich Kronik").assertExists()
    }
}
