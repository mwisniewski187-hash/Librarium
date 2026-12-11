package pl.librarium.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.database.sqlite.transaction
import java.text.Normalizer
import java.util.Locale

data class LocalBook(
    val id: String,
    val title: String,
    val author: String,
    val filePath: String,
    val format: String,
    val addedAt: Long = System.currentTimeMillis(),
    val chapter: Int = 0,
    val scrollY: Int = 0,
    val pdfPage: Int = 0,
    val lastReadAt: Long = 0L,
    val checksum: String? = null,
    val series: String = "",
    val seriesIndex: Double = 0.0
)

data class BookCollection(val id: Long, val name: String, val bookCount: Int)
data class BookShelfEntry(val bookId: String, val collectionId: Long)
enum class ReadingStatus(val label: String) {
    PLANNED("Do przeczytania"),
    READING("Czytam"),
    FINISHED("Przeczytane");
    companion object {
        fun parse(raw: String?): ReadingStatus =
            entries.firstOrNull { it.name == raw } ?: PLANNED
    }
}

data class Bookmark(val id: Long, val bookId: String, val chapter: Int, val scrollY: Int, val label: String, val fraction: Float? = null)

/** EPUB marginal notes are stored locally with reflow-safe chapter fractions. */
data class ReaderNote(
    val id: Long, val bookId: String, val chapter: Int, val fraction: Float,
    val quote: String, val comment: String, val createdAt: Long,
    val highlightColor: String = "yellow"
)

/** Device-local vocabulary flashcard with spaced-repetition review state. */
data class VocabFlashcard(
    val id: Long,
    val term: String,
    val definition: String,
    val bookTitle: String = "",
    val mastery: Int = 0,
    val nextReviewAt: Long = 0L,
    val createdAt: Long = 0L
)

/** SM-2 spaced-repetition self-assessment grade for vocabulary flashcards. */
enum class FlashcardReviewGrade(val id: Int, val labelPl: String) {
    AGAIN(0, "Powtórz"),
    HARD(1, "Trudne"),
    GOOD(2, "Dobre"),
    EASY(3, "Łatwe")
}

/** Local rating and chronicle note recorded when a book is completed. */
data class BookReview(
    val bookId: String,
    val rating: Int,
    val review: String,
    val finishedAt: Long
)

/** Book saved from an online catalog to the reader's local wishlist. */
data class CatalogWishlistItem(
    val id: Long,
    val title: String,
    val author: String,
    val format: String,
    val sourceHint: String,
    val createdAt: Long
)

/** Book-scoped character, faction, location, or artifact entry in Dramatis Personae. */
data class BookCharacterEntry(
    val id: Long,
    val bookId: String,
    val name: String,
    val category: String,
    val description: String,
    val emblemColor: Int,
    val firstChapter: Int,
    val updatedAt: Long
)

class LibraryDb(context: Context) : SQLiteOpenHelper(context, "librarium.db", null, DB_VERSION) {
    private val contextFilesDir = context.applicationContext.filesDir
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE books (
            id TEXT PRIMARY KEY, title TEXT NOT NULL, author TEXT NOT NULL,
            path TEXT NOT NULL, format TEXT NOT NULL, added_at INTEGER NOT NULL,
            chapter INTEGER NOT NULL DEFAULT 0, scroll_y INTEGER NOT NULL DEFAULT 0,
            pdf_page INTEGER NOT NULL DEFAULT 0, last_read_at INTEGER NOT NULL DEFAULT 0,
            checksum TEXT, reading_status TEXT NOT NULL DEFAULT 'PLANNED',
            series TEXT NOT NULL DEFAULT '', series_index REAL NOT NULL DEFAULT 0)""")
        db.execSQL("""CREATE TABLE bookmarks (
            id INTEGER PRIMARY KEY AUTOINCREMENT, book_id TEXT NOT NULL,
            chapter INTEGER NOT NULL, scroll_y INTEGER NOT NULL, label TEXT NOT NULL,
            fraction REAL)""")
        db.execSQL("CREATE UNIQUE INDEX idx_books_checksum ON books(checksum)")
        db.execSQL("""CREATE TABLE reading_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT,
            book_id TEXT NOT NULL, seconds INTEGER NOT NULL, started_at INTEGER NOT NULL)""")
        db.execSQL("""CREATE TABLE reader_notes (
            id INTEGER PRIMARY KEY AUTOINCREMENT, book_id TEXT NOT NULL, chapter INTEGER NOT NULL,
            fraction REAL NOT NULL, quote TEXT NOT NULL, comment TEXT NOT NULL,
            created_at INTEGER NOT NULL, highlight_color TEXT NOT NULL DEFAULT 'yellow')""")
        createCollections(db)
        createBookTags(db)
        createDictionary(db)
        createVocabFlashcards(db)
        createBookReviews(db)
        createCatalogWishlist(db)
        createBookCharacters(db)
    }

    private fun createBookCharacters(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS book_characters (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            book_id TEXT NOT NULL,
            name TEXT NOT NULL,
            category TEXT NOT NULL DEFAULT 'character',
            description TEXT NOT NULL DEFAULT '',
            emblem_color INTEGER NOT NULL DEFAULT 0,
            first_chapter INTEGER NOT NULL DEFAULT 0,
            updated_at INTEGER NOT NULL)""")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_book_characters_book ON book_characters(book_id)")
    }

    private fun createBookReviews(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS book_reviews (
            book_id TEXT PRIMARY KEY,
            rating INTEGER NOT NULL DEFAULT 0,
            review TEXT NOT NULL DEFAULT '',
            finished_at INTEGER NOT NULL DEFAULT 0)""")
    }

    private fun createCatalogWishlist(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS catalog_wishlist (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL,
            author TEXT NOT NULL DEFAULT '',
            format TEXT NOT NULL DEFAULT '',
            source_hint TEXT NOT NULL DEFAULT '',
            created_at INTEGER NOT NULL,
            UNIQUE(title COLLATE NOCASE, author COLLATE NOCASE))""")
    }

    private fun createVocabFlashcards(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS vocab_flashcards (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            term TEXT NOT NULL COLLATE NOCASE UNIQUE,
            definition TEXT NOT NULL,
            book_title TEXT NOT NULL DEFAULT '',
            mastery INTEGER NOT NULL DEFAULT 0,
            next_review_at INTEGER NOT NULL DEFAULT 0,
            created_at INTEGER NOT NULL)""")
    }

    private fun createDictionary(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS dictionary_entries (term TEXT PRIMARY KEY COLLATE NOCASE, definition TEXT NOT NULL)")
    }

    private fun createBookTags(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS book_tags (
            book_id TEXT NOT NULL, tag TEXT NOT NULL COLLATE NOCASE,
            PRIMARY KEY (book_id, tag))""")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_book_tags_tag ON book_tags(tag)")
    }

    private fun createCollections(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS collections (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            name TEXT NOT NULL COLLATE NOCASE UNIQUE,
            created_at INTEGER NOT NULL)""")
        db.execSQL("""CREATE TABLE IF NOT EXISTS collection_books (
            collection_id INTEGER NOT NULL,
            book_id TEXT NOT NULL,
            PRIMARY KEY (collection_id, book_id))""")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_collection_books_book ON collection_books(book_id)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE books ADD COLUMN checksum TEXT")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_books_checksum ON books(checksum)")
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE bookmarks ADD COLUMN fraction REAL")
            db.execSQL("""CREATE TABLE IF NOT EXISTS reading_sessions (
                id INTEGER PRIMARY KEY AUTOINCREMENT, book_id TEXT NOT NULL,
                seconds INTEGER NOT NULL, started_at INTEGER NOT NULL)""")
        }
        if (oldVersion < 4) {
            db.execSQL("""CREATE TABLE IF NOT EXISTS reader_notes (
                id INTEGER PRIMARY KEY AUTOINCREMENT, book_id TEXT NOT NULL, chapter INTEGER NOT NULL,
                fraction REAL NOT NULL, quote TEXT NOT NULL, comment TEXT NOT NULL, created_at INTEGER NOT NULL)""")
        }
        if (oldVersion < 5) {
            db.execSQL("ALTER TABLE books ADD COLUMN reading_status TEXT NOT NULL DEFAULT 'PLANNED'")
            // Preserve progress of books opened in previous versions.
            db.execSQL("UPDATE books SET reading_status = 'READING' WHERE last_read_at > 0")
            createCollections(db)
        }
        if (oldVersion < 6) {
            db.execSQL("ALTER TABLE books ADD COLUMN series TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE books ADD COLUMN series_index REAL NOT NULL DEFAULT 0")
            createBookTags(db)
        }
        if (oldVersion < 7) {
            db.execSQL("""CREATE TABLE IF NOT EXISTS reader_notes (
                id INTEGER PRIMARY KEY AUTOINCREMENT, book_id TEXT NOT NULL, chapter INTEGER NOT NULL,
                fraction REAL NOT NULL, quote TEXT NOT NULL, comment TEXT NOT NULL, created_at INTEGER NOT NULL)""")
            db.execSQL("ALTER TABLE reader_notes ADD COLUMN highlight_color TEXT NOT NULL DEFAULT 'yellow'")
        }
        if (oldVersion < 8) createDictionary(db)
        if (oldVersion < 9) createVocabFlashcards(db)
        if (oldVersion < 10) {
            createBookReviews(db)
            createCatalogWishlist(db)
        }
        if (oldVersion < 11) {
            createBookCharacters(db)
        }
    }

    fun allBooks(): List<LocalBook> = readableDatabase.rawQuery(
        "SELECT * FROM books ORDER BY CASE WHEN last_read_at > 0 THEN 0 ELSE 1 END, last_read_at DESC, added_at DESC", null
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(LocalBook(
                c.getString(c.getColumnIndexOrThrow("id")),
                c.getString(c.getColumnIndexOrThrow("title")),
                c.getString(c.getColumnIndexOrThrow("author")),
                c.getString(c.getColumnIndexOrThrow("path")),
                c.getString(c.getColumnIndexOrThrow("format")),
                c.getLong(c.getColumnIndexOrThrow("added_at")),
                c.getInt(c.getColumnIndexOrThrow("chapter")),
                c.getInt(c.getColumnIndexOrThrow("scroll_y")),
                c.getInt(c.getColumnIndexOrThrow("pdf_page")),
                c.getLong(c.getColumnIndexOrThrow("last_read_at")),
                c.getString(c.getColumnIndexOrThrow("checksum")),
                c.getString(c.getColumnIndexOrThrow("series")),
                c.getDouble(c.getColumnIndexOrThrow("series_index"))
            ))
        }
    }

    fun hasChecksum(sha256: String): Boolean = readableDatabase.rawQuery(
        "SELECT 1 FROM books WHERE checksum=? LIMIT 1", arrayOf(sha256)
    ).use { it.moveToFirst() }

    fun insert(book: LocalBook) {
        val v = ContentValues().apply {
            put("id", book.id); put("title", book.title); put("author", book.author)
            put("path", book.filePath); put("format", book.format)
            put("added_at", book.addedAt); put("chapter", book.chapter)
            put("scroll_y", book.scrollY); put("pdf_page", book.pdfPage)
            put("last_read_at", book.lastReadAt); put("checksum", book.checksum)
            put("series", book.series); put("series_index", book.seriesIndex)
        }
        writableDatabase.insertOrThrow("books", null, v)
    }

    /** Change imported metadata without modifying the original EPUB/PDF or reading history. */
    fun updateBookMetadata(bookId: String, title: String, author: String): Boolean {
        val cleanTitle = title.trim()
        val cleanAuthor = author.trim()
        if (cleanTitle.isEmpty() || cleanTitle.length > 200 || cleanAuthor.length > 200) return false
        val values = ContentValues().apply {
            put("title", cleanTitle)
            put("author", cleanAuthor)
        }
        return writableDatabase.update("books", values, "id=?", arrayOf(bookId)) == 1
    }

    fun bookTags(): Map<String, List<String>> =
        readableDatabase.rawQuery(
            "SELECT book_id, tag FROM book_tags ORDER BY tag COLLATE NOCASE", null
        ).use { cursor ->
            buildMap<String, MutableList<String>> {
                while (cursor.moveToNext()) {
                    val bookId = cursor.getString(0)
                    getOrPut(bookId) { mutableListOf() }.add(cursor.getString(1))
                }
            }
        }

    fun updateBookExtras(bookId: String, series: String, seriesIndex: Double, tags: List<String>): Boolean {
        val cleanSeries = series.trim().take(200)
        val cleanIndex = seriesIndex.takeIf { it.isFinite() && it in 0.0..99999.0 } ?: return false
        val cleanTags = tags.map { it.trim() }.filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(java.util.Locale.ROOT) }
        if (tags.size > 30 || cleanTags.size > 20 || cleanTags.any { it.length > 60 }) return false
        val sql = writableDatabase
        var updated = false
        sql.transaction {
            val changed = update("books", ContentValues().apply {
                put("series", cleanSeries)
                put("series_index", cleanIndex)
            }, "id=?", arrayOf(bookId))
            if (changed != 1) return@transaction
            delete("book_tags", "book_id=?", arrayOf(bookId))
            for (tag in cleanTags) insertOrThrow("book_tags", null, ContentValues().apply {
                put("book_id", bookId); put("tag", tag)
            })
            updated = true
        }
        return updated
    }

    /** Local UTF-8 TSV term[TAB]definition import; never sends dictionary queries online. */
    fun importDictionary(input: java.io.InputStream): Int {
        var size = 0L
        var count = 0
        val database = writableDatabase
        database.transaction {
            input.bufferedReader(Charsets.UTF_8).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    size += line.length.toLong() * 2
                    if (size > 12_000_000L || count > 60_000)
                        throw java.io.IOException("Słownik za duży: maksymalnie 12 MB i 60 000 haseł")
                    val delimiter = line.indexOf('\t')
                    if (delimiter <= 0) continue
                    val term = line.substring(0, delimiter).trim().take(120)
                        .lowercase(java.util.Locale.forLanguageTag("pl"))
                    val definition = line.substring(delimiter + 1).trim().take(1800)
                    if (term.isBlank() || definition.isBlank()) continue
                    database.insertWithOnConflict(
                        "dictionary_entries", null, ContentValues().apply {
                            put("term", term)
                            put("definition", definition)
                        }, SQLiteDatabase.CONFLICT_REPLACE
                    )
                    count++
                }
            }
        }
        return count
    }

    fun defineOffline(term: String): String? {
        val clean = term.trim().lowercase(java.util.Locale.forLanguageTag("pl"))
        if (clean.length !in 1..120) return null
        return readableDatabase.rawQuery(
            "SELECT definition FROM dictionary_entries WHERE term=? LIMIT 1", arrayOf(clean)
        ).use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }

    fun lookupDictionary(word: String): String? = defineOffline(word)

    fun lookupDictionaryWithBuiltin(word: String): String? =
        defineOffline(word) ?: BuiltinOfflineLexicon.lookup(word)

    fun dictionarySize(): Int = readableDatabase.rawQuery(
        "SELECT COUNT(*) FROM dictionary_entries", null
    ).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }

    fun updateEpubPosition(bookId: String, chapter: Int, scroll: Int) {
        val v = ContentValues().apply {
            put("chapter", chapter); put("scroll_y", scroll.coerceAtLeast(0))
            put("last_read_at", System.currentTimeMillis())
        }
        writableDatabase.update("books", v, "id=?", arrayOf(bookId))
        writableDatabase.execSQL("UPDATE books SET reading_status='READING' WHERE id=? AND reading_status='PLANNED'",
            arrayOf(bookId))
    }

    fun updatePdfPage(bookId: String, page: Int) {
        val v = ContentValues().apply {
            put("pdf_page", page.coerceAtLeast(0)); put("last_read_at", System.currentTimeMillis())
        }
        writableDatabase.update("books", v, "id=?", arrayOf(bookId))
        writableDatabase.execSQL("UPDATE books SET reading_status='READING' WHERE id=? AND reading_status='PLANNED'",
            arrayOf(bookId))
    }

    fun addBookmark(bookId: String, chapter: Int, scroll: Int, label: String, fraction: Float? = null) {
        val v = ContentValues().apply {
            put("book_id", bookId); put("chapter", chapter)
            put("scroll_y", scroll); put("label", label); put("fraction", fraction)
        }
        writableDatabase.insert("bookmarks", null, v)
    }

    /** A renamed bookmark keeps its chapter and precise reading position. */
    fun renameBookmark(id: Long, bookId: String, label: String): Boolean {
        val clean = label.trim()
        if (clean.isEmpty() || clean.length > 120) return false
        return writableDatabase.update(
            "bookmarks",
            ContentValues().apply { put("label", clean) },
            "id=? AND book_id=?", arrayOf(id.toString(), bookId)
        ) == 1
    }

    /** Scope deletion to the owning book to avoid changing another book's marks. */
    fun deleteBookmark(id: Long, bookId: String): Boolean =
        writableDatabase.delete(
            "bookmarks", "id=? AND book_id=?", arrayOf(id.toString(), bookId)
        ) == 1

    fun bookmarks(bookId: String): List<Bookmark> = readableDatabase.rawQuery(
        "SELECT id, book_id, chapter, scroll_y, label, fraction FROM bookmarks WHERE book_id=? ORDER BY id DESC", arrayOf(bookId)
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(Bookmark(c.getLong(0), c.getString(1), c.getInt(2), c.getInt(3), c.getString(4), if (c.isNull(5)) null else c.getFloat(5)))
        }
    }

    fun addReaderNote(bookId: String, chapter: Int, fraction: Float, quote: String, comment: String,
                      highlightColor: String = "yellow") {
        if (quote.isBlank() && comment.isBlank()) return
        val values = ContentValues().apply {
            put("book_id", bookId)
            put("chapter", chapter.coerceAtLeast(0))
            put("fraction", fraction.coerceIn(0f, 1f))
            put("quote", quote.take(2000))
            put("comment", comment.take(4000))
            put("highlight_color", highlightColor.takeIf { it in listOf("yellow", "mint", "rose", "blue") } ?: "yellow")
            put("created_at", System.currentTimeMillis())
        }
        writableDatabase.insertOrThrow("reader_notes", null, values)
    }

    fun readerNotes(bookId: String): List<ReaderNote> = readableDatabase.rawQuery(
        "SELECT id, book_id, chapter, fraction, quote, comment, created_at, highlight_color FROM reader_notes WHERE book_id=? ORDER BY created_at DESC",
        arrayOf(bookId)
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(ReaderNote(c.getLong(0), c.getString(1),
                c.getInt(2), c.getFloat(3), c.getString(4), c.getString(5), c.getLong(6), c.getString(7)))
        }
    }

    fun updateReaderNote(noteId: Long, bookId: String, comment: String): Boolean =
        writableDatabase.update(
            "reader_notes", ContentValues().apply { put("comment", comment.take(4000)) },
            "id=? AND book_id=?", arrayOf(noteId.toString(), bookId)
        ) == 1

    fun setNoteColor(noteId: Long, bookId: String, color: String): Boolean {
        if (color !in listOf("yellow", "mint", "rose", "blue")) return false
        return writableDatabase.update("reader_notes", ContentValues().apply {
            put("highlight_color", color)
        }, "id=? AND book_id=?", arrayOf(noteId.toString(), bookId)) == 1
    }

    fun deleteReaderNote(noteId: Long) {
        writableDatabase.delete("reader_notes", "id=?", arrayOf(noteId.toString()))
    }

    fun logReadingSession(bookId: String, seconds: Int) {
        // Ignore accidental opens lasting less than five seconds.
        if (seconds < 5) return
        val values = ContentValues().apply {
            put("book_id", bookId); put("seconds", seconds.coerceAtMost(12 * 60 * 60))
            put("started_at", System.currentTimeMillis())
        }
        writableDatabase.insert("reading_sessions", null, values)
    }

    fun readingTimeSeconds(): Long = readableDatabase.rawQuery(
        "SELECT COALESCE(SUM(seconds),0) FROM reading_sessions", null
    ).use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }

    /** Recent reading in local calendar days, including days without activity. */
    fun dailyReadingSeconds(days: Int = 7, nowMillis: Long = System.currentTimeMillis()): List<Long> =
        readingSecondsWindow(days, 31, nowMillis)

    /** Annual reading history up to 365 days in local calendar days, for heatmap views. */
    fun yearlyReadingLogs(days: Int = 365, nowMillis: Long = System.currentTimeMillis()): List<Long> =
        readingSecondsWindow(days, 366, nowMillis)

    /** Alias for 365-day daily reading seconds window. */
    fun annualDailyReadingSeconds(days: Int = 365, nowMillis: Long = System.currentTimeMillis()): List<Long> =
        readingSecondsWindow(days, 366, nowMillis)

    private fun readingSecondsWindow(days: Int, maxDays: Int, nowMillis: Long): List<Long> {
        val count = days.coerceIn(1, maxDays)
        val zone = java.time.ZoneId.systemDefault()
        val today = java.time.Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val dates = (count - 1 downTo 0).map { today.minusDays(it.toLong()) }
        val result = dates.associateWith { 0L }.toMutableMap()
        val start = dates.first().atStartOfDay(zone).toInstant().toEpochMilli()
        readableDatabase.rawQuery(
            "SELECT started_at,seconds FROM reading_sessions WHERE started_at >= ? AND started_at <= ?",
            arrayOf(start.toString(), nowMillis.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val date = java.time.Instant.ofEpochMilli(cursor.getLong(0)).atZone(zone).toLocalDate()
                if (result.containsKey(date)) result[date] = (result[date] ?: 0L) + cursor.getLong(1).coerceAtLeast(0L)
            }
        }
        return dates.map { result[it] ?: 0L }
    }

    /** Reads all collections with counts. Book membership remains many-to-many. */
    fun collections(): List<BookCollection> = readableDatabase.rawQuery(
        """SELECT c.id,c.name,COUNT(m.book_id)
           FROM collections c LEFT JOIN collection_books m ON m.collection_id=c.id
           GROUP BY c.id,c.name ORDER BY c.name COLLATE NOCASE""", null
    ).use { c -> buildList {
        while (c.moveToNext()) add(BookCollection(c.getLong(0), c.getString(1), c.getInt(2)))
    } }

    fun collectionMemberships(): List<BookShelfEntry> = readableDatabase.rawQuery(
        "SELECT m.book_id,m.collection_id FROM collection_books m INNER JOIN books b ON m.book_id=b.id",
        null
    ).use { c -> buildList {
        while (c.moveToNext()) add(BookShelfEntry(c.getString(0), c.getLong(1)))
    } }

    fun createCollection(name: String): Long {
        val clean = name.trim().replace(Regex("\\s+"), " ").take(45)
        require(clean.length >= 2) { "Nazwa półki musi mieć przynajmniej 2 znaki." }
        val values = ContentValues().apply {
            put("name", clean)
            put("created_at", System.currentTimeMillis())
        }
        return writableDatabase.insertOrThrow("collections", null, values)
    }

    fun renameCollection(id: Long, newName: String) {
        val clean = newName.trim().replace(Regex("\\s+"), " ").take(45)
        require(clean.length >= 2) { "Nazwa półki musi mieć przynajmniej 2 znaki." }
        val values = ContentValues().apply { put("name", clean) }
        writableDatabase.update("collections", values, "id=?", arrayOf(id.toString()))
    }

    fun deleteCollection(id: Long) {
        writableDatabase.transaction {
            delete("collection_books", "collection_id=?", arrayOf(id.toString()))
            delete("collections", "id=?", arrayOf(id.toString()))
        }
    }

    fun setBookInCollection(bookId: String, collectionId: Long, include: Boolean) {
        if (include) {
            val v = ContentValues().apply {
                put("book_id", bookId)
                put("collection_id", collectionId)
            }
            writableDatabase.insertWithOnConflict("collection_books", null, v,
                SQLiteDatabase.CONFLICT_IGNORE)
        } else {
            writableDatabase.delete("collection_books", "book_id=? AND collection_id=?",
                arrayOf(bookId, collectionId.toString()))
        }
    }

    fun readingStatuses(): Map<String, ReadingStatus> = readableDatabase.rawQuery(
        "SELECT id,reading_status,last_read_at FROM books", null
    ).use { c -> buildMap {
        while (c.moveToNext()) {
            put(c.getString(0), ReadingStatus.parse(c.getString(1)))
        }
    } }

    fun setReadingStatus(bookId: String, status: ReadingStatus) {
        val v = ContentValues().apply {
            put("reading_status", status.name)
            if (status == ReadingStatus.FINISHED) {
                put("last_read_at", System.currentTimeMillis())
            }
        }
        writableDatabase.update("books", v, "id=?", arrayOf(bookId))
    }

    /** Count books marked as FINISHED within the current local calendar year. */
    fun booksFinishedThisYear(nowMillis: Long = System.currentTimeMillis()): Int {
        val zone = java.time.ZoneId.systemDefault()
        val yearStart = java.time.Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
            .withDayOfYear(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val nextYearStart = java.time.Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
            .plusYears(1).withDayOfYear(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return readableDatabase.rawQuery(
            """SELECT COUNT(*) FROM books
               WHERE reading_status='FINISHED'
               AND ((last_read_at >= ? AND last_read_at < ?)
                    OR (last_read_at = 0 AND added_at >= ? AND added_at < ?))""",
            arrayOf(
                yearStart.toString(),
                nextYearStart.toString(),
                yearStart.toString(),
                nextYearStart.toString()
            )
        ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
    }

    fun saveFlashcard(term: String, definition: String, bookTitle: String = ""): Long {
        val cleanTerm = term.trim().take(120)
        val cleanDef = definition.trim().take(1800)
        val cleanBook = bookTitle.trim().take(200)
        if (cleanTerm.isBlank() || cleanDef.isBlank()) return -1L
        val now = System.currentTimeMillis()
        val existing = readableDatabase.rawQuery(
            "SELECT id, definition FROM vocab_flashcards WHERE term=? COLLATE NOCASE LIMIT 1",
            arrayOf(cleanTerm)
        ).use { c -> if (c.moveToFirst()) c.getLong(0) to c.getString(1) else null }
        if (existing != null) {
            val (existingId, existingDef) = existing
            val values = ContentValues().apply {
                put("definition", cleanDef.ifBlank { existingDef })
                if (cleanBook.isNotEmpty()) put("book_title", cleanBook)
            }
            writableDatabase.update("vocab_flashcards", values, "id=?", arrayOf(existingId.toString()))
            return existingId
        }
        val values = ContentValues().apply {
            put("term", cleanTerm)
            put("definition", cleanDef)
            put("book_title", cleanBook)
            put("mastery", 0)
            put("next_review_at", now)
            put("created_at", now)
        }
        return writableDatabase.insertOrThrow("vocab_flashcards", null, values)
    }

    private fun queryFlashcards(
        selection: String? = null,
        selectionArgs: Array<String>? = null
    ): List<VocabFlashcard> {
        val whereClause = if (selection != null) " WHERE $selection" else ""
        return readableDatabase.rawQuery(
            "SELECT id, term, definition, book_title, mastery, next_review_at, created_at FROM vocab_flashcards$whereClause ORDER BY next_review_at ASC, created_at DESC, id DESC",
            selectionArgs
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        VocabFlashcard(
                            id = c.getLong(0),
                            term = c.getString(1),
                            definition = c.getString(2),
                            bookTitle = c.getString(3),
                            mastery = c.getInt(4),
                            nextReviewAt = c.getLong(5),
                            createdAt = c.getLong(6)
                        )
                    )
                }
            }
        }
    }

    fun flashcards(): List<VocabFlashcard> = queryFlashcards()

    fun allFlashcardsSnapshot(): List<VocabFlashcard> = queryFlashcards()

    fun dueFlashcards(nowMillis: Long = System.currentTimeMillis()): List<VocabFlashcard> =
        queryFlashcards("next_review_at <= ?", arrayOf(nowMillis.toString()))

    fun dueFlashcardCount(nowMillis: Long = System.currentTimeMillis()): Int = readableDatabase.rawQuery(
        "SELECT COUNT(*) FROM vocab_flashcards WHERE next_review_at <= ?",
        arrayOf(nowMillis.toString())
    ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

    fun reviewFlashcardGraded(
        id: Long,
        grade: FlashcardReviewGrade,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val currentMastery = readableDatabase.rawQuery(
            "SELECT mastery FROM vocab_flashcards WHERE id=? LIMIT 1",
            arrayOf(id.toString())
        ).use { c -> if (c.moveToFirst()) c.getInt(0).coerceIn(0, 5) else return false }

        val nextMastery: Int
        val intervalMs: Long
        when (grade) {
            FlashcardReviewGrade.AGAIN -> {
                nextMastery = 0
                intervalMs = 10L * 60_000L
            }
            FlashcardReviewGrade.HARD -> {
                nextMastery = currentMastery.coerceAtLeast(1).coerceAtMost(5)
                intervalMs = if (nextMastery == 1) {
                    12L * 3_600_000L
                } else {
                    maxOf(1L, goodIntervalDays(nextMastery) / 2L) * 86_400_000L
                }
            }
            FlashcardReviewGrade.GOOD -> {
                nextMastery = (currentMastery + 1).coerceAtMost(5)
                intervalMs = goodIntervalDays(nextMastery) * 86_400_000L
            }
            FlashcardReviewGrade.EASY -> {
                nextMastery = (currentMastery + 2).coerceAtMost(5)
                val easyDays = when (nextMastery) {
                    1 -> 4L
                    2 -> 7L
                    3 -> 14L
                    4 -> 30L
                    else -> 60L
                }
                intervalMs = easyDays * 86_400_000L
            }
        }
        val values = ContentValues().apply {
            put("mastery", nextMastery)
            put("next_review_at", nowMillis + intervalMs)
        }
        return writableDatabase.update("vocab_flashcards", values, "id=?", arrayOf(id.toString())) == 1
    }

    private fun goodIntervalDays(mastery: Int): Long = when (mastery) {
        1 -> 1L
        2 -> 3L
        3 -> 7L
        4 -> 14L
        else -> 30L
    }

    fun reviewFlashcard(id: Long, remembered: Boolean, nowMillis: Long = System.currentTimeMillis()): Boolean =
        reviewFlashcardGraded(
            id = id,
            grade = if (remembered) FlashcardReviewGrade.GOOD else FlashcardReviewGrade.AGAIN,
            nowMillis = nowMillis
        )

    fun deleteFlashcard(id: Long): Boolean =
        writableDatabase.delete("vocab_flashcards", "id=?", arrayOf(id.toString())) == 1

    fun flashcardCount(): Int = readableDatabase.rawQuery(
        "SELECT COUNT(*) FROM vocab_flashcards", null
    ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

    fun saveBookReview(
        bookId: String,
        rating: Int,
        review: String,
        finishedAt: Long = System.currentTimeMillis()
    ) {
        val cleanId = bookId.trim()
        if (cleanId.isEmpty()) return
        val values = ContentValues().apply {
            put("book_id", cleanId)
            put("rating", rating.coerceIn(0, 5))
            put("review", review.trim().take(4000))
            put("finished_at", finishedAt.coerceAtLeast(0L))
        }
        writableDatabase.insertWithOnConflict("book_reviews", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun bookReview(bookId: String): BookReview? = readableDatabase.rawQuery(
        "SELECT book_id, rating, review, finished_at FROM book_reviews WHERE book_id=? LIMIT 1",
        arrayOf(bookId)
    ).use { c ->
        if (c.moveToFirst()) BookReview(c.getString(0), c.getInt(1), c.getString(2), c.getLong(3))
        else null
    }

    fun allBookReviews(): Map<String, BookReview> = readableDatabase.rawQuery(
        "SELECT book_id, rating, review, finished_at FROM book_reviews ORDER BY finished_at DESC",
        null
    ).use { c ->
        buildMap {
            while (c.moveToNext()) {
                val item = BookReview(c.getString(0), c.getInt(1), c.getString(2), c.getLong(3))
                put(item.bookId, item)
            }
        }
    }

    fun addToWishlist(
        title: String,
        author: String = "",
        format: String = "",
        sourceHint: String = ""
    ): Long {
        val cleanTitle = title.trim().take(240)
        if (cleanTitle.isEmpty()) return -1L
        val cleanAuthor = author.trim().take(200)
        val cleanFormat = format.trim().take(32)
        val cleanSource = sourceHint.trim().take(400)
        val existingId = readableDatabase.rawQuery(
            "SELECT id FROM catalog_wishlist WHERE title=? COLLATE NOCASE AND author=? COLLATE NOCASE LIMIT 1",
            arrayOf(cleanTitle, cleanAuthor)
        ).use { c -> if (c.moveToFirst()) c.getLong(0) else null }
        if (existingId != null) return existingId

        val values = ContentValues().apply {
            put("title", cleanTitle)
            put("author", cleanAuthor)
            put("format", cleanFormat)
            put("source_hint", cleanSource)
            put("created_at", System.currentTimeMillis())
        }
        val inserted = writableDatabase.insertWithOnConflict(
            "catalog_wishlist",
            null,
            values,
            SQLiteDatabase.CONFLICT_IGNORE
        )
        if (inserted != -1L) return inserted
        return readableDatabase.rawQuery(
            "SELECT id FROM catalog_wishlist WHERE title=? COLLATE NOCASE AND author=? COLLATE NOCASE LIMIT 1",
            arrayOf(cleanTitle, cleanAuthor)
        ).use { c -> if (c.moveToFirst()) c.getLong(0) else -1L }
    }

    fun wishlistItems(): List<CatalogWishlistItem> = readableDatabase.rawQuery(
        "SELECT id, title, author, format, source_hint, created_at FROM catalog_wishlist ORDER BY created_at DESC, id DESC",
        null
    ).use { c ->
        buildList {
            while (c.moveToNext()) {
                add(
                    CatalogWishlistItem(
                        id = c.getLong(0),
                        title = c.getString(1),
                        author = c.getString(2),
                        format = c.getString(3),
                        sourceHint = c.getString(4),
                        createdAt = c.getLong(5)
                    )
                )
            }
        }
    }

    fun removeWishlistItem(id: Long): Boolean =
        writableDatabase.delete("catalog_wishlist", "id=?", arrayOf(id.toString())) == 1

    fun charactersForBook(bookId: String): List<BookCharacterEntry> = readableDatabase.rawQuery(
        """SELECT id, book_id, name, category, description, emblem_color, first_chapter, updated_at
           FROM book_characters WHERE book_id=?
           ORDER BY first_chapter ASC, name COLLATE NOCASE ASC, id ASC""",
        arrayOf(bookId)
    ).use { c ->
        buildList {
            while (c.moveToNext()) {
                add(
                    BookCharacterEntry(
                        id = c.getLong(0),
                        bookId = c.getString(1),
                        name = c.getString(2),
                        category = c.getString(3),
                        description = c.getString(4),
                        emblemColor = c.getInt(5),
                        firstChapter = c.getInt(6),
                        updatedAt = c.getLong(7)
                    )
                )
            }
        }
    }

    fun upsertCharacter(
        bookId: String,
        name: String,
        category: String = "character",
        description: String = "",
        emblemColor: Int = 0,
        firstChapter: Int = 0,
        existingId: Long = 0L
    ): Long {
        val cleanBookId = bookId.trim()
        val cleanName = name.trim().replace(Regex("\\s+"), " ").take(120)
        if (cleanBookId.isEmpty() || cleanName.isEmpty()) return -1L
        val cleanCategory = category.trim().lowercase(Locale.ROOT)
            .takeIf { it in VALID_CHARACTER_CATEGORIES } ?: "character"
        val cleanDescription = description.trim().take(2000)
        val cleanEmblem = emblemColor.coerceIn(0, 7)
        val cleanChapter = firstChapter.coerceAtLeast(0)
        val values = ContentValues().apply {
            put("book_id", cleanBookId)
            put("name", cleanName)
            put("category", cleanCategory)
            put("description", cleanDescription)
            put("emblem_color", cleanEmblem)
            put("first_chapter", cleanChapter)
            put("updated_at", System.currentTimeMillis())
        }
        if (existingId > 0L) {
            val updated = writableDatabase.update(
                "book_characters",
                values,
                "id=? AND book_id=?",
                arrayOf(existingId.toString(), cleanBookId)
            )
            if (updated == 1) return existingId
        }
        return writableDatabase.insertOrThrow("book_characters", null, values)
    }

    fun deleteCharacter(id: Long) {
        writableDatabase.delete("book_characters", "id=?", arrayOf(id.toString()))
    }

    fun characterCountForBook(bookId: String): Int = readableDatabase.rawQuery(
        "SELECT COUNT(*) FROM book_characters WHERE book_id=?",
        arrayOf(bookId)
    ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

    fun allCharactersSnapshot(): List<BookCharacterEntry> = readableDatabase.rawQuery(
        """SELECT id, book_id, name, category, description, emblem_color, first_chapter, updated_at
           FROM book_characters
           ORDER BY book_id ASC, first_chapter ASC, name COLLATE NOCASE ASC, id ASC""",
        null
    ).use { c ->
        buildList {
            while (c.moveToNext()) {
                add(
                    BookCharacterEntry(
                        id = c.getLong(0),
                        bookId = c.getString(1),
                        name = c.getString(2),
                        category = c.getString(3),
                        description = c.getString(4),
                        emblemColor = c.getInt(5),
                        firstChapter = c.getInt(6),
                        updatedAt = c.getLong(7)
                    )
                )
            }
        }
    }

    fun findDuplicateBook(title: String, author: String = ""): LocalBook? =
        findDuplicateBook(allBooks(), title, author)

    fun bookReadingSeconds(bookId: String): Long = readableDatabase.rawQuery(
        "SELECT COALESCE(SUM(seconds),0) FROM reading_sessions WHERE book_id=?",
        arrayOf(bookId)
    ).use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }

    fun allReaderNotes(): List<ReaderNote> = readableDatabase.rawQuery(
        "SELECT id, book_id, chapter, fraction, quote, comment, created_at, highlight_color FROM reader_notes ORDER BY created_at DESC",
        null
    ).use { c -> buildList {
        while (c.moveToNext()) add(ReaderNote(c.getLong(0), c.getString(1),
            c.getInt(2), c.getFloat(3), c.getString(4), c.getString(5), c.getLong(6), c.getString(7)))
    } }

    /**
     * Remove all relational records atomically. Delete only files located inside the
     * application's own books directory; never trust a path obtained from a database row
     * to point to an arbitrary file on the device.
     */
    fun deleteBook(book: LocalBook) {
        val database = writableDatabase
        database.transaction {
            val args = arrayOf(book.id)
            delete("collection_books", "book_id=?", args)
            delete("book_tags", "book_id=?", args)
            delete("bookmarks", "book_id=?", args)
            delete("reader_notes", "book_id=?", args)
            delete("reading_sessions", "book_id=?", args)
            delete("book_reviews", "book_id=?", args)
            delete("book_characters", "book_id=?", args)
            delete("books", "id=?", args)
        }

        val booksDirectory = java.io.File(contextFilesDir, "books").canonicalFile
        val candidate = java.io.File(book.filePath).canonicalFile
        if (candidate.parentFile == booksDirectory &&
            candidate.name == "${book.id}.${book.format}" &&
            (book.format == "epub" || book.format == "pdf")
        ) {
            candidate.delete()
        }
    }

    companion object {
        const val DB_VERSION = 11
        private val VALID_CHARACTER_CATEGORIES = listOf("character", "faction", "location", "artifact")
        private val COMBINING_MARKS_REGEX = Regex("\\p{Mn}+")
        private val NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{Nd}]")

        fun normalizeKey(raw: String): String {
            if (raw.isBlank()) return ""
            val foldedPolish = raw.lowercase(Locale.ROOT).replace('ł', 'l')
            val decomposed = Normalizer.normalize(foldedPolish, Normalizer.Form.NFKD)
            val withoutDiacritics = COMBINING_MARKS_REGEX.replace(decomposed, "")
            return NON_ALNUM_REGEX.replace(withoutDiacritics, "")
        }

        fun findDuplicateBook(books: List<LocalBook>, title: String, author: String = ""): LocalBook? {
            val targetTitle = normalizeKey(title)
            if (targetTitle.isEmpty()) return null
            val targetAuthor = normalizeKey(author)
            val titleMatches = books.filter { normalizeKey(it.title) == targetTitle }
            if (titleMatches.isEmpty()) return null
            if (targetAuthor.isEmpty()) return titleMatches.first()
            return titleMatches.firstOrNull { normalizeKey(it.author) == targetAuthor }
                ?: titleMatches.firstOrNull { normalizeKey(it.author).isEmpty() }
        }
    }
}
