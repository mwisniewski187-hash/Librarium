package pl.librarium.reader

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import pl.librarium.data.*
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReaderResearchTest {
    private val ctx: Context get() = RuntimeEnvironment.getApplication()
    private fun clear() = ctx.deleteDatabase("librarium.db")

    private fun book(db: LibraryDb): LocalBook {
        val file = File(ctx.filesDir, "books/research-" + UUID.randomUUID() + ".epub")
        file.parentFile!!.mkdirs()
        file.writeText("test fixture")
        return LocalBook(UUID.randomUUID().toString(), "Edukacja", "Autorka",
            file.absolutePath, "epub").also { db.insert(it) }
    }

    @Test fun selectionParserValidatesAndPreservesText() {
        val selection = JSONObject()
            .put("version", 1).put("s", JSONArray(listOf(0, 3, 1)))
            .put("so", 2).put("e", JSONArray(listOf(0, 3, 1)))
            .put("eo", 36).put("quote", "Fragment z „cytatem” i apostrofem '")
        val parsed = EpubHighlightScripts.readSelection(JSONObject.quote(selection.toString()))
        assertNotNull(parsed)
        assertEquals(selection.getString("quote"), parsed!!.quote)
        assertEquals(3, JSONObject(parsed.anchorJson).getJSONArray("s").length())
        assertNull(EpubHighlightScripts.readSelection(null))
        assertNull(EpubHighlightScripts.readSelection("\"\""))
        assertNull(EpubHighlightScripts.readSelection("not valid JSON"))
        val malicious = JSONObject(selection.toString()).put("so", -1)
        assertNull(EpubHighlightScripts.readSelection(JSONObject.quote(malicious.toString())))
    }

    @Test fun highlightScriptsAreEscapedAndBounded() {
        val selection = JSONObject().put("version",1).put("s", JSONArray(listOf(2)))
            .put("so",1).put("e",JSONArray(listOf(2))).put("eo",24)
            .put("quote", "Text with \"quotes\" and <scripts>")
        val entry = ReadingHighlight(1L,"book",0,selection.getString("quote"),
            selection.toString(),"blue","",1234L)
        val rendered = EpubHighlightScripts.render(listOf(entry),0)
        assertTrue(rendered.contains("CSS.highlights"))
        assertTrue(rendered.contains("librarium-"))
        assertFalse(rendered.contains("eval("))
        assertFalse(rendered.contains("document.write"))
        assertTrue(EpubHighlightScripts.navigateTo(entry,true).contains("window.scrollTo"))
        assertTrue(EpubHighlightScripts.render(listOf(entry),1).contains("var data=JSON.parse"))
    }

    @Test fun colorsNoteEditingAndHighlightDeletionAreDurable() {
        clear()
        LibraryDb(ctx).use { db ->
            val b = book(db)
            db.addReaderNote(b.id, 0, .2f, "Cytat", "Przed")
            val note = db.readerNotes(b.id).single()
            db.updateReaderNote(note.id, b.id, "Po")
            assertEquals("Po", db.readerNotes(b.id).single().comment)
            val anchor = JSONObject().put("version",1).put("s",JSONArray(listOf(1)))
                .put("so",0).put("e",JSONArray(listOf(1))).put("eo",8)
                .put("quote","Zażółć gęślą").toString()
            val id = db.addHighlight(b.id, 2, "Zażółć gęślą", anchor, "rose", "Komentarz")
            assertEquals("rose", db.highlights(b.id).single().color)
            assertEquals(1, db.allHighlights().size)
            db.updateHighlight(id,b.id,"not-allowed","Poprawione")
            assertEquals("gold", db.highlights(b.id).single().color)
            assertEquals("Poprawione", db.highlights(b.id).single().comment)
            val markdown = ReadingResearchExport.markdown(db.readerNotes(b.id),
                db.highlights(b.id),listOf(b))
            assertTrue(markdown.contains("Zażółć gęślą"))
            assertTrue(markdown.contains("Poprawione"))
            assertTrue(markdown.contains("Edukacja"))
            val json = JSONObject(ReadingResearchExport.json(db.readerNotes(b.id),
                db.highlights(b.id),listOf(b)))
            assertEquals(1,json.getInt("schemaVersion"))
            assertEquals(1,json.getJSONArray("highlights").length())
            db.deleteHighlight(id,b.id)
            assertTrue(db.highlights(b.id).isEmpty())
            db.deleteBook(b)
        }
        clear()
    }

    @Test fun migrationFromVersionFiveCreatesHighlightsWithoutDroppingBooks() {
        clear()
        val original = ctx.openOrCreateDatabase("librarium.db", Context.MODE_PRIVATE, null)
        original.execSQL("""CREATE TABLE books (
            id TEXT PRIMARY KEY,title TEXT NOT NULL,author TEXT NOT NULL,
            path TEXT NOT NULL,format TEXT NOT NULL,added_at INTEGER NOT NULL,
            chapter INTEGER NOT NULL DEFAULT 0,scroll_y INTEGER NOT NULL DEFAULT 0,
            pdf_page INTEGER NOT NULL DEFAULT 0,last_read_at INTEGER NOT NULL DEFAULT 0,
            checksum TEXT,reading_status TEXT NOT NULL DEFAULT 'PLANNED')""")
        original.execSQL("""INSERT INTO books(id,title,author,path,format,added_at)
            VALUES('legacy','Starsza książka','Autor','/legacy.epub','epub',100)""")
        original.version = 5
        original.close()
        LibraryDb(ctx).use { upgraded ->
            assertEquals(6, upgraded.readableDatabase.version)
            assertEquals("Starsza książka", upgraded.allBooks().single().title)
            assertTrue(upgraded.highlights("legacy").isEmpty())
            val key = upgraded.addHighlight("legacy", 0, "Fragment tekstu",
                """{"version":1,"s":[0],"so":0,"e":[0],"eo":14,"quote":"Fragment tekstu"}""",
                "blue", "")
            assertTrue(key > 0)
            assertEquals("blue", upgraded.highlights("legacy").single().color)
        }
        clear()
    }
}
