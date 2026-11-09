package pl.librarium

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-port")
class ReadingCompanionUiTest {
    @get:Rule val rule = createComposeRule()

    @Test fun homeCompanionPickerSelectsOnlyUnlockedPet() {
        var selected = 1
        rule.setContent {
            LibrariumTheme(dark = false) {
                ReadingCompanionCard(
                    level = ReadingRewards.progress(35L * 60L),
                    selectedPetLevel = selected,
                    onChoosePet = { selected = it },
                    reducedMotion = true
                )
            }
        }
        rule.onNodeWithText("Kot Koko").assertExists()
        rule.onNodeWithText("Kolekcja pupili · 3 odblokowanych").performClick()
        rule.onNodeWithText("Sowa Luna").performClick()
        assertEquals(3, selected)
    }
}
