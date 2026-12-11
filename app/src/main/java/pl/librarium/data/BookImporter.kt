package pl.librarium.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.librarium.reader.CbzArchive
import pl.librarium.reader.EpubArchive
import pl.librarium.reader.MultiFormatConverter
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID

class BookImporter(private val context: Context, private val db: LibraryDb) {
    suspend fun importUri(uri: Uri): LocalBook = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: "książka"
        val mime = resolver.getType(uri)
        val id = UUID.randomUUID().toString()
        val staging = createStagingFile(id)
        try {
            resolver.openInputStream(uri)?.use { input -> writeLimited(input, staging) }
                ?: throw IOException("Nie można odczytać pliku")
            val format = MultiFormatConverter.detectFormat(staging, name, mime)
                ?: throw IOException("Obsługiwane formaty: EPUB, PDF, CBZ, FB2, FB2.ZIP, MOBI, AZW/AZW3, TXT, MD, HTML")
            val fallbackTitle = stripKnownExtension(name).ifBlank { "Książka" }
            finalizeImport(id, staging, format, fallbackTitle, null)
        } catch (e: Exception) {
            staging.delete()
            throw e
        }
    }

    suspend fun importDownloaded(source: File, title: String, author: String): LocalBook = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val staging = createStagingFile(id)
        try {
            source.inputStream().use { writeLimited(it, staging) }
            val format = MultiFormatConverter.detectFormat(staging, source.name, null)
                ?: throw IOException("Nieobsługiwany format pobranego pliku: ${source.extension}")
            finalizeImport(id, staging, format, title, author)
        } catch (e: Exception) {
            staging.delete()
            throw e
        }
    }

    /** A real offline EPUB bundled in the APK for first-run onboarding. */
    suspend fun importBundledSample(): LocalBook = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val target = createFile(id, "epub")
        try {
            context.assets.open("witaj.epub").use { writeLimited(it, target) }
            addVerified(id, target, "epub", "Witaj w Librarium", "Librarium", computeSha256(target))
        } catch (e: Exception) {
            target.delete()
            throw e
        }
    }

    private fun finalizeImport(
        id: String,
        staging: File,
        detectedFormat: String,
        fallbackTitle: String,
        author: String?
    ): LocalBook {
        if (staging.length() == 0L) throw IOException("Pusty plik")
        val originalSha256 = computeSha256(staging)
        if (db.hasChecksum(originalSha256)) throw IOException("Ta książka jest już w bibliotece")

        return when {
            detectedFormat == "epub" || detectedFormat == "pdf" || detectedFormat == "cbz" -> {
                val target = createFile(id, detectedFormat)
                try {
                    if (!staging.renameTo(target)) {
                        staging.copyTo(target, overwrite = true)
                        staging.delete()
                    }
                    addVerified(id, target, detectedFormat, fallbackTitle, author, originalSha256)
                } catch (e: Exception) {
                    target.delete()
                    throw e
                }
            }
            MultiFormatConverter.isConvertibleFormat(detectedFormat) -> {
                val target = createFile(id, "epub")
                try {
                    val converted = MultiFormatConverter.convertToEpub(
                        source = staging,
                        format = detectedFormat,
                        outputEpub = target,
                        fallbackTitle = fallbackTitle,
                        fallbackAuthor = author.orEmpty()
                    )
                    staging.delete()
                    addVerified(
                        id = id,
                        file = target,
                        storedFormat = "epub",
                        fallback = converted.title.ifBlank { fallbackTitle },
                        author = author?.takeIf { it.isNotBlank() } ?: converted.author,
                        checksum = originalSha256
                    )
                } catch (e: Exception) {
                    target.delete()
                    throw e
                }
            }
            else -> throw IOException("Nieobsługiwany format: $detectedFormat")
        }
    }

    private fun createStagingFile(id: String): File {
        val folder = File(context.filesDir, "books").apply { mkdirs() }
        return File(folder, "$id.import.tmp")
    }

    private fun createFile(id: String, format: String): File {
        val folder = File(context.filesDir, "books").apply { mkdirs() }
        return File(folder, "$id.$format")
    }

    private fun computeSha256(file: File): String =
        file.inputStream().use { stream ->
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(16384)
            while (true) {
                val n = stream.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }

    private fun addVerified(
        id: String,
        file: File,
        storedFormat: String,
        fallback: String,
        author: String?,
        checksum: String
    ): LocalBook {
        if (file.length() == 0L) throw IOException("Pusty plik")
        if (db.hasChecksum(checksum)) throw IOException("Ta książka jest już w bibliotece")
        val metadata: Pair<String, String>? = when (storedFormat) {
            "epub" -> EpubArchive(file).use { it.metadata() }
            "cbz" -> CbzArchive(file).use { it.metadata() }
            "pdf" -> {
                val validPdf = file.inputStream().use { input ->
                    val header = ByteArray(5)
                    input.read(header) == 5 && String(header, Charsets.US_ASCII) == "%PDF-"
                }
                if (!validPdf) throw IOException("Nieprawidłowy PDF")
                null
            }
            else -> throw IOException("Nieobsługiwany format docelowy: $storedFormat")
        }
        val book = LocalBook(
            id = id,
            title = metadata?.first?.takeIf { it.isNotBlank() } ?: fallback,
            author = author?.takeIf { it.isNotBlank() } ?: metadata?.second.orEmpty().ifBlank { "Nieznany autor" },
            filePath = file.absolutePath,
            format = storedFormat,
            checksum = checksum
        )
        db.insert(book)
        return book
    }

    private fun stripKnownExtension(name: String): String =
        if (name.endsWith(".fb2.zip", ignoreCase = true)) {
            name.dropLast(8)
        } else {
            name.substringBeforeLast('.')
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
