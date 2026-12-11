package pl.librarium

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import pl.librarium.data.LocalBook
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1100dp-h700dp-land")
class ReadingClubTabletUiTest {
    @get:Rule val rule = createComposeRule()

    @Before fun pinDeterministicHour() { ReadingGame.fixedHourOfDayForTests = 14 }
    @After fun clearDeterministicHour() { ReadingGame.fixedHourOfDayForTests = null }
    private val demo = GameStats(
        185L, listOf(0L, 1200L, 1600L, 1800L, 1900L, 1500L, 2700L),
        9, 3, 5, 7, LocalDate.of(2026, 11, 15)
    )
    @Test fun tabletClubAndHabitatAreNativeCompose() {
        rule.setContent {
            LibrariumTheme(dark = false, palette = 3) {
                Surface { Column(Modifier.padding(20.dp)) {
                    ReadingClubPanel(demo, 2, reducedMotion = true)
                } }
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/reading_club_tablet.png",
            roborazziOptions = RoborazziOptions(captureType = RoborazziOptions.CaptureType.Screenshot()))
        rule.onNodeWithText("Otwórz pokoik, zadania i osiągnięcia").performClick()
        rule.onNodeWithText("Zadania").performClick()
        rule.onNodeWithText("Rozgrzewka").assertExists()
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-port")
class ReadingClubPhoneUiTest {
    @get:Rule val rule = createComposeRule()

    @Before fun pinDeterministicHour() { ReadingGame.fixedHourOfDayForTests = 14 }
    @After fun clearDeterministicHour() { ReadingGame.fixedHourOfDayForTests = null }
    @Test fun phoneClubShowsAchievementsAndAllowsNavigation() {
        rule.setContent {
            LibrariumTheme(dark = false, palette = 1) {
                Surface { Column(Modifier.padding(12.dp)) {
                    ReadingClubPanel(
                        stats = GameStats(65L, listOf(0L, 0L, 0L, 600L, 600L, 1300L, 1700L),
                            3, 1, 1, 3, LocalDate.of(2026, 11, 15)),
                        selectedPetLevel = 1,
                        reducedMotion = true
                    )
                } }
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/reading_club_phone.png",
            roborazziOptions = RoborazziOptions(captureType = RoborazziOptions.CaptureType.Screenshot()))
        rule.onNodeWithText("Otwórz pokoik, zadania i osiągnięcia").performClick()
        rule.onNodeWithText("Osiągnięcia").performClick()
        rule.onNodeWithText("Pierwsza iskra").assertExists()
    }

    @Test fun unlockablePalettes8To11PropagateWithoutClampingTo7() {
        var observedPalette = -1
        rule.setContent {
            LibrariumTheme(dark = false, palette = 11) {
                observedPalette = LocalUiPalette.current
                EditorialNavigationFrame(selected = 0, onSelect = {}) {
                    ContinueReadingCard(
                        book = LocalBook("id", "Lalka", "Bolesław Prus", "/tmp/lalka.epub", "epub"),
                        onClick = {},
                        wide = true
                    )
                }
            }
        }
        rule.waitForIdle()
        assertEquals(11, observedPalette)
        rule.onNodeWithText("Lalka").assertExists()
    }

    @Test fun fiveTabNavigationFrameAndReadingClubScreenRenderCleanly() {
        rule.setContent {
            LibrariumTheme(dark = false, palette = 0) {
                EditorialNavigationFrame(selected = 1, onSelect = {}) {
                    ReadingClubScreen(
                        stats = GameStats(185L, listOf(0L, 1200L, 1800L), 4, 2, 3, 5, LocalDate.of(2026, 11, 15)),
                        rewardLevel = ReadingRewards.progress(9000L),
                        selectedPetLevel = 1,
                        onChoosePet = {},
                        reducedMotion = true
                    )
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Biblioteka").assertExists()
        rule.onNodeWithText("Klub RPG").assertExists()
        rule.onNodeWithText("Katalogi").assertExists()
        rule.onNodeWithText("Pobrania").assertExists()
        rule.onNodeWithText("Ustawienia").assertExists()
        rule.onNodeWithText("KLUB RPG · BIBLIOTEKA TOWARZYSZA").assertExists()
        rule.onNodeWithText("Zadania").performClick()
        rule.onNodeWithText("Rozgrzewka").assertExists()
        rule.onNodeWithText("Sklep i pupile").performClick()
        rule.onNodeWithText("Osiągnięcia").performClick()
        rule.onNodeWithText("Pierwsza iskra").assertExists()
    }
}
