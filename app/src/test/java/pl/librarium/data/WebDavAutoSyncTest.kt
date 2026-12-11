package pl.librarium.data

import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class WebDavAutoSyncTest {
    @Test fun onlyAcceptsEncryptedHttpsArchiveAndStrongEnoughPassword() {
        WebDavAutoSync.validate("https://cloud.example.org/reader-device.lbr",
            "login", "secret", "a portable 12+ digit passphrase")
        for (url in listOf("http://cloud.example.org/data.lbr",
            "https://localhost/data.lbr",
            "https://cloud.example.org/data.zip",
            "https://cloud.example.org/data.lbr?secret=key")) {
            try {
                WebDavAutoSync.validate(url, "u", "p", "very-secure-passphrase")
                fail("Expected rejection for "+url)
            } catch (_:IOException) {}
        }
        try {
            WebDavAutoSync.validate("https://cloud.example.org/data.lbr",
                "u", "p", "short")
            fail("Too-short passphrase should be rejected")
        } catch (_:IOException) {}
    }
}
