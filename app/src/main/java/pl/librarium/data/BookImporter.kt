package pl.librarium.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.librarium.reader.EpubArchive
import java.io.File
import java.io.IOException
import java.util.UUID
import java.security.MessageDigest

class BookImporter(private val context: Context, private val db: LibraryDb) {
    suspend fun importUri(uri: Uri): LocalBook = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: "książka"
        val extension = when {
            name.endsWith(".epub", true) -> "epub"
            name.endsWith(".pdf", true) -> "pdf"
            resolver.getType(uri) == "application/epub+zip" -> "epub"
            resolver.getType(uri) == "application/pdf" -> "pdf"
            else -> throw IOException("Obsługiwane są pliki EPUB i PDF")
        }
        val id = UUID.randomUUID().toString()
        val target = createFile(id, extension)
        try {
            resolver.openInputStream(uri)?.use { input -> writeLimited(input, target) }
                ?: throw IOException("Nie można odczytać pliku")
            addVerified(id, target, extension, name.substringBeforeLast('.'), null)
        } catch (e: Exception) {
            target.delete(); throw e
        }
    }

    suspend fun importDownloaded(source: File, title: String, author: String): LocalBook = withContext(Dispatchers.IO) {
        val extension = source.extension.lowercase()
        require(extension == "epub" || extension == "pdf")
        val id = UUID.randomUUID().toString()
        val target = createFile(id, extension)
        try {
            source.inputStream().use { writeLimited(it, target) }
            addVerified(id, target, extension, title, author)
        } catch (e: Exception) {
            target.delete(); throw e
        }
    }

    /** A real offline EPUB bundled in the APK for first-run onboarding. */
    suspend fun importBundledSample(): LocalBook = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val target = createFile(id, "epub")
        try {
            context.assets.open("witaj.epub").use { writeLimited(it, target) }
            addVerified(id, target, "epub", "Witaj w Librarium", "Librarium")
        } catch (e: Exception) {
            target.delete(); throw e
        }
    }

    private fun createFile(id: String, format: String): File {
        val folder = File(context.filesDir, "books").apply { mkdirs() }
        return File(folder, "$id.$format")
    }

    private fun addVerified(id: String, file: File, ext: String, fallback: String, author: String?): LocalBook {
        if (file.length() == 0L) throw IOException("Pusty plik")
        val sha256 = file.inputStream().use { stream ->
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(16384)
            while (true) {
                val n = stream.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }
        if (db.hasChecksum(sha256)) throw IOException("Ta książka jest już w bibliotece")
        val metadata = if (ext == "epub") EpubArchive(file).use { it.metadata() } else {
            if (file.inputStream().use { input ->
                    val header = ByteArray(5)
                    if (input.read(header) != 5) "" else String(header, Charsets.US_ASCII)
                } != "%PDF-")
                throw IOException("Nieprawidłowy PDF")
            null
        }
        val book = LocalBook(
            id = id, title = metadata?.first?.takeIf { it.isNotBlank() } ?: fallback,
            author = author?.takeIf { it.isNotBlank() } ?: metadata?.second.orEmpty().ifBlank { "Nieznany autor" },
            filePath = file.absolutePath, format = ext, checksum = sha256
        )
        db.insert(book)
        return book
    }

    private fun writeLimited(input: java.io.InputStream, target: File) {
        target.outputStream().use { output ->
            val buffer = ByteArray(16384)
            var total = 0L
            while (true) {
                val count = input.read(buffer)
                if (count == -1) break
                total += count
                if (total > 150L * 1024L * 1024L) throw IOException("Maksymalny rozmiar to 150 MB")
                output.write(buffer, 0, count)
            }
        }
    }
}
