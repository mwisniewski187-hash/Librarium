package pl.librarium

import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pl.librarium.data.BookCharacterEntry
import pl.librarium.data.LibraryDb
import pl.librarium.data.LocalBook

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w600dp-h900dp")
class DramatisPersonaeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun crudUpdateSortingAndCascadeDeleteInLibraryDb() {
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase("librarium.db")
        try {
            LibraryDb(context).use { db ->
                val bookA = LocalBook(
                    id = "book-a",
                    title = "Pani Jeziora",
                    author = "Andrzej Sapkowski",
                    filePath = "/tmp/book-a.epub",
                    format = "epub"
                )
                val bookB = LocalBook(
                    id = "book-b",
                    title = "Diuna",
                    author = "Frank Herbert",
                    filePath = "/tmp/book-b.epub",
                    format = "epub"
                )
                db.insert(bookA)
                db.insert(bookB)

                assertEquals(-1L, db.upsertCharacter("book-a", "   "))

                val yenneferId = db.upsertCharacter(
                    bookId = "book-a",
                    name = "  Yennefer   z Vengerbergu ",
                    category = "character",
                    description = "Czarodziejka",
                    emblemColor = 4,
                    firstChapter = 2
                )
                val ciriId = db.upsertCharacter(
                    bookId = "book-a",
                    name = "ciri",
                    category = "character",
                    description = "Jaskółka",
                    emblemColor = 6,
                    firstChapter = 0
                )
                val nilfgaardId = db.upsertCharacter(
                    bookId = "book-a",
                    name = "Cesarstwo Nilfgaardu",
                    category = "faction",
                    description = "Południowe imperium",
                    emblemColor = 7,
                    firstChapter = 0
                )
                val towerId = db.upsertCharacter(
                    bookId = "book-a",
                    name = "Wieża Jaskółki",
                    category = "location",
                    description = "Tor Zireael",
                    emblemColor = 99, // Clamps to 7
                    firstChapter = -3 // Clamps to 0
                )
                val paulId = db.upsertCharacter(
                    bookId = "book-b",
                    name = "Paul Atryda",
                    category = "unknown-category", // Falls back to "character"
                    description = "Kwisatz Haderach",
                    emblemColor = 1,
                    firstChapter = 0
                )

                assertTrue(yenneferId > 0L && ciriId > 0L && nilfgaardId > 0L && towerId > 0L && paulId > 0L)
                assertEquals(4, db.characterCountForBook("book-a"))
                assertEquals(1, db.characterCountForBook("book-b"))
                assertEquals(5, db.allCharactersSnapshot().size)

                // Sorted by firstChapter ASC, then name COLLATE NOCASE ASC
                val sortedA = db.charactersForBook("book-a")
                assertEquals(
                    listOf("Cesarstwo Nilfgaardu", "ciri", "Wieża Jaskółki", "Yennefer z Vengerbergu"),
                    sortedA.map { it.name }
                )
                assertEquals(7, sortedA.first { it.id == towerId }.emblemColor)
                assertEquals(0, sortedA.first { it.id == towerId }.firstChapter)
                assertEquals("character", db.charactersForBook("book-b").single().category)

                // Update existing entry via existingId
                val updatedId = db.upsertCharacter(
                    bookId = "book-a",
                    name = "Cirilla",
                    category = "character",
                    description = "Pani Czasu i Przestrzeni",
                    emblemColor = 2,
                    firstChapter = 1,
                    existingId = ciriId
                )
                assertEquals(ciriId, updatedId)
                val afterUpdate = db.charactersForBook("book-a")
                assertEquals(
                    listOf("Cesarstwo Nilfgaardu", "Wieża Jaskółki", "Cirilla", "Yennefer z Vengerbergu"),
                    afterUpdate.map { it.name }
                )
                assertEquals("Pani Czasu i Przestrzeni", afterUpdate.first { it.id == ciriId }.description)
                assertEquals(2, afterUpdate.first { it.id == ciriId }.emblemColor)

                // Delete single entry
                db.deleteCharacter(nilfgaardId)
                assertEquals(3, db.characterCountForBook("book-a"))

                // Cascade delete when deleting book-a leaves book-b intact
                db.deleteBook(bookA)
                assertEquals(0, db.characterCountForBook("book-a"))
                assertTrue(db.charactersForBook("book-a").isEmpty())
                assertEquals(1, db.characterCountForBook("book-b"))
                assertEquals("Paul Atryda", db.charactersForBook("book-b").single().name)
            }
        } finally {
            context.deleteDatabase("librarium.db")
        }
    }

    @Test
    fun loreCategoryFromIdMapsKnownAndDefaultsUnknown() {
        assertEquals(LoreCategory.CHARACTER, LoreCategory.fromId("character"))
        assertEquals(LoreCategory.FACTION, LoreCategory.fromId("  FACTION "))
        assertEquals(LoreCategory.LOCATION, LoreCategory.fromId("location"))
        assertEquals(LoreCategory.ARTIFACT, LoreCategory.fromId("Artifact"))
        assertEquals(LoreCategory.CHARACTER, LoreCategory.fromId("invalid"))
        assertEquals(LoreCategory.CHARACTER, LoreCategory.fromId(null))
    }

    @Test
    fun panelFiltersByCategoryAndSearchQueryAndSupportsEditDelete() {
        val entries = listOf(
            BookCharacterEntry(1L, "b1", "Geralt z Rivii", "character", "Wiedźmin ze szkoły Wilka", 7, 0, 1L),
            BookCharacterEntry(2L, "b1", "Loża Czarodziejek", "faction", "Tajna organizacja", 4, 3, 2L),
            BookCharacterEntry(3L, "b1", "Kaer Morhen", "location", "Twierdza w górach", 2, 1, 3L),
            BookCharacterEntry(4L, "b1", "Sihil", "artifact", "Krasnoludzki miecz", 3, 2, 4L)
        )
        var deletedId = -1L
        var savedName = ""
        var savedExistingId = -1L

        composeRule.setContent {
            LibrariumTheme(dark = false, palette = 0) {
                Surface {
                    DramatisPersonaePanel(
                        bookTitle = "Chrzest ognia",
                        entries = entries,
                        currentChapter = 2,
                        onSaveEntry = { existingId, name, _, _, _, _ ->
                            savedExistingId = existingId
                            savedName = name
                        },
                        onDeleteEntry = { deletedId = it }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Chapter labels & sorting (chapter 0 -> Rozdz. 1, chapter 3 -> Rozdz. 4)
        composeRule.onNodeWithText("Geralt z Rivii").assertExists()
        composeRule.onNodeWithText("Rozdz. 1").assertExists()
        composeRule.onNodeWithText("Rozdz. 4").assertExists()

        // Filter by category pill "Frakcja"
        composeRule.onNodeWithText("Frakcja").performScrollTo().performClick()
        composeRule.onNodeWithText("Loża Czarodziejek").assertExists()
        composeRule.onNodeWithText("Geralt z Rivii").assertDoesNotExist()
        composeRule.onNodeWithText("Kaer Morhen").assertDoesNotExist()

        // Reset filter with "Wszystkie"
        composeRule.onNodeWithText("Wszystkie").performClick()
        composeRule.onNodeWithText("Sihil").assertExists()

        // Filter by search bar query
        composeRule.onNodeWithContentDescription("Szukaj postaci, frakcji, miejsc...")
            .performTextInput("Twierdza")
        composeRule.onNodeWithText("Kaer Morhen").assertExists()
        composeRule.onNodeWithText("Sihil").assertDoesNotExist()

        // Edit opens editor pre-populated and saves with existingId
        composeRule.onNodeWithContentDescription("Edytuj Kaer Morhen").performClick()
        composeRule.onNodeWithText("EDYTUJ WPIS").assertExists()
        composeRule.onNodeWithText("Zapisz").assertIsEnabled().performClick()
        assertEquals(3L, savedExistingId)
        assertEquals("Kaer Morhen", savedName)

        // Delete button triggers callback
        composeRule.onNodeWithContentDescription("Usuń Kaer Morhen").performClick()
        assertEquals(3L, deletedId)
    }

    @Test
    fun panelAutoOpensEditorWhenInitialPrefillNameIsProvided() {
        var savedName = ""
        var savedChapter = -1
        var savedCategory = ""

        composeRule.setContent {
            LibrariumTheme(dark = false, palette = 1) {
                Surface {
                    DramatisPersonaePanel(
                        bookTitle = "Hobbit",
                        entries = emptyList(),
                        currentChapter = 4,
                        onSaveEntry = { _, name, category, _, _, firstChapter ->
                            savedName = name
                            savedCategory = category
                            savedChapter = firstChapter
                        },
                        onDeleteEntry = {},
                        initialPrefillName = "Bilbo Baggins"
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("NOWY WPIS").assertExists()
        composeRule.onNodeWithText("Rozdz. 5").assertExists()
        composeRule.onNodeWithText("Zapisz").performScrollTo().performClick()

        assertEquals("Bilbo Baggins", savedName)
        assertEquals("character", savedCategory)
        assertEquals(4, savedChapter)
    }
}
