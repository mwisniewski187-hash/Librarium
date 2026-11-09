package pl.librarium

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
class SourceAccountPanelsScreenshotTest {
    @get:Rule val rule = createComposeRule()

    @Test fun tabletSourceSessionsAndMemberDownloads() {
        rule.setContent {
            LibrariumTheme(dark = false) {
                Surface {
                    Row(Modifier.fillMaxSize().padding(24.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("Z-Library · EAPI", fontSize = 20.sp)
                            Spacer(Modifier.height(16.dp))
                            ZLibraryAccountPanel(false, false, {}, { _, _ -> },
                                { _, _ -> }, {})
                        }
                        VerticalDivider()
                        Column(Modifier.weight(1f)) {
                            Text("Anna’s Archive · API członkowskie", fontSize = 20.sp)
                            Spacer(Modifier.height(16.dp))
                            AnnaMemberPanel(false) { _, _, _ -> }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage(
            "build/outputs/roborazzi/ebook_providers_tablet.png",
            roborazziOptions = RoborazziOptions(
                captureType = RoborazziOptions.CaptureType.Screenshot()
            )
        )
        rule.onNodeWithText("Zaloguj / tokeny").performClick()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage(
            "build/outputs/roborazzi/zlibrary_login_tablet.png",
            roborazziOptions = RoborazziOptions(
                captureType = RoborazziOptions.CaptureType.Screenshot()
            )
        )
    }
}
