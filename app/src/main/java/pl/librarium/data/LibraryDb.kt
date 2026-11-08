package pl.librarium.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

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
    val checksum: String? = null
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
    val quote: String, val comment: String, val createdAt: Long
)

/** Anchored, colored highlights are independent of older fraction-based reader notes. */
data class ReadingHighlight(
    val id: Long,
    val bookId: String,
    val chapter: Int,
    val quote: String,
    val anchor: String,
    val color: String,
    val comment: String,
    val createdAt: Long
)
object HighlightColors {
    val choices = listOf("gold", "mint", "rose", "blue")
    fun normalize(value: String): String = value.takeIf { it in choices } ?: "gold"
}

class LibraryDb(context: Context) : SQLiteOpenHelper(context, "librarium.db", null, 6) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE books (
            id TEXT PRIMARY KEY, title TEXT NOT NULL, author TEXT NOT NULL,
            path TEXT NOT NULL, format TEXT NOT NULL, added_at INTEGER NOT NULL,
            chapter INTEGER NOT NULL DEFAULT 0, scroll_y INTEGER NOT NULL DEFAULT 0,
            pdf_page INTEGER NOT NULL DEFAULT 0, last_read_at INTEGER NOT NULL DEFAULT 0,
            checksum TEXT, reading_status TEXT NOT NULL DEFAULT 'PLANNED')""")
        db.execSQL("""CREATE TABLE bookmarks (
            id INTEGER PRIMARY KEY AUTOINCREMENT, book_id TEXT NOT NULL,
            chapter INTEGER NOT NULL, scroll_y INTEGER NOT NULL, label TEXT NOT NULL,
            fraction REAL)""")
        db.execSQL("CREATE UNIQUE INDEX idx_books_checksum ON books(checksum)")
        db.execSQL("""CREATE TABLE reading_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT,
            book_id TEXT NOT NULL, seconds INTEGER NOT NULL, started_at INTEGER NOT NULL)""")
        db.execSQL("""CREATE TABLE reader_notes (
            id INTEGER PRIMARY KEY AUTOINCREMENT, book_id TEXT NOT NULL, chapter INTEGER NOT NULL,
            fraction REAL NOT NULL, quote TEXT NOT NULL, comment TEXT NOT NULL, created_at INTEGER NOT NULL)""")
        createCollections(db)
        createHighlights(db)
    }

    private fun createHighlights(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS reading_highlights (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            book_id TEXT NOT NULL,
            chapter INTEGER NOT NULL,
            quote TEXT NOT NULL,
            anchor TEXT NOT NULL,
            color TEXT NOT NULL DEFAULT 'gold',
            comment TEXT NOT NULL DEFAULT '',
            created_at INTEGER NOT NULL)""")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_highlights_book ON reading_highlights(book_id,chapter)")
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
        if (oldVersion < 6) createHighlights(db)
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
                c.getString(c.getColumnIndexOrThrow("checksum"))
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
        }
        writableDatabase.insertOrThrow("books", null, v)
    }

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

    fun bookmarks(bookId: String): List<Bookmark> = readableDatabase.rawQuery(
        "SELECT id, book_id, chapter, scroll_y, label, fraction FROM bookmarks WHERE book_id=? ORDER BY id DESC", arrayOf(bookId)
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(Bookmark(c.getLong(0), c.getString(1), c.getInt(2), c.getInt(3), c.getString(4), if (c.isNull(5)) null else c.getFloat(5)))
        }
    }

    fun addReaderNote(bookId: String, chapter: Int, fraction: Float, quote: String, comment: String) {
        if (quote.isBlank() && comment.isBlank()) return
        val values = ContentValues().apply {
            put("book_id", bookId)
            put("chapter", chapter.coerceAtLeast(0))
            put("fraction", fraction.coerceIn(0f, 1f))
            put("quote", quote.take(2000))
            put("comment", comment.take(4000))
            put("created_at", System.currentTimeMillis())
        }
        writableDatabase.insertOrThrow("reader_notes", null, values)
    }

    fun readerNotes(bookId: String): List<ReaderNote> = readableDatabase.rawQuery(
        "SELECT id, book_id, chapter, fraction, quote, comment, created_at FROM reader_notes WHERE book_id=? ORDER BY created_at DESC",
        arrayOf(bookId)
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(ReaderNote(c.getLong(0), c.getString(1),
                c.getInt(2), c.getFloat(3), c.getString(4), c.getString(5), c.getLong(6)))
        }
    }

    fun deleteReaderNote(noteId: Long) {
        writableDatabase.delete("reader_notes", "id=?", arrayOf(noteId.toString()))
    }

    fun addHighlight(bookId: String, chapter: Int, quote: String, anchor: String,
                     color: String = "gold", comment: String = ""): Long {
        require(quote.isNotBlank() && quote.length <= 2000) { "Brak zaznaczonego tekstu" }
        require(anchor.length in 2..4096) { "Zbyt duży identyfikator zaznaczenia" }
        val values = ContentValues().apply {
            put("book_id", bookId)
            put("chapter", chapter.coerceAtLeast(0))
            put("quote", quote.trim().take(2000))
            put("anchor", anchor)
            put("color", HighlightColors.normalize(color))
            put("comment", comment.take(4000))
            put("created_at", System.currentTimeMillis())
        }
        return writableDatabase.insertOrThrow("reading_highlights", null, values)
    }

    fun highlights(bookId: String): List<ReadingHighlight> = readableDatabase.rawQuery(
        "SELECT id,book_id,chapter,quote,anchor,color,comment,created_at FROM reading_highlights WHERE book_id=? ORDER BY created_at DESC",
        arrayOf(bookId)
    ).use { cursor -> buildList {
        while (cursor.moveToNext()) add(ReadingHighlight(
            cursor.getLong(0), cursor.getString(1), cursor.getInt(2),
            cursor.getString(3), cursor.getString(4),
            HighlightColors.normalize(cursor.getString(5)),
            cursor.getString(6), cursor.getLong(7)))
    } }

    fun allHighlights(): List<ReadingHighlight> = readableDatabase.rawQuery(
        "SELECT id,book_id,chapter,quote,anchor,color,comment,created_at FROM reading_highlights ORDER BY created_at DESC",
        null
    ).use { cursor -> buildList {
        while (cursor.moveToNext()) add(ReadingHighlight(
            cursor.getLong(0), cursor.getString(1), cursor.getInt(2),
            cursor.getString(3), cursor.getString(4),
            HighlightColors.normalize(cursor.getString(5)),
            cursor.getString(6), cursor.getLong(7)))
    } }

    fun updateHighlight(id: Long, bookId: String, color: String, comment: String) {
        writableDatabase.update("reading_highlights", ContentValues().apply {
            put("color", HighlightColors.normalize(color))
            put("comment", comment.take(4000))
        }, "id=? AND book_id=?", arrayOf(id.toString(), bookId))
    }

    fun deleteHighlight(id: Long, bookId: String) {
        writableDatabase.delete("reading_highlights", "id=? AND book_id=?",
            arrayOf(id.toString(), bookId))
    }

    fun updateReaderNote(id: Long, bookId: String, comment: String) {
        writableDatabase.update("reader_notes", ContentValues().apply {
            put("comment", comment.take(4000))
        }, "id=? AND book_id=?", arrayOf(id.toString(), bookId))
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
    fun dailyReadingSeconds(days: Int = 7, nowMillis: Long = System.currentTimeMillis()): List<Long> {
        val count = days.coerceIn(1, 31)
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
        writableDatabase.beginTransaction()
        try {
            writableDatabase.delete("collection_books", "collection_id=?", arrayOf(id.toString()))
            writableDatabase.delete("collections", "id=?", arrayOf(id.toString()))
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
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
        val v = ContentValues().apply { put("reading_status", status.name) }
        writableDatabase.update("books", v, "id=?", arrayOf(bookId))
    }

    fun bookReadingSeconds(bookId: String): Long = readableDatabase.rawQuery(
        "SELECT COALESCE(SUM(seconds),0) FROM reading_sessions WHERE book_id=?",
        arrayOf(bookId)
    ).use { c -> if (c.moveToFirst()) c.getLong(0) else 0L }

    fun allReaderNotes(): List<ReaderNote> = readableDatabase.rawQuery(
        "SELECT id, book_id, chapter, fraction, quote, comment, created_at FROM reader_notes ORDER BY created_at DESC",
        null
    ).use { c -> buildList {
        while (c.moveToNext()) add(ReaderNote(c.getLong(0), c.getString(1),
            c.getInt(2), c.getFloat(3), c.getString(4), c.getString(5), c.getLong(6)))
    } }

    fun deleteBook(book: LocalBook) {
        writableDatabase.delete("reading_highlights", "book_id=?", arrayOf(book.id))
        writableDatabase.delete("collection_books", "book_id=?", arrayOf(book.id))
        writableDatabase.delete("books", "id=?", arrayOf(book.id))
        writableDatabase.delete("bookmarks", "book_id=?", arrayOf(book.id))
        writableDatabase.delete("reader_notes", "book_id=?", arrayOf(book.id))
        writableDatabase.delete("reading_sessions", "book_id=?", arrayOf(book.id))
        java.io.File(book.filePath).delete()
    }
}
