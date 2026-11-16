package pl.librarium

import android.content.Context
import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.RoborazziOptions
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Real native Compose screenshots, not HTML prototype screenshots.
 * Device dimensions are modeled with Robolectric qualifiers (no emulator required).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1100dp-h700dp-land")
class ReaderStudioScreenshotTest {
    @get:Rule val rule = createComposeRule()

    @Test fun tabletReadingSettings() {
        rule.setContent {
            LibrariumTheme(dark = false) {
                Surface {
                    SettingsStudio(
                        zDomain = "", onZDomain = {},
                        darkMode = false, onDarkMode = {},
                        readingSeconds = 3600L,
                        dailySeconds = listOf(1800L, 0L, 900L, 600L, 0L, 1200L, 2700L),
                        onImport = {}
                    )
                }
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/reader_studio_tablet.png", roborazziOptions = RoborazziOptions(captureType = RoborazziOptions.CaptureType.Screenshot()))
        rule.onNodeWithText("Wygląd").performClick()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/paper_themes_tablet.png", roborazziOptions = RoborazziOptions(captureType = RoborazziOptions.CaptureType.Screenshot()))
        rule.onNodeWithText("Litery").performScrollTo()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/custom_paper_tablet.png",
            roborazziOptions = RoborazziOptions(captureType = RoborazziOptions.CaptureType.Screenshot()))
        rule.onNodeWithText("Litery").performClick()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/color_picker_dialog.png",
            roborazziOptions = RoborazziOptions(captureType = RoborazziOptions.CaptureType.Screenshot()))
    }

    @Test fun tabletDarkTheme() {
        rule.setContent {
            LibrariumTheme(dark = true) {
                Surface {
                    SettingsStudio(
                        zDomain = "", onZDomain = {},
                        darkMode = true, onDarkMode = {},
                        readingSeconds = 5400L,
                        dailySeconds = listOf(600L, 1200L, 0L, 400L, 1800L, 700L, 2100L),
                        onImport = {}
                    )
                }
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/reader_studio_night.png",
            roborazziOptions = RoborazziOptions(captureType = RoborazziOptions.CaptureType.Screenshot()))
    }

    @Test fun uiSkinSelectorAndReaderMoodControlsPersist() {
        val ctx = RuntimeEnvironment.getApplication()
        val prefs = ctx.getSharedPreferences("reader_settings", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        var chosenSkin = AppUiSkin.PIXEL_GRIMOIRE
        try {
            rule.setContent {
                LibrariumTheme(dark = false, skin = chosenSkin) {
                    Surface {
                        SettingsStudio(
                            zDomain = "", onZDomain = {},
                            darkMode = false, onDarkMode = {},
                            uiSkin = chosenSkin,
                            onUiSkin = { chosenSkin = it },
                            readingSeconds = 3600L,
                            dailySeconds = List(7) { 600L },
                            onImport = {}
                        )
                    }
                }
            }
            rule.onNodeWithText("Librarium 0.45 · Pixel Grimoire").performScrollTo()
            rule.waitForIdle()
            rule.onNodeWithText("Ornamenty Grimuaru").performScrollTo().performClick()
            rule.onNodeWithText("Deszcz o szybę").performScrollTo().performClick()
            rule.waitForIdle()
            assertEquals(1, prefs.getInt("pageFrameMode", 0))
            assertEquals("rain", prefs.getString("ambient_preset", ""))

            rule.onNodeWithText("Wygląd").performScrollTo().performClick()
            rule.waitForIdle()
            rule.onNodeWithText("Skórka interfejsu (UI Skin)").assertExists()
            rule.onNodeWithText("Drewniana Biblioteczka").performScrollTo().performClick()
            rule.waitForIdle()
            assertEquals(AppUiSkin.COZY_PIXEL_WOOD, chosenSkin)
        } finally {
            prefs.edit().clear().commit()
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h780dp")
class ReaderStudioPhoneScreenshotTest {
    @get:Rule val rule = createComposeRule()

    @Test fun phoneReadingSettings() {
        rule.setContent {
            LibrariumTheme(dark = false) {
                Surface {
                    SettingsStudio(
                        zDomain = "", onZDomain = {},
                        darkMode = false, onDarkMode = {},
                        readingSeconds = 0L,
                        dailySeconds = List(7) { 0L },
                        onImport = {}
                    )
                }
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/reader_studio_phone.png", roborazziOptions = RoborazziOptions(captureType = RoborazziOptions.CaptureType.Screenshot()))
    }
}
