package pl.librarium

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.librarium.data.BookReview
import pl.librarium.data.HeroCardData
import pl.librarium.data.HeroProfilePrefs
import pl.librarium.data.LibraryDb
import pl.librarium.data.LocalBook
import pl.librarium.data.ReaderNote
import pl.librarium.data.ReadingNoteExport
import pl.librarium.reader.BionicStrength
import pl.librarium.reader.FocusToolsSheetSection
import pl.librarium.reader.PdfThumbnailNavigator
import pl.librarium.reader.ReaderSidePanel
import pl.librarium.reader.ReadingFocusConfig
import pl.librarium.reader.ReadingRulerOverlay
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1100dp-h700dp-land")
class FullUiUxAuditTest {
    @get:Rule
    val rule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun resetLocalState() {
        context = RuntimeEnvironment.getApplication()
        listOf(
            "sanctuary_events",
            "reading_rewards",
            "reading_alchemy",
            "reader_settings",
            "hero_profile",
            "settings"
        ).forEach { prefsName ->
            context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .commit()
        }
        context.deleteDatabase("librarium.db")
    }

    @Test
    fun sanctuaryDailyEventResolvesOncePerDayAndBossBestiaryListsAllFourBosses() {
        val epochDay = 20_400L
        val stats = GameStats(
            lifetimeMinutes = 45L,
            dailySeconds = listOf(0L, 600L, 1200L),
            totalBooks = 3,
            finishedBooks = 1,
            notes = 2,
            level = 2,
            calendarDate = LocalDate.of(2026, 12, 11)
        )
        val bossState = ReadingGame.currentBossState(context, stats)
        var pickedChoiceId: String? = null

        rule.setContent {
            var encounter by remember {
                mutableStateOf(SanctuaryDailyEvent.todayEncounter(context, epochDay))
            }
            LibrariumTheme(dark = false, palette = 0, skin = AppUiSkin.PIXEL_GRIMOIRE) {
                Surface {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    ) {
                        SanctuaryDailyEventCard(
                            event = encounter,
                            onPickChoice = { choice ->
                                val resolution = SanctuaryDailyEvent.resolveChoice(
                                    context = context,
                                    choiceId = choice.id,
                                    epochDay = epochDay
                                )
                                if (resolution != null) {
                                    pickedChoiceId = resolution.choice.id
                                    encounter = SanctuaryDailyEvent.todayEncounter(context, epochDay)
                                }
                            }
                        )
                        BossBestiarySection(
                            context = context,
                            bossState = bossState
                        )
                    }
                }
            }
        }
        rule.waitForIdle()

        // Verify all 4 bosses including Lewiatan Bezsenności are rendered in Bestiary.
        rule.onNodeWithText("Bestiariusz Bossów").performScrollTo().assertExists()
        rule.onNodeWithText("0/4 trofeów").assertExists()
        rule.onNodeWithText("Golem Rozproszenia").performScrollTo().assertExists()
        rule.onNodeWithText("Smok Prokrastynacji").performScrollTo().assertExists()
        rule.onNodeWithText("Arcymag Zapomnienia").performScrollTo().assertExists()
        rule.onNodeWithText("Lewiatan Bezsenności").performScrollTo().assertExists()

        // Sanctuary daily encounter starts unresolved with 3 choices.
        rule.onNodeWithText("1× DZIŚ").performScrollTo().assertExists()
        rule.onAllNodesWithText("Wybierz").assertCountEquals(3)
        rule.onAllNodesWithText("Wybierz")[0].performScrollTo().performClick()
        rule.waitForIdle()

        assertNotNull(pickedChoiceId)
        val resolvedEncounter = SanctuaryDailyEvent.todayEncounter(context, epochDay)
        val resolvedChoice = resolvedEncounter.choices.first { it.id == pickedChoiceId }
        rule.onNodeWithText("UKOŃCZONO").performScrollTo().assertExists()
        rule.onNodeWithText("Pieczęć ukończenia: ${resolvedChoice.labelPl}")
            .performScrollTo()
            .assertExists()
        rule.onAllNodesWithText("Wybierz").assertCountEquals(0)

        // Second resolution attempt on the same day is blocked.
        val otherChoice = resolvedEncounter.choices.first { it.id != pickedChoiceId }
        assertNull(SanctuaryDailyEvent.resolveChoice(context, otherChoice.id, epochDay))
    }

    @Test
    fun heroCardDialogEditsNicknameAndExposesPngExportButtonsWithoutErrors() {
        val initialData = HeroCardData(
            nickname = "Skryba",
            level = ReadingRewards.progress(18_000L),
            milestoneTitle = "Strażnik opowieści",
            pet = ReadingRewards.petForLevel(10),
            evolutionStage = EvolutionStage.STAGE_2,
            accessoryId = "wizard_hat",
            attributes = HeroAttributes(
                wisdom = 20,
                stamina = 16,
                focus = 24,
                erudition = 19,
                sparkBonusPercent = 5
            ),
            totalMinutes = 300L,
            completedBooksCount = 4,
            streakDays = 8,
            expeditionsCompleted = 3,
            bossDefeats = mapOf("distraction_golem" to 1),
            skin = AppUiSkin.PIXEL_GRIMOIRE,
            auraId = PetAura.STARDUST.id
        )
        var latestNickname = ""
        var shareClicks = 0
        var saveClicks = 0

        rule.setContent {
            var cardData by remember { mutableStateOf(initialData) }
            LibrariumTheme(dark = false, palette = 0, skin = AppUiSkin.PIXEL_GRIMOIRE) {
                HeroCardDialog(
                    data = cardData,
                    onNicknameChange = { updated ->
                        latestNickname = updated
                        cardData = cardData.copy(nickname = updated)
                    },
                    onSharePng = { shareClicks++ },
                    onSavePng = { saveClicks++ },
                    onDismiss = {}
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithText("Karta Bohatera 16-bit").assertExists()
        rule.onNodeWithText("Udostępnij PNG").assertExists()
        rule.onNodeWithText("Zapisz PNG").assertExists()

        val nicknameField = rule.onNodeWithContentDescription("Przydomek bohatera")
        nicknameField.performTextReplacement("Arcymistrz Złotopióry")
        rule.waitForIdle()
        assertEquals("Arcymistrz Złotopióry", latestNickname)

        // Boundary check: input exceeding MAX_NICKNAME_LENGTH clamps safely without exception.
        val overlong = "X".repeat(HeroProfilePrefs.MAX_NICKNAME_LENGTH + 15)
        nicknameField.performTextReplacement(overlong)
        rule.waitForIdle()
        assertEquals(HeroProfilePrefs.MAX_NICKNAME_LENGTH, latestNickname.length)

        // Blank nickname also renders safely without exception.
        nicknameField.performTextReplacement("")
        rule.waitForIdle()
        assertEquals("", latestNickname)

        rule.onNodeWithText("Udostępnij PNG").performClick()
        rule.onNodeWithText("Zapisz PNG").performClick()
        assertEquals(1, shareClicks)
        assertEquals(1, saveClicks)
    }

    @Test
    fun dramatisPersonaePanelCreatesFiltersSearchesAndDeletesEntries() {
        val book = LocalBook(
            id = "witcher-1",
            title = "Ostatnie życzenie",
            author = "Andrzej Sapkowski",
            filePath = "/tmp/ostatnie_zyczenie.epub",
            format = "epub"
        )
        LibraryDb(context).use { db ->
            db.insert(book)

            rule.setContent {
                var entries by remember { mutableStateOf(db.charactersForBook(book.id)) }
                LibrariumTheme(dark = false, palette = 0, skin = AppUiSkin.PIXEL_GRIMOIRE) {
                    Surface {
                        DramatisPersonaePanel(
                            bookTitle = book.title,
                            entries = entries,
                            currentChapter = 1,
                            onSaveEntry = { existingId, name, category, description, emblemColor, firstChapter ->
                                db.upsertCharacter(
                                    bookId = book.id,
                                    name = name,
                                    category = category,
                                    description = description,
                                    emblemColor = emblemColor,
                                    firstChapter = firstChapter,
                                    existingId = existingId
                                )
                                entries = db.charactersForBook(book.id)
                            },
                            onDeleteEntry = { id ->
                                db.deleteCharacter(id)
                                entries = db.charactersForBook(book.id)
                            }
                        )
                    }
                }
            }
            rule.waitForIdle()

            // Add first entry from form (character).
            rule.onNodeWithText("Dodaj wpis").performClick()
            rule.onNodeWithText("NOWY WPIS").assertExists()
            rule.onNodeWithContentDescription("Nazwa postaci / frakcji / miejsca")
                .performTextInput("Jaskier")
            rule.onNodeWithContentDescription("Opis, relacje, motywacje (opcjonalnie)")
                .performTextInput("Wędrowny trubadur")
            rule.onNodeWithText("Zapisz").performScrollTo().assertIsEnabled().performClick()
            rule.waitForIdle()

            rule.onNodeWithText("Jaskier").assertExists()
            rule.onNodeWithText("Wędrowny trubadur").assertExists()

            // Add second entry from form with LoreCategory.LOCATION.
            rule.onNodeWithText("Dodaj wpis").performClick()
            rule.onNodeWithContentDescription("Nazwa postaci / frakcji / miejsca")
                .performTextInput("Kaer Morhen")
            rule.onNode(hasText(LoreCategory.LOCATION.labelPl) and hasAnyAncestor(isDialog()))
                .performScrollTo()
                .performClick()
            rule.onNodeWithContentDescription("Opis, relacje, motywacje (opcjonalnie)")
                .performTextInput("Warownia wiedźminów")
            rule.onNodeWithText("Zapisz").performScrollTo().assertIsEnabled().performClick()
            rule.waitForIdle()

            rule.onNodeWithText("Kaer Morhen").assertExists()

            // Filter by LoreCategory.LOCATION chip.
            rule.onNodeWithText(LoreCategory.LOCATION.labelPl).performScrollTo().performClick()
            rule.onNodeWithText("Kaer Morhen").assertExists()
            rule.onNodeWithText("Jaskier").assertDoesNotExist()

            // Reset to "Wszystkie" and filter by text search query.
            rule.onNodeWithText("Wszystkie").performScrollTo().performClick()
            rule.onNodeWithText("Jaskier").assertExists()
            rule.onNodeWithContentDescription("Szukaj postaci, frakcji, miejsc...")
                .performTextInput("trubadur")
            rule.onNodeWithText("Jaskier").assertExists()
            rule.onNodeWithText("Kaer Morhen").assertDoesNotExist()

            // Clear search and delete Jaskier.
            rule.onNodeWithContentDescription("Wyczyść").performClick()
            rule.onNodeWithText("Kaer Morhen").assertExists()
            rule.onNodeWithContentDescription("Usuń Jaskier").performScrollTo().performClick()
            rule.waitForIdle()

            rule.onNodeWithText("Jaskier").assertDoesNotExist()
            rule.onNodeWithText("Kaer Morhen").assertExists()
            assertEquals(1, db.characterCountForBook(book.id))
        }
    }

    @Test
    fun focusToolsSwitchesBionicStrengthAndTogglesReadingRulerOverlay() {
        var latestConfig = ReadingFocusConfig()

        rule.setContent {
            var config by remember { mutableStateOf(ReadingFocusConfig()) }
            LibrariumTheme(dark = false, palette = 0, skin = AppUiSkin.PIXEL_GRIMOIRE) {
                Surface(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize()) {
                        FocusToolsSheetSection(
                            config = config,
                            showBionicControls = true,
                            onConfigChange = { next ->
                                config = next
                                latestConfig = next
                            },
                            modifier = Modifier.padding(16.dp)
                        )
                        ReadingRulerOverlay(
                            config = config,
                            onPositionChange = { pos ->
                                config = config.copy(rulerPositionFraction = pos)
                                latestConfig = config
                            }
                        )
                    }
                }
            }
        }
        rule.waitForIdle()

        // Ruler overlay is hidden initially.
        rule.onNodeWithTag("focus-tools-sheet-section").assertExists()
        rule.onNodeWithTag("reading-ruler-overlay").assertDoesNotExist()
        rule.onNodeWithText("WYŁ").assertExists()

        // Cycle Bionic Reading strength options: Lekki -> Średni -> Mocny -> Wył.
        rule.onNodeWithText("Lekki").performClick()
        assertEquals(BionicStrength.LIGHT, latestConfig.bionicStrength)
        rule.onNodeWithText("AKTYWNY").assertExists()

        rule.onNodeWithText("Średni").performClick()
        assertEquals(BionicStrength.MEDIUM, latestConfig.bionicStrength)

        rule.onNodeWithText("Mocny").performClick()
        assertEquals(BionicStrength.STRONG, latestConfig.bionicStrength)

        rule.onNodeWithText("Wył.").performClick()
        assertEquals(BionicStrength.OFF, latestConfig.bionicStrength)
        rule.onNodeWithText("AKTYWNY").assertDoesNotExist()

        // Enable Reading Ruler switch -> overlay + handle appear.
        rule.onNodeWithText("WYŁ").performClick()
        rule.waitForIdle()
        assertTrue(latestConfig.rulerEnabled)
        rule.onNodeWithText("WŁ").assertExists()
        rule.onNodeWithTag("reading-ruler-overlay").assertExists()
        rule.onNodeWithTag("reading-ruler-handle").assertExists()

        // Disable Reading Ruler switch -> overlay disappears.
        rule.onNodeWithText("WŁ").performClick()
        rule.waitForIdle()
        assertFalse(latestConfig.rulerEnabled)
        rule.onNodeWithTag("reading-ruler-overlay").assertDoesNotExist()
    }

    @Test
    fun bookCompletionDialogSelectsRatingsOneToFiveAndChronicleDisplaysTimeline() {
        val completedBook = LocalBook(
            id = "solaris-1",
            title = "Solaris",
            author = "Stanisław Lem",
            filePath = "/tmp/solaris.epub",
            format = "epub",
            lastReadAt = 1_700_100_000_000L
        )
        val earlierBook = LocalBook(
            id = "hobbit-1",
            title = "Hobbit",
            author = "J.R.R. Tolkien",
            filePath = "/tmp/hobbit.epub",
            format = "epub",
            lastReadAt = 1_700_000_000_000L
        )
        var savedRating = -1
        var savedReviewText = ""
        var openedBookId = ""
        var editedReviewBookId = ""

        rule.setContent {
            var showCompletionDialog by remember { mutableStateOf(true) }
            var reviews by remember {
                mutableStateOf(
                    mapOf(
                        earlierBook.id to BookReview(
                            bookId = earlierBook.id,
                            rating = 4,
                            review = "Klasyczna wyprawa",
                            finishedAt = 1_700_000_000_000L
                        )
                    )
                )
            }
            LibrariumTheme(dark = false, palette = 0, skin = AppUiSkin.PIXEL_GRIMOIRE) {
                Surface {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    ) {
                        ReaderChroniclePanel(
                            books = listOf(earlierBook, completedBook),
                            reviews = reviews,
                            onOpenBook = { openedBookId = it.id },
                            onEditReview = { editedReviewBookId = it.id }
                        )
                    }
                }
                if (showCompletionDialog) {
                    BookCompletionDialog(
                        book = completedBook,
                        readingSeconds = 5_400L,
                        existingReview = null,
                        selectedPetLevel = 1,
                        readerLevel = 3,
                        sparksAwarded = 20,
                        xpMinutesAwarded = 25,
                        onSaveReview = { rating, review ->
                            savedRating = rating
                            savedReviewText = review
                            reviews = reviews + (
                                completedBook.id to BookReview(
                                    bookId = completedBook.id,
                                    rating = rating,
                                    review = review,
                                    finishedAt = 1_700_200_000_000L
                                )
                            )
                            showCompletionDialog = false
                        },
                        onDismiss = { showCompletionDialog = false }
                    )
                }
            }
        }
        rule.waitForIdle()

        rule.onNodeWithText("TOM UKOŃCZONY!").assertExists()
        rule.onNodeWithText("5 / 5 · Arcydzieło!").assertExists()

        val expectedLabels = mapOf(
            1 to "1 / 5 · Słaba",
            2 to "2 / 5 · Przeciętna",
            3 to "3 / 5 · Dobra",
            4 to "4 / 5 · Świetna",
            5 to "5 / 5 · Arcydzieło!"
        )
        for (star in 1..5) {
            rule.onNodeWithContentDescription("Ocena $star z 5").performScrollTo().performClick()
            rule.onNodeWithText(expectedLabels.getValue(star)).assertExists()
        }

        rule.onNodeWithContentDescription("Ocena 4 z 5").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Krótka recenzja w Kronice (opcjonalnie)")
            .performScrollTo()
            .performTextInput("Głęboka fantastyka")
        rule.onNodeWithText("Zapisz w Kronice").performScrollTo().performClick()
        rule.waitForIdle()

        assertEquals(4, savedRating)
        assertEquals("Głęboka fantastyka", savedReviewText)

        // Chronicle panel updates with both books, average rating 4.0/5, and review excerpt.
        rule.onNodeWithText("KRONIKA UKOŃCZONYCH TOMÓW").performScrollTo().assertExists()
        rule.onNodeWithText("Kronika czytelnicza").assertExists()
        rule.onNodeWithText("2 tomów · 2 ocenionych · śr. 4.0/5").assertExists()
        rule.onNodeWithText("Solaris").performScrollTo().assertExists()
        rule.onNodeWithText("„Głęboka fantastyka”").performScrollTo().assertExists()
        rule.onNodeWithText("Hobbit").performScrollTo().assertExists()

        rule.onAllNodesWithText("Otwórz")[0].performScrollTo().performClick()
        rule.onAllNodesWithText("Edytuj ocenę")[0].performScrollTo().performClick()
        assertEquals(completedBook.id, openedBookId)
        assertEquals(completedBook.id, editedReviewBookId)
    }

    @Test
    fun readingNoteExportHandlesBlankAuthorAndMissingBookWithoutNpe() {
        val blankAuthorBook = LocalBook(
            id = "anon-1",
            title = "Kronika bezimienna",
            author = "",
            filePath = "/tmp/anon.epub",
            format = "epub"
        )
        val noteForBlankAuthor = ReaderNote(
            id = 1L,
            bookId = "anon-1",
            chapter = 0,
            fraction = 0.25f,
            quote = "Cytat z księgi",
            comment = "Komentarz czytelnika",
            createdAt = 1_700_000_000_000L
        )
        val noteForMissingBook = ReaderNote(
            id = 2L,
            bookId = "missing-book-id",
            chapter = 3,
            fraction = 0.75f,
            quote = "Zaginiony cytat",
            comment = "",
            createdAt = 1_700_050_000_000L
        )

        val notes = listOf(noteForBlankAuthor, noteForMissingBook)
        val books = listOf(blankAuthorBook)

        val plainText = ReadingNoteExport.format(notes, books)
        assertTrue(plainText.contains("Kronika bezimienna"))
        assertTrue(plainText.contains("Nieznana książka"))
        assertTrue(plainText.contains("Cytat z księgi"))
        assertTrue(plainText.contains("Zaginiony cytat"))
        assertFalse("Blank author must not emit an empty Autor: line", plainText.contains("Autor:"))

        val markdown = ReadingNoteExport.markdown(notes, books)
        assertTrue(markdown.contains("## Kronika bezimienna"))
        assertTrue(markdown.contains("## Nieznana książka"))
        assertTrue(markdown.contains("> Zaginiony cytat"))

        val jsonRoot = JSONObject(ReadingNoteExport.json(notes, books))
        assertEquals("LibrariumAnnotations", jsonRoot.getString("format"))
        val array = jsonRoot.getJSONArray("notes")
        assertEquals(2, array.length())

        val firstItem = array.getJSONObject(0)
        assertEquals("anon-1", firstItem.getString("book_id"))
        assertEquals("Kronika bezimienna", firstItem.getString("title"))
        assertEquals("", firstItem.getString("author"))

        val secondItem = array.getJSONObject(1)
        assertEquals("missing-book-id", secondItem.getString("book_id"))
        assertEquals("", secondItem.getString("title"))
        assertEquals("", secondItem.getString("author"))
    }

    @Test
    fun readerSidePanelRenders16BitChromeAndDismisses() {
        var dismissed = false

        rule.setContent {
            LibrariumTheme(dark = false, palette = 0, skin = AppUiSkin.PIXEL_GRIMOIRE) {
                Surface(Modifier.fillMaxSize()) {
                    ReaderSidePanel(
                        title = "Zakładki i notatki",
                        background = Color(0xFFF6EBD8),
                        foreground = Color(0xFF23150B),
                        onDismiss = { dismissed = true }
                    ) {
                        Text("Rozdział pierwszy")
                        Text("Cytat ze strony 12")
                    }
                }
            }
        }
        rule.waitForIdle()

        rule.onNodeWithText("Zakładki i notatki").assertExists()
        rule.onNodeWithText("Rozdział pierwszy").assertExists()
        rule.onNodeWithText("Cytat ze strony 12").assertExists()
        rule.onNodeWithText("Zamknij").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun pdfThumbnailNavigatorRenders16BitGridAndHandlesSelection() {
        var selectedPage = -1
        var dismissed = false
        val missingPdf = File(context.filesDir, "nonexistent-audit-preview.pdf")

        rule.setContent {
            LibrariumTheme(dark = false, palette = 0, skin = AppUiSkin.PIXEL_GRIMOIRE) {
                PdfThumbnailNavigator(
                    file = missingPdf,
                    count = 4,
                    selected = 1,
                    onSelect = { selectedPage = it },
                    onDismiss = { dismissed = true }
                )
            }
        }
        rule.waitForIdle()

        rule.onNodeWithText("Miniatury stron PDF").assertExists()
        rule.onNodeWithText("STRONA 2 / 4").assertExists()
        rule.onNodeWithText("1").assertExists()
        rule.onNodeWithText("2").assertExists()
        rule.onNodeWithText("3").performClick()
        assertEquals(2, selectedPage)

        rule.onNodeWithText("Zamknij").performClick()
        assertTrue(dismissed)
    }
}
