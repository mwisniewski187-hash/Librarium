package pl.librarium.data

import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class OfflineDictionaryTest {
    @Test fun importsLocalTermsAndKeepsQuotesCaseInsensitive() {
        val ctx:Context=RuntimeEnvironment.getApplication()
        ctx.deleteDatabase("librarium.db")
        try {
            LibraryDb(ctx).use { db ->
                val text="Dom\tBudynek mieszkalny\nSŁOWO\tWyraz lub określenie\ninvalid\n"
                assertEquals(2, db.importDictionary(text.byteInputStream()))
                assertEquals(2, db.dictionarySize())
                assertEquals("Budynek mieszkalny",db.defineOffline("DOM"))
                assertEquals("Wyraz lub określenie",db.defineOffline("słowo"))
                assertNull(db.defineOffline("unknown"))
            }
        } finally { ctx.deleteDatabase("librarium.db") }
    }

    @Test fun builtinLexiconHas90PlusTermsAndNormalizesPlEnLookups() {
        assertTrue(BuiltinOfflineLexicon.size >= 90)
        assertNotNull(BuiltinOfflineLexicon.lookup("grimuar"))
        assertNotNull(BuiltinOfflineLexicon.lookup("GRIMUAR!"))
        assertNotNull(BuiltinOfflineLexicon.lookup("inkunabul"))
        assertNotNull(BuiltinOfflineLexicon.lookup("inkunabuł"))
        assertNotNull(BuiltinOfflineLexicon.lookup("ksiegozbior"))
        assertNotNull(BuiltinOfflineLexicon.lookup("fabula"))
        assertNotNull(BuiltinOfflineLexicon.lookup("pergaminu"))
        assertNotNull(BuiltinOfflineLexicon.lookup("kronice"))
        assertNotNull(BuiltinOfflineLexicon.lookup("epiphany"))
        assertNotNull(BuiltinOfflineLexicon.lookup("epiphanies"))
        assertNotNull(BuiltinOfflineLexicon.lookup("grimoires"))
        assertNotNull(BuiltinOfflineLexicon.lookup("serendipity"))
        assertNotNull(BuiltinOfflineLexicon.lookup("ephemerally"))
        assertNull(BuiltinOfflineLexicon.lookup("nieistniejaceSlowo123"))
    }

    @Test fun dictionarySizeCountsOnlyImportedRowsWhileBuiltinFallbackWorks() {
        val ctx: Context = RuntimeEnvironment.getApplication()
        ctx.deleteDatabase("librarium.db")
        try {
            LibraryDb(ctx).use { db ->
                assertEquals(0, db.dictionarySize())
                assertNull(db.defineOffline("grimuar"))
                assertNull(db.lookupDictionary("grimuar"))
                assertNotNull(db.lookupDictionaryWithBuiltin("grimuar"))
                assertNotNull(db.lookupDictionaryWithBuiltin("chronicle"))

                val customTsv = "grimuar\tWłasna definicja grimuaru czytelnika\n"
                assertEquals(1, db.importDictionary(customTsv.byteInputStream()))
                assertEquals(1, db.dictionarySize())
                assertEquals("Własna definicja grimuaru czytelnika", db.lookupDictionary("GRIMUAR"))
                assertEquals(
                    "Własna definicja grimuaru czytelnika",
                    db.lookupDictionaryWithBuiltin("GRIMUAR")
                )
                assertNotNull(db.lookupDictionaryWithBuiltin("epiphany"))
                assertNull(db.lookupDictionaryWithBuiltin("zupełnieNieznanePojęcie"))
            }
        } finally {
            ctx.deleteDatabase("librarium.db")
        }
    }
}
