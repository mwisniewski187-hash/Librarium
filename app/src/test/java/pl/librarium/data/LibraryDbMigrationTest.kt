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

    @Test fun migrationFromV9ToV10AddsReviewsAndWishlistWithoutDataLoss() {
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase("librarium.db")
        val oldDb = context.openOrCreateDatabase("librarium.db", Context.MODE_PRIVATE, null)
        oldDb.execSQL("""CREATE TABLE books (
            id TEXT PRIMARY KEY, title TEXT NOT NULL, author TEXT NOT NULL,
            path TEXT NOT NULL, format TEXT NOT NULL, added_at INTEGER NOT NULL,
            chapter INTEGER NOT NULL DEFAULT 0, scroll_y INTEGER NOT NULL DEFAULT 0,
            pdf_page INTEGER NOT NULL DEFAULT 0, last_read_at INTEGER NOT NULL DEFAULT 0,
            checksum TEXT, reading_status TEXT NOT NULL DEFAULT 'PLANNED',
            series TEXT NOT NULL DEFAULT '', series_index REAL NOT NULL DEFAULT 0)""")
        oldDb.execSQL("""CREATE TABLE bookmarks (
            id INTEGER PRIMARY KEY AUTOINCREMENT, book_id TEXT NOT NULL,
            chapter INTEGER NOT NULL, scroll_y INTEGER NOT NULL, label TEXT NOT NULL,
            fraction REAL)""")
        oldDb.execSQL("CREATE UNIQUE INDEX idx_books_checksum ON books(checksum)")
        oldDb.execSQL("""CREATE TABLE reading_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT,
            book_id TEXT NOT NULL, seconds INTEGER NOT NULL, started_at INTEGER NOT NULL)""")
        oldDb.execSQL("""CREATE TABLE reader_notes (
            id INTEGER PRIMARY KEY AUTOINCREMENT, book_id TEXT NOT NULL, chapter INTEGER NOT NULL,
            fraction REAL NOT NULL, quote TEXT NOT NULL, comment TEXT NOT NULL,
            created_at INTEGER NOT NULL, highlight_color TEXT NOT NULL DEFAULT 'yellow')""")
        oldDb.execSQL("""CREATE TABLE collections (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            name TEXT NOT NULL COLLATE NOCASE UNIQUE,
            created_at INTEGER NOT NULL)""")
        oldDb.execSQL("""CREATE TABLE collection_books (
            collection_id INTEGER NOT NULL,
            book_id TEXT NOT NULL,
            PRIMARY KEY (collection_id, book_id))""")
        oldDb.execSQL("""CREATE TABLE book_tags (
            book_id TEXT NOT NULL, tag TEXT NOT NULL COLLATE NOCASE,
            PRIMARY KEY (book_id, tag))""")
        oldDb.execSQL("CREATE TABLE dictionary_entries (term TEXT PRIMARY KEY COLLATE NOCASE, definition TEXT NOT NULL)")
        oldDb.execSQL("""CREATE TABLE vocab_flashcards (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            term TEXT NOT NULL COLLATE NOCASE UNIQUE,
            definition TEXT NOT NULL,
            book_title TEXT NOT NULL DEFAULT '',
            mastery INTEGER NOT NULL DEFAULT 0,
            next_review_at INTEGER NOT NULL DEFAULT 0,
            created_at INTEGER NOT NULL)""")
        oldDb.execSQL("""INSERT INTO books(id,title,author,path,format,added_at,last_read_at,reading_status)
            VALUES ('v9-book','Lalka','Bolesław Prus','/lalka.epub','epub',100,200,'FINISHED')""")
        oldDb.execSQL("""INSERT INTO books(id,title,author,path,format,added_at,last_read_at,reading_status)
            VALUES ('v9-book-2','Pan Tadeusz','Adam Mickiewicz','/pt.epub','epub',101,201,'READING')""")
        oldDb.version = 9
        oldDb.close()

        LibraryDb(context).use { db ->
            assertEquals(LibraryDb.DB_VERSION, db.readableDatabase.version)
            assertEquals(2, db.allBooks().size)

            db.saveBookReview("v9-book", 5, "  Wspaniała powieść o Warszawie  ", 123456789L)
            val saved = db.bookReview("v9-book")
            assertNotNull(saved)
            assertEquals(5, saved!!.rating)
            assertEquals("Wspaniała powieść o Warszawie", saved.review)
            assertEquals(123456789L, saved.finishedAt)

            // Updating existing review replaces cleanly and clamps out-of-range rating.
            db.saveBookReview("v9-book", 9, "Korekta recenzji", 223456789L)
            assertEquals(5, db.bookReview("v9-book")!!.rating)
            assertEquals("Korekta recenzji", db.bookReview("v9-book")!!.review)

            db.saveBookReview("v9-book-2", 4, "Klasyka epopei", 333456789L)
            val allReviews = db.allBookReviews()
            assertEquals(2, allReviews.size)
            assertEquals(4, allReviews["v9-book-2"]?.rating)

            // Deleting a book removes its review while leaving other reviews intact.
            val bookToDelete = db.allBooks().first { it.id == "v9-book" }
            db.deleteBook(bookToDelete)
            assertNull(db.bookReview("v9-book"))
            assertEquals(1, db.allBookReviews().size)

            // Catalog wishlist CRUD & case-insensitive deduplication
            val firstId = db.addToWishlist("Quo Vadis", "Henryk Sienkiewicz", "epub", "Wolne Lektury")
            assertTrue(firstId > 0L)
            val duplicateId = db.addToWishlist("quo vadis", "HENRYK SIENKIEWICZ", "pdf", "OPDS")
            assertEquals(firstId, duplicateId)
            assertEquals(1, db.wishlistItems().size)
            assertEquals(-1L, db.addToWishlist("   "))

            val secondId = db.addToWishlist("Krzyżacy", "Henryk Sienkiewicz", "epub", "Gutenberg")
            assertTrue(secondId > firstId)
            assertEquals(2, db.wishlistItems().size)

            assertTrue(db.removeWishlistItem(firstId))
            assertFalse(db.removeWishlistItem(firstId))
            assertEquals("Krzyżacy", db.wishlistItems().single().title)
        }
        context.deleteDatabase("librarium.db")
    }

    @Test fun v4MigrationAlsoCreatesV10Tables() {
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
            VALUES ('v4-book','Solaris','Stanisław Lem','/solaris.epub','epub',10,20)""")
        oldDb.version = 4
        oldDb.close()

        LibraryDb(context).use { db ->
            assertEquals(LibraryDb.DB_VERSION, db.readableDatabase.version)
            db.saveBookReview("v4-book", 5, "Arcydzieło SF", 555L)
            assertEquals(1, db.allBookReviews().size)
            val wishId = db.addToWishlist("Niezwyciężony", "Stanisław Lem", "epub", "Katalog")
            assertTrue(wishId > 0L)
            assertEquals(1, db.wishlistItems().size)
        }
        context.deleteDatabase("librarium.db")
    }

    @Test fun migrationFromV10ToV11AddsBookCharactersWithoutDataLoss() {
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase("librarium.db")
        val oldDb = context.openOrCreateDatabase("librarium.db", Context.MODE_PRIVATE, null)
        oldDb.execSQL("""CREATE TABLE books (
            id TEXT PRIMARY KEY, title TEXT NOT NULL, author TEXT NOT NULL,
            path TEXT NOT NULL, format TEXT NOT NULL, added_at INTEGER NOT NULL,
            chapter INTEGER NOT NULL DEFAULT 0, scroll_y INTEGER NOT NULL DEFAULT 0,
            pdf_page INTEGER NOT NULL DEFAULT 0, last_read_at INTEGER NOT NULL DEFAULT 0,
            checksum TEXT, reading_status TEXT NOT NULL DEFAULT 'PLANNED',
            series TEXT NOT NULL DEFAULT '', series_index REAL NOT NULL DEFAULT 0)""")
        oldDb.execSQL("""CREATE TABLE bookmarks (
            id INTEGER PRIMARY KEY AUTOINCREMENT, book_id TEXT NOT NULL,
            chapter INTEGER NOT NULL, scroll_y INTEGER NOT NULL, label TEXT NOT NULL,
            fraction REAL)""")
        oldDb.execSQL("CREATE UNIQUE INDEX idx_books_checksum ON books(checksum)")
        oldDb.execSQL("""CREATE TABLE reading_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT,
            book_id TEXT NOT NULL, seconds INTEGER NOT NULL, started_at INTEGER NOT NULL)""")
        oldDb.execSQL("""CREATE TABLE reader_notes (
            id INTEGER PRIMARY KEY AUTOINCREMENT, book_id TEXT NOT NULL, chapter INTEGER NOT NULL,
            fraction REAL NOT NULL, quote TEXT NOT NULL, comment TEXT NOT NULL,
            created_at INTEGER NOT NULL, highlight_color TEXT NOT NULL DEFAULT 'yellow')""")
        oldDb.execSQL("""CREATE TABLE collections (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            name TEXT NOT NULL COLLATE NOCASE UNIQUE,
            created_at INTEGER NOT NULL)""")
        oldDb.execSQL("""CREATE TABLE collection_books (
            collection_id INTEGER NOT NULL,
            book_id TEXT NOT NULL,
            PRIMARY KEY (collection_id, book_id))""")
        oldDb.execSQL("""CREATE TABLE book_tags (
            book_id TEXT NOT NULL, tag TEXT NOT NULL COLLATE NOCASE,
            PRIMARY KEY (book_id, tag))""")
        oldDb.execSQL("CREATE TABLE dictionary_entries (term TEXT PRIMARY KEY COLLATE NOCASE, definition TEXT NOT NULL)")
        oldDb.execSQL("""CREATE TABLE vocab_flashcards (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            term TEXT NOT NULL COLLATE NOCASE UNIQUE,
            definition TEXT NOT NULL,
            book_title TEXT NOT NULL DEFAULT '',
            mastery INTEGER NOT NULL DEFAULT 0,
            next_review_at INTEGER NOT NULL DEFAULT 0,
            created_at INTEGER NOT NULL)""")
        oldDb.execSQL("""CREATE TABLE book_reviews (
            book_id TEXT PRIMARY KEY,
            rating INTEGER NOT NULL DEFAULT 0,
            review TEXT NOT NULL DEFAULT '',
            finished_at INTEGER NOT NULL DEFAULT 0)""")
        oldDb.execSQL("""CREATE TABLE catalog_wishlist (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL,
            author TEXT NOT NULL DEFAULT '',
            format TEXT NOT NULL DEFAULT '',
            source_hint TEXT NOT NULL DEFAULT '',
            created_at INTEGER NOT NULL,
            UNIQUE(title COLLATE NOCASE, author COLLATE NOCASE))""")
        oldDb.execSQL("""INSERT INTO books(id,title,author,path,format,added_at,last_read_at,reading_status)
            VALUES ('v10-book','Wiedźmin','Andrzej Sapkowski','/wiedzmin.epub','epub',100,200,'READING')""")
        oldDb.execSQL("""INSERT INTO book_reviews(book_id,rating,review,finished_at)
            VALUES ('v10-book',5,'Świetne opowiadania',300)""")
        oldDb.execSQL("""INSERT INTO catalog_wishlist(title,author,format,source_hint,created_at)
            VALUES ('Sezon Burz','Andrzej Sapkowski','epub','Katalog',400)""")
        oldDb.version = 10
        oldDb.close()

        LibraryDb(context).use { db ->
            assertEquals(11, db.readableDatabase.version)
            assertEquals(1, db.allBooks().size)
            assertEquals("Wiedźmin", db.allBooks().single().title)
            assertEquals(5, db.bookReview("v10-book")?.rating)
            assertEquals("Sezon Burz", db.wishlistItems().single().title)
            assertEquals(0, db.characterCountForBook("v10-book"))

            val geraltId = db.upsertCharacter(
                bookId = "v10-book",
                name = "Geralt z Rivii",
                category = "character",
                description = "Biały Wilk",
                emblemColor = 7,
                firstChapter = 0
            )
            assertTrue(geraltId > 0L)
            assertEquals(1, db.characterCountForBook("v10-book"))
            assertEquals(1, db.allCharactersSnapshot().size)
            assertEquals("Geralt z Rivii", db.charactersForBook("v10-book").single().name)

            val book = db.allBooks().single()
            db.deleteBook(book)
            assertEquals(0, db.characterCountForBook("v10-book"))
            assertTrue(db.allCharactersSnapshot().isEmpty())
        }
        context.deleteDatabase("librarium.db")
    }

    @Test fun duplicateDetectionStripsPolishDiacriticsPunctuationAndHandlesOptionalAuthor() {
        assertEquals("zolcgeslajazntomi", LibraryDb.normalizeKey("Żółć gęślą jaźń — tom I!"))
        assertEquals("lodzpodwodnawyd2", LibraryDb.normalizeKey("Łódź, Podwodna: (Wyd. 2)"))
        assertEquals(
            LibraryDb.normalizeKey("Łódź, Podwodna — Wyd. 2!"),
            LibraryDb.normalizeKey("Lodz Podwodna (Wyd 2)")
        )
        assertNotEquals(
            LibraryDb.normalizeKey("Dziady cz. 2"),
            LibraryDb.normalizeKey("Dziady cz. 3")
        )
        assertEquals("", LibraryDb.normalizeKey("   ---   "))

        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase("librarium.db")
        LibraryDb(context).use { db ->
            val books = listOf(
                LocalBook(
                    id = "b1",
                    title = "Zażółć gęślą jaźń: Kronika",
                    author = "Łukasz Żółtko",
                    filePath = "/tmp/b1.epub",
                    format = "epub"
                ),
                LocalBook(
                    id = "b2",
                    title = "Anonimowy Rękopis",
                    author = "",
                    filePath = "/tmp/b2.epub",
                    format = "epub"
                )
            )
            books.forEach { db.insert(it) }

            // Exact match ignoring Polish diacritics (including ł/Ł), punctuation, case and whitespace
            val matched = db.findDuplicateBook("  zazolc gesla jazn - kronika! ", "Lukasz Zoltko")
            assertNotNull(matched)
            assertEquals("b1", matched!!.id)

            // Optional blank author matches title
            val matchedNoAuthor = LibraryDb.findDuplicateBook(books, "Zazolc, Gesla Jazn: Kronika", "")
            assertNotNull(matchedNoAuthor)
            assertEquals("b1", matchedNoAuthor!!.id)

            // Existing book without stored author matches query with author
            val matchedAuthorlessBook = db.findDuplicateBook("Anonimowy Rekopis", "Nieznany Skryba")
            assertNotNull(matchedAuthorlessBook)
            assertEquals("b2", matchedAuthorlessBook!!.id)

            // Conflicting non-blank authors do NOT falsely match
            assertNull(db.findDuplicateBook("Zażółć gęślą jaźń: Kronika", "Adam Mickiewicz"))
            assertNull(db.findDuplicateBook("", "Łukasz Żółtko"))
        }
        context.deleteDatabase("librarium.db")
    }
}
