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
}
