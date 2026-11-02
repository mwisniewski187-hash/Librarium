package pl.librarium.network

import android.content.Context
import androidx.work.*
import pl.librarium.data.BookImporter
import pl.librarium.data.LibraryDb
import java.io.IOException

/** Persistent, network-constrained downloads, surviving Activity destruction and rotation. */
class BookDownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    companion object {
        const val TAG = "librarium_download"
        const val TITLE_TAG = "librarium_title:"
        const val KEY_URL = "url"
        const val KEY_TITLE = "title"
        const val KEY_AUTHOR = "author"
        const val KEY_FORMAT = "format"
        const val KEY_PROGRESS = "progress"
        const val KEY_ERROR = "error"

        fun enqueue(context: Context, book: CatalogBook) {
            val url = book.downloadUrl ?: throw IOException("Brak adresu pobierania")
            if (book.format !in listOf("epub", "pdf")) throw IOException("Nieobsługiwany format")
            val request = OneTimeWorkRequestBuilder<BookDownloadWorker>()
                .setInputData(workDataOf(
                    KEY_URL to url, KEY_TITLE to book.title.take(200),
                    KEY_AUTHOR to book.author.take(200), KEY_FORMAT to book.format
                ))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .addTag(TAG)
                .addTag(TITLE_TAG + book.title.take(120))
                .build()
            WorkManager.getInstance(context).enqueue(request)
        }
    }

    override suspend fun doWork(): Result {
        val url = inputData.getString(KEY_URL) ?: return Result.failure()
        val title = inputData.getString(KEY_TITLE) ?: "Ebook"
        val author = inputData.getString(KEY_AUTHOR) ?: "Nieznany autor"
        val format = inputData.getString(KEY_FORMAT) ?: return Result.failure()
        val catalogBook = CatalogBook("", title, author, format, "", null, url, "")
        return try {
            var lastPercent = -1
            setProgress(workDataOf(KEY_PROGRESS to 0))
            val file = RemoteCatalog(applicationContext).download(catalogBook) { fraction ->
                val percent = (fraction * 100).toInt().coerceIn(0, 100)
                if (percent >= lastPercent + 2) {
                    lastPercent = percent
                    setProgressAsync(workDataOf(KEY_PROGRESS to percent))
                }
            }
            try {
                BookImporter(applicationContext, LibraryDb(applicationContext))
                    .importDownloaded(file, title, author)
            } finally { file.delete() }
            Result.success(workDataOf(KEY_TITLE to title))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            val reason = (e.message ?: "Nieznany błąd").take(250)
            // Retry only transient errors; invalid or duplicate files will not fix themselves.
            if (e is IOException && (reason.contains("HTTP 5") || reason.contains("timed out", true))
                && runAttemptCount < 2) Result.retry()
            else Result.failure(workDataOf(KEY_ERROR to reason))
        }
    }
}
