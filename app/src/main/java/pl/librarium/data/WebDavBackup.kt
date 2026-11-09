package pl.librarium.data

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.librarium.network.SafeSourceUrl
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * Explicit, manual WebDAV backup transfer over HTTPS (not background sync).
 * Credentials never enter SharedPreferences, ZIP or logs. The remote server
 * can read the unencrypted archive, so users must choose a trusted server.
 */
class WebDavBackup(private val context: Context, private val library: LibraryBackup) {
    private val maximum = 1050L * 1024L * 1024L

    internal fun endpoint(address: String): URL {
        val uri = SafeSourceUrl.https(address.trim())
        if (uri.rawQuery != null || uri.rawFragment != null ||
            !(uri.path.orEmpty().endsWith(".zip", ignoreCase = true) ||
              uri.path.orEmpty().endsWith(".lbr", ignoreCase = true)))
            throw IOException("Podaj bezpośredni adres HTTPS pliku .zip lub .lbr na WebDAV")
        return uri.toURL()
    }

    private fun connection(address: String, username: String, password: String): HttpURLConnection {
        if (username.contains(':') || username.contains('\n') || username.contains('\r'))
            throw IOException("Nieprawidłowa nazwa użytkownika")
        val conn = endpoint(address).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = false
        conn.connectTimeout = 15_000
        conn.readTimeout = 45_000
        conn.setRequestProperty("User-Agent", "Librarium/0.22 Android")
        if (username.isNotEmpty()) {
            val auth = Base64.encodeToString(
                (username + ":" + password).toByteArray(Charsets.UTF_8), Base64.NO_WRAP
            )
            conn.setRequestProperty("Authorization", "Basic " + auth)
        }
        return conn
    }

    suspend fun upload(address: String, username: String, password: String,
                       archivePassword: String = ""): Int =
        withContext(Dispatchers.IO) {
            val temp = File(context.cacheDir, "webdav-export-" + UUID.randomUUID() + ".zip")
            val sealed = File(context.cacheDir, "webdav-encrypted-" + UUID.randomUUID() + ".lbr")
            try {
                val encrypted = archivePassword.isNotBlank()
                if (encrypted && !address.trim().endsWith(".lbr", ignoreCase = true))
                    throw IOException("Zaszyfrowana kopia wymaga adresu .lbr")
                if (!encrypted && !address.trim().endsWith(".zip", ignoreCase = true))
                    throw IOException("Zwykła kopia wymaga adresu .zip")
                val count = temp.outputStream().use { library.exportTo(it) }
                if (temp.length() !in 1L..maximum) throw IOException("Zbyt duża kopia WebDAV")
                val bytes = if (encrypted) {
                    val secret = archivePassword.toCharArray()
                    try { EncryptedBackup.encrypt(temp, sealed, secret) }
                    finally { secret.fill('\u0000') }
                    sealed
                } else temp
                val conn = connection(address, username, password)
                try {
                    conn.requestMethod = "PUT"
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", if (encrypted) "application/octet-stream" else "application/zip")
                    conn.setChunkedStreamingMode(128 * 1024)
                    conn.outputStream.use { output -> bytes.inputStream().use {
                        input -> input.copyTo(output, 128 * 1024)
                    } }
                    if (conn.responseCode !in listOf(200, 201, 204))
                        throw IOException("WebDAV PUT: HTTP " + conn.responseCode)
                    count
                } finally { conn.disconnect() }
            } finally { temp.delete(); sealed.delete() }
        }

    suspend fun restore(address: String, username: String, password: String,
                        archivePassword: String = ""):
        LibraryBackup.RestoreResult = withContext(Dispatchers.IO) {
        val temp = File(context.cacheDir, "webdav-import-" + UUID.randomUUID() + ".zip")
        val plain = File(context.cacheDir, "webdav-decrypted-" + UUID.randomUUID() + ".zip")
        try {
            val conn = connection(address, username, password)
            try {
                conn.requestMethod = "GET"
                if (conn.responseCode !in 200..299)
                    throw IOException("WebDAV GET: HTTP " + conn.responseCode)
                if (conn.contentLengthLong > maximum) throw IOException("Zbyt duża kopia WebDAV")
                conn.inputStream.use { input ->
                    temp.outputStream().use { output ->
                        val buffer = ByteArray(65536)
                        var total = 0L
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            total += n
                            if (total > maximum) throw IOException("Zbyt duża kopia WebDAV")
                            output.write(buffer, 0, n)
                        }
                    }
                }
            } finally { conn.disconnect() }
            if (EncryptedBackup.hasEncryptedHeader(temp)) {
                if (archivePassword.isBlank()) throw IOException("Podaj hasło szyfrowania kopii")
                val secret = archivePassword.toCharArray()
                try { EncryptedBackup.decrypt(temp, plain, secret) }
                finally { secret.fill('\u0000') }
                plain.inputStream().use { library.restoreFrom(it) }
            } else {
                if (address.endsWith(".lbr", ignoreCase = true))
                    throw IOException("Plik .lbr nie zawiera zaszyfrowanej kopii")
                temp.inputStream().use { library.restoreFrom(it) }
            }
        } finally { temp.delete(); plain.delete() }
    }
}
