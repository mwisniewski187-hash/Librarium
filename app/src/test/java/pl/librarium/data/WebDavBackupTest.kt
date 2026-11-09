package pl.librarium.data

import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WebDavBackupTest {
    @Test fun acceptsHttpsZipOnlyAndRejectsInvalidTargets() {
        val context: Context = RuntimeEnvironment.getApplication()
        LibraryDb(context).use { db ->
            val dav = WebDavBackup(context, LibraryBackup(context, db))
            assertEquals(
                "https://cloud.example.org/backups/librarium.zip",
                dav.endpoint("https://cloud.example.org/backups/librarium.zip").toString()
            )
            listOf(
                "http://cloud.example.org/lib.zip",
                "https://localhost/lib.zip",
                "https://127.0.0.1/lib.zip",
                "https://user:pass@cloud.example.org/lib.zip",
                "https://cloud.example.org/data.txt",
                "https://cloud.example.org/lib.zip?secret=abc",
                "https://cloud.example.org/lib.zip#fragment"
            ).forEach { address ->
                try {
                    dav.endpoint(address)
                    fail("Expected unsafe WebDAV URL rejection: " + address)
                } catch (_: IOException) { }
            }
        }
    }
}
