package pl.librarium.reader

import org.junit.Assert.*
import org.junit.Test
import pl.librarium.network.SafeSourceUrl

class SafeSourceUrlTest {
    @Test fun acceptsOnlyPublicHttpsHosts() {
        assertEquals("example.org", SafeSourceUrl.configuredDomain("https://example.org/"))
        assertEquals("www.gutenberg.org", SafeSourceUrl.https("https://www.gutenberg.org/ebooks").host)
        listOf("http://example.org/x", "https://127.0.0.1/x", "https://user:secret@example.org/x", "https://home.local/x")
            .forEach { assertTrue(it, runCatching { SafeSourceUrl.https(it) }.isFailure) }
    }
}
