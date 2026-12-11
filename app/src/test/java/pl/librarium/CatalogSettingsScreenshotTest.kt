package pl.librarium

import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1100dp-h700dp-land")
class CatalogSettingsScreenshotTest {
    @get:Rule val rule = createComposeRule()
    @Test fun tabletSettingsLibrarySourceCatalogs() {
        rule.setContent {
            LibrariumTheme(dark = false) {
                Surface {
                    SettingsStudio(
                        zDomain = "", onZDomain = {},
                        darkMode = false, onDarkMode = {},
                        readingSeconds = 0, dailySeconds = List(7) { 0L },
                        onImport = {}
                    )
                }
            }
        }
        rule.onNodeWithText("Biblioteka").performClick()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage(
            "build/outputs/roborazzi/librarium_sources_and_webdav_tablet.png",
            roborazziOptions = RoborazziOptions(captureType = RoborazziOptions.CaptureType.Screenshot())
        )
    }
}
