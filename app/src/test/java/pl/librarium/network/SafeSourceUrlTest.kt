package pl.librarium.network

import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class SafeSourceUrlTest {
    @Test fun acceptsNamedHttpsHosts() {
        assertEquals("catalog.example.org", SafeSourceUrl.https("https://catalog.example.org/books?q=epub").host)
        assertEquals("catalog.example.org", SafeSourceUrl.configuredDomain("https://catalog.example.org/"))
    }

    @Test fun rejectsUnsafeEndpoints() {
        listOf(
            "http://catalog.example.org", "https://localhost", "https://127.0.0.1",
            "https://192.168.1.1", "https://catalog.example.org:8443",
            "https://user:pass@catalog.example.org", "file:///etc/passwd",
            "https://server.local", "https://bad-.example.org", "https://catalog.example.org@localhost"
        ).forEach { url ->
            try {
                SafeSourceUrl.https(url)
                fail("Expected rejection of $url")
            } catch (_: IOException) { /* expected */ }
        }
    }

    @Test fun rejectsPathsInConfiguredDomain() {
        listOf("catalog.example.org/path", "catalog.example.org:443", "localhost", "192.168.1.1").forEach {
            try {
                SafeSourceUrl.configuredDomain(it)
                fail("Expected rejection of $it")
            } catch (_: IOException) { /* expected */ }
        }
    }
}
