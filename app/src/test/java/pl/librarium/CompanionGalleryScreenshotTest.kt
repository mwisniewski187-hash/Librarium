package pl.librarium

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1100dp-h700dp-land")
class CompanionGalleryScreenshotTest {
    @get:Rule val rule = createComposeRule()

    @Before fun pinDeterministicHour() { ReadingGame.fixedHourOfDayForTests = 14 }
    @After fun clearDeterministicHour() { ReadingGame.fixedHourOfDayForTests = null }

    @Test fun actualEightNativePetsOnTablet() {
        rule.setContent {
            LibrariumTheme(dark = false, palette = 1) {
                Surface {
                    Column(Modifier.padding(24.dp)) {
                        CompanionGallery(readerLevel = 8, selectedPetLevel = 1,
                            onChoose = {})
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage(
            "build/outputs/roborazzi/companion_gallery_tablet.png",
            roborazziOptions = RoborazziOptions(
                captureType = RoborazziOptions.CaptureType.Screenshot()))
    }

    @Test fun homePetCardOnTablet() {
        rule.setContent {
            LibrariumTheme(dark = false, palette = 3) {
                Surface {
                    Column(Modifier.padding(24.dp)) {
                        ReadingCompanionCard(
                            level = ReadingRewards.progress(35L * 60L),
                            selectedPetLevel = 1,
                            onChoosePet = {},
                            reducedMotion = true
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage(
            "build/outputs/roborazzi/companion_home_tablet.png",
            roborazziOptions = RoborazziOptions(
                captureType = RoborazziOptions.CaptureType.Screenshot()))
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-port")
class CompanionGalleryPhoneScreenshotTest {
    @get:Rule val rule = createComposeRule()

    @Test fun nativePetGalleryOnPhone() {
        rule.setContent {
            LibrariumTheme(dark = false, palette = 0) {
                Surface {
                    Column(Modifier.padding(12.dp)) {
                        CompanionGallery(readerLevel = 8, selectedPetLevel = 1,
                            onChoose = {})
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage(
            "build/outputs/roborazzi/companion_gallery_phone.png",
            roborazziOptions = RoborazziOptions(
                captureType = RoborazziOptions.CaptureType.Screenshot()))
    }
}
