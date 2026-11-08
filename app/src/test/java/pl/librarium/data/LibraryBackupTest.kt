package pl.librarium.data

import android.content.Context
import org.json.JSONObject
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LibraryBackupTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    private fun clearData() {
        context.deleteDatabase("librarium.db")
        listOf("reader_settings", "reading_goals", "settings", "library_shelf").forEach {
            context.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    private fun sample(): Pair<LibraryDb, LocalBook> {
        clearData()
        val db = LibraryDb(context)
        val file = File(context.filesDir, "books/backup-test-" + UUID.randomUUID() + ".pdf")
        file.parentFile!!.mkdirs()
        file.writeText("%PDF-1.7\nSample PDF content for Librarium test")
        val sha = MessageDigest.getInstance("SHA-256").digest(file.readBytes())
            .joinToString("") { "%02x".format(it) }
        val book = LocalBook(
            id = UUID.randomUUID().toString(), title = "Przywrócona książka",
            author = "Autor", filePath = file.absolutePath, format = "pdf", checksum = sha
        )
        db.insert(book)
        db.addBookmark(book.id, 0, 35, "Moja zakładka", .34f)
        db.addReaderNote(book.id, 0, .34f, "Cytat do zachowania", "Ważna uwaga")
        val anchor = JSONObject().put("version",1).put("s",JSONArray(listOf(1)))
            .put("so",0).put("e",JSONArray(listOf(1))).put("eo",6)
            .put("quote","Cytat").toString()
        db.addHighlight(book.id, 0, "Cytat", anchor, "mint", "Kolorowa uwaga")
        db.logReadingSession(book.id, 30)
        val shelf = db.createCollection("Do sprawdzenia")
        db.setBookInCollection(book.id, shelf, true)
        db.setReadingStatus(book.id, ReadingStatus.FINISHED)
        context.getSharedPreferences("reading_goals", Context.MODE_PRIVATE)
            .edit().putInt("daily_minutes", 45).commit()
        context.getSharedPreferences("library_shelf", Context.MODE_PRIVATE)
            .edit().putStringSet("favorites", setOf(book.id)).commit()
        context.getSharedPreferences("reader_settings", Context.MODE_PRIVATE)
            .edit().putInt(book.id + ".font", 145).commit()
        return db to book
    }

    @Test fun roundTripBooksNotesCollectionsAndPreferencesAndRepeatIsIdempotent() {
        val (db, book) = sample()
        val sourceFile = File(book.filePath)
        val backup = ByteArrayOutputStream()
        assertEquals(1, LibraryBackup(context, db).exportTo(backup))
        assertTrue(backup.size() > sourceFile.length())
        db.close()
        assertTrue(context.deleteDatabase("librarium.db"))
        context.getSharedPreferences("reading_goals", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("library_shelf", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("reader_settings", Context.MODE_PRIVATE).edit().clear().commit()

        LibraryDb(context).use { restored ->
            val manager = LibraryBackup(context, restored)
            val result = manager.restoreFrom(ByteArrayInputStream(backup.toByteArray()))
            assertEquals(1, result.booksAdded)
            assertEquals(0, result.booksReused)
            assertEquals(1, result.notesAdded)
            assertEquals(1, restored.allBooks().size)
            val after = restored.allBooks().single()
            assertEquals(book.title, after.title)
            assertTrue(File(after.filePath).isFile)
            assertEquals(1, restored.readerNotes(after.id).size)
            assertEquals(1, restored.highlights(after.id).size)
            assertEquals("mint", restored.highlights(after.id).single().color)
            assertEquals(1, restored.bookmarks(after.id).size)
            assertEquals(ReadingStatus.FINISHED, restored.readingStatuses()[after.id])
            assertEquals(1, restored.collections().single().bookCount)
            assertEquals(30L, restored.readingTimeSeconds())
            assertEquals(45, context.getSharedPreferences("reading_goals", Context.MODE_PRIVATE)
                .getInt("daily_minutes", 0))
            assertEquals(145, context.getSharedPreferences("reader_settings", Context.MODE_PRIVATE)
                .getInt(after.id + ".font", 0))
            assertTrue(context.getSharedPreferences("library_shelf", Context.MODE_PRIVATE)
                .getStringSet("favorites", emptySet())!!.contains(after.id))

            val repeated = manager.restoreFrom(ByteArrayInputStream(backup.toByteArray()))
            assertEquals(0, repeated.booksAdded)
            assertEquals(1, repeated.booksReused)
            assertEquals(0, repeated.notesAdded)
            assertEquals(1, restored.readerNotes(after.id).size)
            assertEquals(1, restored.highlights(after.id).size)
            assertEquals(1, restored.bookmarks(after.id).size)
            assertEquals(30L, restored.readingTimeSeconds())
        }
        sourceFile.delete()
        clearData()
    }

    @Test fun corruptPayloadFailsBeforeAnyDatabaseMutation() {
        val (db, book) = sample()
        val output = ByteArrayOutputStream()
        LibraryBackup(context, db).exportTo(output)
        val forged = ByteArrayOutputStream()
        ZipInputStream(ByteArrayInputStream(output.toByteArray())).use { source ->
            ZipOutputStream(forged).use { sink ->
                while (true) {
                    val entry = source.nextEntry ?: break
                    val original = source.readBytes()
                    sink.putNextEntry(ZipEntry(entry.name))
                    if (entry.name.endsWith(".pdf")) sink.write(original.reversedArray())
                    else sink.write(original)
                    sink.closeEntry()
                }
            }
        }
        val booksBefore = db.allBooks().size
        val failure = runCatching { LibraryBackup(context, db).restoreFrom(
            ByteArrayInputStream(forged.toByteArray())) }
        assertTrue(failure.isFailure)
        assertEquals(booksBefore, db.allBooks().size)
        assertEquals(1, db.readerNotes(book.id).size)
        db.close()
        clearData()
        File(book.filePath).delete()
    }
}
