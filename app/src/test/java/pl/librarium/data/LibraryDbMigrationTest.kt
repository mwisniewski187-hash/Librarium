package pl.librarium.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LibraryDbMigrationTest {
    @Test fun migrationFromV4PreservesBooksAndReadingHistory() {
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase("librarium.db")
        val oldDb = context.openOrCreateDatabase("librarium.db", Context.MODE_PRIVATE, null)
        oldDb.execSQL("""CREATE TABLE books (
            id TEXT PRIMARY KEY, title TEXT NOT NULL, author TEXT NOT NULL,
            path TEXT NOT NULL, format TEXT NOT NULL, added_at INTEGER NOT NULL,
            chapter INTEGER NOT NULL DEFAULT 0, scroll_y INTEGER NOT NULL DEFAULT 0,
            pdf_page INTEGER NOT NULL DEFAULT 0, last_read_at INTEGER NOT NULL DEFAULT 0,
            checksum TEXT)""")
        oldDb.execSQL("""INSERT INTO books(id,title,author,path,format,added_at,last_read_at)
            VALUES ('old-book','Zachowana książka','Autor','/test.epub','epub',123,456)""")
        oldDb.version = 4
        oldDb.close()

        LibraryDb(context).use { db ->
            assertEquals(1, db.allBooks().size)
            assertEquals("Zachowana książka", db.allBooks().first().title)
            assertEquals("", db.allBooks().first().series)
            assertTrue(db.updateBookExtras("old-book", "Trylogia", 2.0,
                listOf("Fantastyka", "Klasyka", "fantastyka")))
            assertEquals("Trylogia", db.allBooks().first().series)
            assertEquals(2.0, db.allBooks().first().seriesIndex, 0.0001)
            assertEquals(setOf("Fantastyka", "Klasyka"), db.bookTags()["old-book"]!!.toSet())
            assertEquals(ReadingStatus.READING, db.readingStatuses()["old-book"])
            val shelfId = db.createCollection(" Literatura ")
            db.setBookInCollection("old-book", shelfId, true)
            assertEquals(1, db.collections().single().bookCount)
            assertEquals("Literatura", db.collections().single().name)
            assertEquals(1, db.collectionMemberships().size)
            db.setReadingStatus("old-book", ReadingStatus.FINISHED)
            assertEquals(ReadingStatus.FINISHED, db.readingStatuses()["old-book"])
            // Revisiting a finished book must preserve its finished state.
            db.updateEpubPosition("old-book", 2, 130)
            assertEquals(ReadingStatus.FINISHED, db.readingStatuses()["old-book"])
            assertEquals(2, db.allBooks().first().chapter)
            db.deleteCollection(shelfId)
            assertEquals(1, db.allBooks().size) // Deleting a shelf never deletes a book.
        }
        context.deleteDatabase("librarium.db")
    }

    @Test fun newDatabaseSupportsMultipleShelvesPerBook() {
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase("librarium.db")
        LibraryDb(context).use { db ->
            val source = File(context.cacheDir, "sample-library-test.epub").apply { writeText("sample") }
            val b = LocalBook(id="new-book",title="Test",author="",filePath=source.absolutePath,format="epub")
            db.insert(b)
            assertTrue(db.updateBookMetadata(b.id, "  Poprawiony tytuł  ", "Nowy autor"))
            assertEquals("Poprawiony tytuł", db.allBooks().single().title)
            assertEquals("Nowy autor", db.allBooks().single().author)
            assertFalse(db.updateBookMetadata(b.id, "  ", "Autor"))
            assertEquals("Poprawiony tytuł", db.allBooks().single().title)
            val a = db.createCollection("Czytane")
            val c = db.createCollection("Kryminały")
            db.setBookInCollection(b.id, a, true)
            db.setBookInCollection(b.id, c, true)
            db.setBookInCollection(b.id, a, true) // Idempotent membership
            assertEquals(2, db.collectionMemberships().size)
            assertTrue(db.updateBookExtras(b.id, "Seria", 3.0,
                listOf("Naukowe", "Do powtórki")))
            assertEquals(2, db.bookTags()[b.id]!!.size)
            db.addBookmark(b.id, 2, -4, "  Rozdział 3, strona 4  ", .48f)
            val bookmark = db.bookmarks(b.id).single()
            assertFalse(db.renameBookmark(bookmark.id, b.id, "   "))
            assertFalse(db.renameBookmark(bookmark.id, "another-book", "Ważne"))
            assertTrue(db.renameBookmark(bookmark.id, b.id, "  Ważna scena  "))
            val renamed = db.bookmarks(b.id).single()
            assertEquals("Ważna scena", renamed.label)
            assertEquals(2, renamed.chapter)
            assertEquals(-4, renamed.scrollY)
            assertEquals(.48f, renamed.fraction!!, .0001f)
            assertFalse(db.deleteBookmark(bookmark.id, "wrong-book"))
            assertTrue(db.deleteBookmark(bookmark.id, b.id))
            assertTrue(db.bookmarks(b.id).isEmpty())
            assertFalse(db.deleteBookmark(bookmark.id, b.id))
            assertTrue(db.updateReaderNote(12345678, b.id, "Zmiana") == false)
            db.addReaderNote(b.id, 0, .35f, "Przykładowy cytat", "Test", "rose")
            assertEquals("rose", db.readerNotes(b.id).single().highlightColor)
            assertTrue(db.setNoteColor(db.readerNotes(b.id).single().id,b.id,"mint"))
            assertEquals("mint",db.readerNotes(b.id).single().highlightColor)
            assertFalse(db.setNoteColor(db.readerNotes(b.id).single().id,b.id,"unknown"))
            db.deleteBook(b)
            assertTrue(db.bookTags()[b.id].isNullOrEmpty())
            assertTrue(db.collectionMemberships().isEmpty())
            assertTrue(source.exists()) // External files must never be deleted by library cleanup.
            assertEquals(2, db.collections().size)
        }
        context.deleteDatabase("librarium.db")
    }
}
