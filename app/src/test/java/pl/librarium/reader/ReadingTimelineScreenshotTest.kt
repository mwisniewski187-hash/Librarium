package pl.librarium.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.font.FontFamily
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
import pl.librarium.LibrariumTheme

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1100dp-h700dp-land")
class ReadingTimelineScreenshotTest {
    @get:Rule val rule = createComposeRule()

    @Test fun tabletReaderTimelineIsAccessibleAndRenders() {
        val ink = Color(0xFF26352E)
        val paper = Color(0xFFFAF6EA)
        rule.setContent {
            LibrariumTheme(dark = false) {
                Column(Modifier.fillMaxWidth().background(paper).padding(24.dp)) {
                    Text("Librarium · wygodna lektura", color = ink,
                        fontFamily = FontFamily.Serif, fontSize = 24.sp)
                    Spacer(Modifier.height(16.dp))
                    ReadingTimeline(
                        progress = .43f,
                        subtitle = "Rozdział 7 z 18  ·  Strona 12 z 29",
                        foreground = ink,
                        accent = Color(0xFF997447),
                        onSeek = {}
                    )
                }
            }
        }
        rule.onNodeWithTag("reading-timeline-slider").assertExists()
        rule.onNodeWithText("POSTĘP KSIĄŻKI").assertExists()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage(
            "build/outputs/roborazzi/reading_timeline_tablet.png",
            roborazziOptions = RoborazziOptions(
                captureType = RoborazziOptions.CaptureType.Screenshot()
            )
        )
    }
}
