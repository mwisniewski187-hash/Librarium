package pl.librarium

import android.content.Context
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.librarium.data.FlashcardReviewGrade
import pl.librarium.data.LibraryDb
import pl.librarium.data.VocabFlashcard

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w600dp-h900dp")
class VocabGrimoireTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val dayMs = 86_400_000L
    private val hourMs = 3_600_000L

    @Before
    fun setUp() {
        context.deleteDatabase("librarium.db")
        context.getSharedPreferences("reader_settings", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        context.deleteDatabase("librarium.db")
    }

    @Test
    fun sm2ReviewFlashcardGradedIntervalsAndMasteryBounds() {
        val t0 = 1_700_000_000_000L
        LibraryDb(context).use { db ->
            assertFalse(db.reviewFlashcardGraded(999_999L, FlashcardReviewGrade.GOOD, t0))

            // GOOD progression: 0 -> 1 (1d) -> 2 (3d) -> 3 (7d) -> 4 (14d) -> 5 (30d) -> 5 (30d)
            val goodId = db.saveFlashcard("inkunabuł", "Druk wydany przed 1501 rokiem")
            assertTrue(goodId > 0L)
            val expectedGoodDays = listOf(1L, 3L, 7L, 14L, 30L, 30L)
            val expectedGoodMasteries = listOf(1, 2, 3, 4, 5, 5)
            expectedGoodDays.forEachIndexed { index, days ->
                assertTrue(db.reviewFlashcardGraded(goodId, FlashcardReviewGrade.GOOD, t0))
                val card = db.allFlashcardsSnapshot().single { it.id == goodId }
                assertEquals(expectedGoodMasteries[index], card.mastery)
                assertEquals(t0 + days * dayMs, card.nextReviewAt)
            }

            // AGAIN resets mastery to 0 and schedules +10 minutes.
            assertTrue(db.reviewFlashcardGraded(goodId, FlashcardReviewGrade.AGAIN, t0))
            val afterAgain = db.allFlashcardsSnapshot().single { it.id == goodId }
            assertEquals(0, afterAgain.mastery)
            assertEquals(t0 + 10L * 60_000L, afterAgain.nextReviewAt)

            // HARD: from 0 -> 1 (12h); for 2..5 keeps mastery and schedules max(1, days/2) days.
            val hardId = db.saveFlashcard("pergamin", "Wyprawiona skóra do pisania")
            assertTrue(db.reviewFlashcardGraded(hardId, FlashcardReviewGrade.HARD, t0))
            var hardCard = db.allFlashcardsSnapshot().single { it.id == hardId }
            assertEquals(1, hardCard.mastery)
            assertEquals(t0 + 12L * hourMs, hardCard.nextReviewAt)

            val hardExpectedDays = mapOf(2 to 1L, 3 to 3L, 4 to 7L, 5 to 15L)
            hardExpectedDays.forEach { (mastery, expectedDays) ->
                db.writableDatabase.execSQL(
                    "UPDATE vocab_flashcards SET mastery=? WHERE id=?",
                    arrayOf(mastery.toString(), hardId.toString())
                )
                assertTrue(db.reviewFlashcardGraded(hardId, FlashcardReviewGrade.HARD, t0))
                hardCard = db.allFlashcardsSnapshot().single { it.id == hardId }
                assertEquals(mastery, hardCard.mastery)
                assertEquals(t0 + expectedDays * dayMs, hardCard.nextReviewAt)
            }

            // EASY: +2 mastery (capped at 5), intervals 7d (lvl2), 14d (lvl3), 30d (lvl4), 60d (lvl5)
            val easyId = db.saveFlashcard("kodeks", "Księga w formie zszytych składek")
            assertTrue(db.reviewFlashcardGraded(easyId, FlashcardReviewGrade.EASY, t0))
            var easyCard = db.allFlashcardsSnapshot().single { it.id == easyId }
            assertEquals(2, easyCard.mastery)
            assertEquals(t0 + 7L * dayMs, easyCard.nextReviewAt)

            assertTrue(db.reviewFlashcardGraded(easyId, FlashcardReviewGrade.EASY, t0))
            easyCard = db.allFlashcardsSnapshot().single { it.id == easyId }
            assertEquals(4, easyCard.mastery)
            assertEquals(t0 + 30L * dayMs, easyCard.nextReviewAt)

            assertTrue(db.reviewFlashcardGraded(easyId, FlashcardReviewGrade.EASY, t0))
            easyCard = db.allFlashcardsSnapshot().single { it.id == easyId }
            assertEquals(5, easyCard.mastery)
            assertEquals(t0 + 60L * dayMs, easyCard.nextReviewAt)

            // Compatibility wrapper reviewFlashcard(id, remembered)
            assertTrue(db.reviewFlashcard(easyId, remembered = false, nowMillis = t0))
            assertEquals(0, db.allFlashcardsSnapshot().single { it.id == easyId }.mastery)
            assertTrue(db.reviewFlashcard(easyId, remembered = true, nowMillis = t0))
            easyCard = db.allFlashcardsSnapshot().single { it.id == easyId }
            assertEquals(1, easyCard.mastery)
            assertEquals(t0 + dayMs, easyCard.nextReviewAt)
        }
    }

    @Test
    fun dueFlashcardsCountsAndSaveFlashcardDefinitionUpdate() {
        LibraryDb(context).use { db ->
            val id1 = db.saveFlashcard("Grimuar", "Księga zaklęć", "Czarnoksiężnik")
            val id2 = db.saveFlashcard("Palimpsest", "Rękopis na zeskrobanym pergaminie")
            assertTrue(id1 > 0L && id2 > 0L)

            val now = System.currentTimeMillis() + 5_000L
            assertEquals(2, db.dueFlashcardCount(now))
            assertEquals(2, db.dueFlashcards(now).size)

            assertTrue(db.reviewFlashcardGraded(id1, FlashcardReviewGrade.GOOD, now))
            assertEquals(1, db.dueFlashcardCount(now))
            assertEquals(listOf(id2), db.dueFlashcards(now).map { it.id })
            assertEquals(2, db.dueFlashcardCount(now + dayMs))

            // Saving with same term (different casing) updates definition & bookTitle while preserving mastery/nextReviewAt.
            val updatedId = db.saveFlashcard("grimuar", "Księga magiczna i alchemiczna", "Nowy Tom")
            assertEquals(id1, updatedId)
            val updated = db.allFlashcardsSnapshot().single { it.id == id1 }
            assertEquals("Księga magiczna i alchemiczna", updated.definition)
            assertEquals("Nowy Tom", updated.bookTitle)
            assertEquals(1, updated.mastery)
            assertEquals(now + dayMs, updated.nextReviewAt)
        }
    }

    @Test
    fun tsvExporterEscapesTabsAndNewlinesForAnki() {
        assertEquals("", VocabTsvExporter.exportTsv(emptyList()))

        val cards = listOf(
            VocabFlashcard(
                id = 1L,
                term = "  epopeja\tbohaterska  ",
                definition = "Rozbudowany\nutwór\r\nepopeiczny\tz wierszem",
                bookTitle = "Pan\nTadeusz\t(I)",
                mastery = 3
            ),
            VocabFlashcard(
                id = 2L,
                term = "elegia",
                definition = "Utwór liryczny o treści refleksyjnej",
                bookTitle = "",
                mastery = 1
            )
        )

        val tsv = VocabTsvExporter.exportTsv(cards)
        val lines = tsv.split("\n")
        assertEquals(2, lines.size)

        val cols1 = lines[0].split("\t")
        assertEquals(4, cols1.size)
        assertEquals("epopeja bohaterska", cols1[0])
        assertEquals("Rozbudowany utwór epopeiczny z wierszem", cols1[1])
        assertEquals("Pan Tadeusz (I)", cols1[2])
        assertEquals("3", cols1[3])

        val cols2 = lines[1].split("\t")
        assertEquals(4, cols2.size)
        assertEquals("elegia", cols2[0])
        assertEquals("Utwór liryczny o treści refleksyjnej", cols2[1])
        assertEquals("", cols2[2])
        assertEquals("1", cols2[3])
    }

    @Test
    fun vocabGrimoireDialogDuelReviewAwardsComboAndExportsAnkiTsv() {
        LibraryDb(context).use { db ->
            db.saveFlashcard("Inkunabuł", "Najstarszy druk sprzed 1501 roku", "Historia Książki")
            db.saveFlashcard("Skryptorium", "Klasztorna pracownia przepisywania ksiąg", "Imię Róży")
            db.saveFlashcard("Kaligrafia", "Sztuka pięknego pisania", "Kroniki")

            val rewards = mutableListOf<Pair<Int, Int>>()
            var exportedTsv = ""
            var dismissed = false

            composeRule.setContent {
                LibrariumTheme(dark = false, palette = 0) {
                    Surface {
                        VocabGrimoireDialog(
                            db = db,
                            onExportAnkiTsv = { exportedTsv = it },
                            onAwardReviewReward = { sparks, bondXp -> rewards += sparks to bondXp },
                            onDismiss = { dismissed = true }
                        )
                    }
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithText("Grimuar Słów 2.0").assertExists()
            composeRule.onNodeWithText("Do powtórki: 3").assertExists()
            composeRule.onNodeWithText("Talia: 3").assertExists()

            // Review 3 cards in duel mode using different SM-2 grades.
            val grades = listOf("Dobre", "Trudne", "Łatwe")
            grades.forEach { gradeLabel ->
                composeRule.onNodeWithText("Odsłoń znaczenie").performScrollTo().performClick()
                composeRule.onNodeWithText("Powtórz").assertExists()
                composeRule.onNodeWithText(gradeLabel).performScrollTo().performClick()
            }

            assertEquals(listOf(2 to 5), rewards)
            assertEquals(0, db.dueFlashcardCount())
            composeRule.onNodeWithText("Do powtórki: 0").assertExists()
            composeRule.onNodeWithText("Wszystkie runy na dziś opanowane!").assertExists()
            composeRule.onNodeWithText("Nagroda Grimuaru: +2 Iskry, +5 Więzi!").assertExists()

            composeRule.onNodeWithText("Eksport Anki TSV").assertIsEnabled().performClick()
            assertEquals(3, exportedTsv.split("\n").size)
            assertTrue(exportedTsv.contains("Inkunabuł\tNajstarszy druk sprzed 1501 roku\tHistoria Książki"))

            composeRule.onNodeWithText("Zamknij").performClick()
            assertTrue(dismissed)
        }
    }

    @Test
    fun vocabGrimoireDialogDeckSearchAddAndDelete() {
        LibraryDb(context).use { db ->
            db.saveFlashcard("Alegoria", "Motyw mający znaczenie przenośne", "Lektura A")
            db.saveFlashcard("Metafora", "Połączenie wyrazów zyskujące nowe znaczenie", "Lektura B")

            composeRule.setContent {
                LibrariumTheme(dark = false, palette = 1) {
                    Surface {
                        VocabGrimoireDialog(
                            db = db,
                            onExportAnkiTsv = {},
                            onAwardReviewReward = { _, _ -> },
                            onDismiss = {}
                        )
                    }
                }
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithText("Talia").performClick()
            composeRule.onNodeWithText("Alegoria").assertExists()
            composeRule.onNodeWithText("Metafora").assertExists()

            // Search filter
            composeRule.onNodeWithContentDescription("Szukaj słówka lub definicji...")
                .performTextInput("Metafora")
            composeRule.onNode(hasText("Metafora") and !hasSetTextAction()).assertExists()
            composeRule.onNodeWithText("Połączenie wyrazów zyskujące nowe znaczenie").assertExists()
            composeRule.onNodeWithText("Alegoria").assertDoesNotExist()

            // Clear search
            composeRule.onNodeWithContentDescription("Wyczyść").performClick()
            composeRule.onNodeWithText("Alegoria").assertExists()

            // Add custom flashcard
            composeRule.onNodeWithContentDescription("Słówko / pojęcie")
                .performScrollTo()
                .performTextInput("Sonet")
            composeRule.onNodeWithContentDescription("Znaczenie / definicja")
                .performScrollTo()
                .performTextInput("Utwór liryczny złożony z 14 wersów")
            composeRule.onNodeWithContentDescription("Tytuł książki (opcjonalnie)")
                .performScrollTo()
                .performTextInput("Sonety krymskie")
            composeRule.onNodeWithText("Dodaj fiszkę")
                .performScrollTo()
                .assertIsEnabled()
                .performClick()

            assertEquals(3, db.flashcardCount())
            composeRule.onNodeWithText("Talia: 3").assertExists()
            composeRule.onNodeWithText("Sonet").assertExists()

            // Delete flashcard
            composeRule.onNodeWithContentDescription("Usuń Alegoria")
                .performScrollTo()
                .performClick()

            assertEquals(2, db.flashcardCount())
            composeRule.onNodeWithText("Talia: 2").assertExists()
            composeRule.onNodeWithText("Alegoria").assertDoesNotExist()
        }
    }
}
