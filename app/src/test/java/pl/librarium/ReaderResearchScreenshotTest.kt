package pl.librarium

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.RoborazziOptions
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.librarium.reader.ReaderResearchPanel
import pl.librarium.data.ReaderNote
import pl.librarium.data.ReadingHighlight

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1100dp-h700dp-land")
class ReaderResearchScreenshotTest {
    @get:Rule val rule = createComposeRule()

    @Test fun tabletSidePanelShowsColoredHighlightsAndEditedNotes() {
        val gold = ReadingHighlight(1L, "demo", 3,
            "Książka to miejsce, do którego można zawsze powrócić.",
            """{"version":1,"s":[0,1],"so":0,"e":[0,1],"eo":20,"quote":"Książka"}""",
            "gold", "Warto zapamiętać ten fragment.", 1760000000000L)
        val mint = gold.copy(id = 2L, color = "mint",
            quote = "Czytanie pozwala zatrzymać czas na chwilę.", comment = "")
        rule.setContent {
            LibrariumTheme(dark = false) {
                Surface {
                    Row(Modifier.fillMaxSize()) {
                        Spacer(Modifier.weight(1f))
                        Column(Modifier.width(530.dp).fillMaxHeight()
                            .verticalScroll(rememberScrollState()).padding(20.dp)) {
                            ReaderResearchPanel(
                                chapter = 3,
                                notes = listOf(ReaderNote(1L, "demo", 3, .3f,
                                    "Dobrze dobrane słowa mają znaczenie.",
                                    "Do wykorzystania później.", 1760000000000L)),
                                highlights = listOf(gold, mint),
                                ink = Color(0xFF28332F),
                                accent = Color(0xFF53684A),
                                error = "",
                                onAddNote = {}, onAddHighlight = {},
                                onExportMarkdown = {}, onExportJson = {},
                                onJumpToNote = {}, onJumpToHighlight = {},
                                onEditNote = {}, onEditHighlight = {},
                                onDeleteNote = {}, onDeleteHighlight = {}
                            )
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage(
            "build/outputs/roborazzi/research_desk_tablet.png",
            roborazziOptions = RoborazziOptions(
                captureType = RoborazziOptions.CaptureType.Screenshot()))
    }
}
