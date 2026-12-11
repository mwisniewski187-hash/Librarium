package pl.librarium

import android.content.Context
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.librarium.data.LibraryDb
import pl.librarium.data.LocalBook

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class EditorialLibraryScreenshotTest {
    @get:Rule val rule = createComposeRule()

    @Before fun pinDeterministicHour() { ReadingGame.fixedHourOfDayForTests = 14 }
    @After fun clearDeterministicHour() { ReadingGame.fixedHourOfDayForTests = null }

    private val books = listOf(
        LocalBook("e1", "Atlas rzeczy utraconych", "Anna Nowak",
            "/missing/atlas.epub", "epub", chapter = 7, lastReadAt = 1740000000000L),
        LocalBook("e2", "Miasto na końcu mapy", "Jan Kowalski",
            "/missing/miasto.epub", "epub", lastReadAt = 1739000000000L,
            series = "Cykl Północy", seriesIndex = 2.0),
        LocalBook("e3", "O naturze światła", "Maria Zielińska",
            "/missing/swiatlo.pdf", "pdf"),
        LocalBook("e4", "Listy z dalekich miejsc", "Aleksandra Król",
            "/missing/listy.epub", "epub"),
        LocalBook("e5", "Mała historia filozofii", "Piotr Michalski",
            "/missing/historia.epub", "epub")
    )

    @Test
    @Config(qualifiers = "w1100dp-h700dp-land")
    fun editorialTabletLibraryUsesActualAppUI() {
        val db = LibraryDb(RuntimeEnvironment.getApplication())
        try {
            rule.setContent {
                val rewardLevel = ReadingRewards.progress(6480L)
                LibrariumTheme(dark = false) {
                    EditorialNavigationFrame(
                        selected = 0,
                        onSelect = {},
                        partyHud = {
                            PixelRpgPartyHudBar(
                                level = rewardLevel,
                                selectedPetLevel = 1,
                                sparks = 42,
                                moodPercent = 88,
                                todayMinutes = 24,
                                dailyGoalMinutes = 30,
                                streakDays = 4
                            )
                        }
                    ) {
                        LibraryScreen(
                            books = books, db = db, todaySeconds = 1480,
                            recentDailySeconds = listOf(0L, 1200L, 1800L, 2400L, 0L, 1900L, 700L),
                            dailyGoalMinutes = 30,
                            rewardLevel = rewardLevel,
                            showCompanion = true,
                            reducedMotion = true,
                            onOpen = {}, onImport = {},
                            remove = {}, onMetadataUpdated = {}
                        )
                    }
                }
            }
            rule.onNodeWithText("Moja biblioteka.").assertExists()
            rule.onNodeWithText("TERAZ CZYTASZ").assertExists()
            rule.onNodeWithText("Wyświetlane: 5 z 5").assertExists()
            rule.waitForIdle()
            rule.onRoot().captureRoboImage(
                "build/outputs/roborazzi/editorial_library_tablet.png",
                roborazziOptions = RoborazziOptions(
                    captureType = RoborazziOptions.CaptureType.Screenshot()
                )
            )
        } finally { db.close() }
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-port")
    fun editorialPhoneLibraryHasBottomNavigation() {
        val db = LibraryDb(RuntimeEnvironment.getApplication())
        try {
            rule.setContent {
                LibrariumTheme(dark = false) {
                    EditorialNavigationFrame(
                        selected = 0,
                        onSelect = {},
                        partyHud = {
                            PixelRpgPartyHudBar(
                                level = ReadingRewards.progress(2400L),
                                selectedPetLevel = 1,
                                sparks = 18,
                                moodPercent = 76,
                                todayMinutes = 9,
                                dailyGoalMinutes = 30,
                                streakDays = 2
                            )
                        }
                    ) {
                        LibraryScreen(
                            books = books, db = db, todaySeconds = 540,
                            recentDailySeconds = listOf(0L, 1200L, 1800L, 2400L, 0L, 1900L, 700L),
                            dailyGoalMinutes = 30, reducedMotion = true,
                            onOpen = {}, onImport = {},
                            remove = {}, onMetadataUpdated = {}
                        )
                    }
                }
            }
            rule.onNodeWithText("Moja biblioteka.").assertExists()
            rule.onNodeWithText("TERAZ CZYTASZ").assertExists()
            rule.onNodeWithText("Wyświetlane: 5 z 5").assertExists()
            rule.waitForIdle()
            rule.onRoot().captureRoboImage(
                "build/outputs/roborazzi/editorial_library_phone.png",
                roborazziOptions = RoborazziOptions(
                    captureType = RoborazziOptions.CaptureType.Screenshot()
                )
            )
        } finally { db.close() }
    }
    @Test
    @Config(qualifiers = "w1100dp-h700dp-land")
    fun amethystPaletteOnTablet() {
        val db = LibraryDb(RuntimeEnvironment.getApplication())
        try {
            rule.setContent {
                LibrariumTheme(dark = false, palette = 1) {
                    EditorialNavigationFrame(selected = 0, onSelect = {}) {
                        LibraryScreen(
                            books = books, db = db, todaySeconds = 1480,
                            recentDailySeconds = listOf(0L, 1200L, 1800L, 2400L, 0L, 1900L, 700L),
                            dailyGoalMinutes = 30, reducedMotion = true,
                            onOpen = {}, onImport = {},
                            remove = {}, onMetadataUpdated = {}
                        )
                    }
                }
            }
            rule.onNodeWithText("Moja biblioteka.").assertExists()
            rule.waitForIdle()
            rule.onRoot().captureRoboImage(
                "build/outputs/roborazzi/library_amethyst_tablet.png",
                roborazziOptions = RoborazziOptions(
                    captureType = RoborazziOptions.CaptureType.Screenshot()
                )
            )
        } finally { db.close() }
    }

    @Test
    @Config(qualifiers = "w1100dp-h700dp-land")
    fun warmStonePaletteOnTablet() {
        val db = LibraryDb(RuntimeEnvironment.getApplication())
        try {
            rule.setContent {
                LibrariumTheme(dark = false, palette = 2) {
                    EditorialNavigationFrame(selected = 0, onSelect = {}) {
                        LibraryScreen(
                            books = books, db = db, todaySeconds = 1480,
                            recentDailySeconds = listOf(0L, 1200L, 1800L, 2400L, 0L, 1900L, 700L),
                            dailyGoalMinutes = 30, reducedMotion = true,
                            onOpen = {}, onImport = {},
                            remove = {}, onMetadataUpdated = {}
                        )
                    }
                }
            }
            rule.onNodeWithText("Moja biblioteka.").assertExists()
            rule.waitForIdle()
            rule.onRoot().captureRoboImage(
                "build/outputs/roborazzi/library_sand_tablet.png",
                roborazziOptions = RoborazziOptions(
                    captureType = RoborazziOptions.CaptureType.Screenshot()
                )
            )
        } finally { db.close() }
    }

    @Test
    @Config(qualifiers = "w1100dp-h700dp-land")
    fun shelfDisplayModesSwitchBetweenLedgeSpinesAndListAndPersist() {
        val ctx = RuntimeEnvironment.getApplication()
        val prefs = ctx.getSharedPreferences("library_view", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val db = LibraryDb(ctx)
        try {
            rule.setContent {
                LibrariumTheme(dark = false) {
                    EditorialNavigationFrame(selected = 0, onSelect = {}) {
                        LibraryScreen(
                            books = books, db = db, todaySeconds = 1480,
                            recentDailySeconds = listOf(0L, 1200L, 1800L, 2400L, 0L, 1900L, 700L),
                            dailyGoalMinutes = 30,
                            rewardLevel = ReadingRewards.progress(5400L),
                            showCompanion = true,
                            reducedMotion = true,
                            onOpen = {}, onImport = {},
                            remove = {}, onMetadataUpdated = {}
                        )
                    }
                }
            }
            rule.onNodeWithContentDescription(ShelfDisplayMode.PIXEL_SPINES.label).performScrollTo().performClick()
            rule.waitForIdle()
            assertEquals("spines", prefs.getString("shelfMode", ""))
            rule.onNode(hasScrollToIndexAction()).performScrollToIndex(1)
            rule.waitForIdle()
            rule.onNodeWithText("#2").assertExists()

            rule.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
            rule.waitForIdle()
            rule.onNodeWithContentDescription(ShelfDisplayMode.GRIMOIRE_LIST.label).performScrollTo().performClick()
            rule.waitForIdle()
            assertEquals("list", prefs.getString("shelfMode", ""))

            rule.onNodeWithContentDescription(ShelfDisplayMode.BOOKSHELF_LEDGE.label).performScrollTo().performClick()
            rule.waitForIdle()
            assertEquals("ledge", prefs.getString("shelfMode", ""))
        } finally {
            prefs.edit().clear().commit()
            db.close()
        }
    }

}
