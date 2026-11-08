package pl.librarium

import androidx.compose.material3.Surface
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
import pl.librarium.data.BookCollection
import pl.librarium.data.LocalBook
import pl.librarium.data.ReaderNote
import pl.librarium.data.ReadingStatus

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1100dp-h700dp-land")
class LibraryOrganizerScreenshotTest {
    @get:Rule val rule = createComposeRule()

    @Test fun bookDetailsAndMultipleShelvesOnTablet() {
        val book = LocalBook("demo", "Opowieści o dalekich miastach", "K. Autor",
            "/demo.epub", "epub", chapter = 3)
        rule.setContent {
            LibrariumTheme(dark = false) {
                Surface {
                    BookOrganizerDialog(
                        book, ReadingStatus.READING,
                        listOf(BookCollection(1, "Do przeczytania", 7),
                            BookCollection(2, "Fantastyka", 12),
                            BookCollection(3, "Klasyka", 4)),
                        setOf(2L),
                        listOf(ReaderNote(1, "demo", 2, .5f,
                            "Noc była spokojniejsza niż zwykle.", "Piękne zdanie", 1710000000000L)),
                        emptyList(),
                        4800L, {}, { _, _ -> }, {}, {}, {}, {}
                    )
                }
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage(
            "build/outputs/roborazzi/book_organizer_tablet.png",
            roborazziOptions = RoborazziOptions(captureType = RoborazziOptions.CaptureType.Screenshot()))
    }
}
