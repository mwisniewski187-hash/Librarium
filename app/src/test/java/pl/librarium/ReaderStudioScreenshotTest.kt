package pl.librarium

import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.RoborazziOptions
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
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
