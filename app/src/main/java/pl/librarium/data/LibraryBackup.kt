package pl.librarium.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.core.database.sqlite.transaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import pl.librarium.CompanionEvolution
import pl.librarium.ReadingAlchemy
import pl.librarium.ReadingGame
import pl.librarium.ReadingRewards
import pl.librarium.SanctuaryDailyEvent
import pl.librarium.reader.EpubArchive
import pl.librarium.reader.ReadingExpeditionStore
import java.io.*
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Portable local backup. Export/restore require explicit user action through the SAF.
 * Restores merge data; existing books and settings are never deleted or overwritten.
 * All book payloads are bounded and verified before a database write.
 */
class LibraryBackup(private val context: Context, private val helper: LibraryDb) {
    data class RestoreResult(val booksAdded: Int, val booksReused: Int, val notesAdded: Int, val shelvesAdded: Int)
    private data class BookEntry(val id: String, val name: String, val sha: String, val size: Long)
    private data class ExistingFlashcardRow(
        val id: Long,
        val definition: String,
        val bookTitle: String,
        val mastery: Int,
        val nextReviewAt: Long,
        val createdAt: Long
    )
    private val names = listOf("books", "bookmarks", "reader_notes", "reading_sessions", "collections", "collection_books", "book_tags", "dictionary_entries")
    private val supportedFormats = setOf("epub", "pdf", "cbz")
    private val allowedSettingsKeys = setOf(
        "darkUi", "uiPalette", "amber_tint", "amberTint", "annual_goal", "annualGoal", "uiSkin"
    )
    private val bookLimit = 150L * 1024L * 1024L
    private val archiveLimit = 1024L * 1024L * 1024L
    private val manifestLimit = 24 * 1024 * 1024

    suspend fun export(uri: Uri): Int = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openOutputStream(uri, "w")
            ?: throw IOException("Nie można zapisać kopii")
        stream.use { exportTo(it) }
    }
    suspend fun restore(uri: Uri): RestoreResult = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Nie można otworzyć kopii")
        stream.use { restoreFrom(it) }
    }

    fun exportTo(output: OutputStream): Int {
        val snapshot = JSONObject()
        val sql = helper.readableDatabase
        for (table in names) snapshot.put(table, rows(sql, table))
        if (hasTable(sql, "vocab_flashcards")) {
            snapshot.put("vocab_flashcards", rows(sql, "vocab_flashcards"))
        }
        val reviewRows = JSONArray()
        for ((_, review) in helper.allBookReviews()) {
            reviewRows.put(
                JSONObject()
                    .put("book_id", review.bookId)
                    .put("rating", review.rating)
                    .put("review", review.review)
                    .put("finished_at", review.finishedAt)
            )
        }
        snapshot.put("book_reviews", reviewRows)
        val wishlistRows = JSONArray()
        for (item in helper.wishlistItems()) {
            wishlistRows.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("author", item.author)
                    .put("format", item.format)
                    .put("source_hint", item.sourceHint)
                    .put("created_at", item.createdAt)
            )
        }
        snapshot.put("catalog_wishlist", wishlistRows)
        val characterRows = JSONArray()
        for (entry in helper.allCharactersSnapshot()) {
            characterRows.put(
                JSONObject()
                    .put("book_id", entry.bookId)
                    .put("name", entry.name)
                    .put("category", entry.category)
                    .put("description", entry.description)
                    .put("emblem_color", entry.emblemColor)
                    .put("first_chapter", entry.firstChapter)
                    .put("updated_at", entry.updatedAt)
            )
        }
        snapshot.put("book_characters", characterRows)
        val books = snapshot.getJSONArray("books")
        if (books.length() > 2500) throw IOException("Przekroczono limit liczby książek")
        val list = JSONArray()
        val files = mutableListOf<Pair<File, String>>()
        var size = 0L
        for (i in 0 until books.length()) {
            val row = books.getJSONObject(i)
            val format = row.getString("format").lowercase()
            if (format !in supportedFormats) throw IOException("Nieznany format")
            val file = File(row.getString("path")).canonicalFile
            val booksDir = File(context.filesDir, "books").canonicalFile
            if (file.parentFile != booksDir) throw IOException("Plik książki jest poza biblioteką")
            if (!file.isFile || file.length() == 0L || file.length() > bookLimit)
                throw IOException("Niedostępny plik: " + row.optString("title"))
            size += file.length()
            if (size > archiveLimit) throw IOException("Kopia przekracza 1 GB")
            val name = "books/" + i.toString().padStart(5, '0') + "." + format
            list.put(JSONObject().put("id", row.getString("id"))
                .put("entry", name).put("size", file.length()).put("sha256", sha256(file)))
            files += file to name
        }
        val manifest = JSONObject().put("app", "Librarium").put("version", 10)
            .put("exportedAt", System.currentTimeMillis()).put("tables", snapshot)
            .put("files", list).put("preferences", savePreferences())
        val bytes = manifest.toString().toByteArray(Charsets.UTF_8)
        if (bytes.size > manifestLimit) throw IOException("Zbyt duża lista danych")
        ZipOutputStream(output.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json"))
            zip.write(bytes)
            zip.closeEntry()
            for ((file, name) in files) {
                zip.putNextEntry(ZipEntry(name))
                file.inputStream().use { it.copyTo(zip, 32768) }
                zip.closeEntry()
            }
        }
        return books.length()
    }

    fun restoreFrom(input: InputStream): RestoreResult {
        val staging = File(context.cacheDir, "restore-" + UUID.randomUUID())
        if (!staging.mkdirs()) throw IOException("Nie można utworzyć katalogu tymczasowego")
        try {
            val expected = LinkedHashMap<String, BookEntry>()
            val staged = LinkedHashMap<String, File>()
            var manifest: JSONObject? = null
            var payload = 0L
            ZipInputStream(input.buffered()).use { zip ->
                var count = 0
                while (true) {
                    val entry = zip.nextEntry ?: break
                    count++
                    if (count > 2501 || entry.isDirectory) throw IOException("Nieprawidłowa liczba elementów kopii")
                    if (count == 1) {
                        if (entry.name != "manifest.json") throw IOException("Brak nagłówka Librarium")
                        val parsedManifest = JSONObject(String(readBounded(zip, manifestLimit), Charsets.UTF_8))
                        manifest = parsedManifest
                        if (parsedManifest.optString("app") != "Librarium" || parsedManifest.optInt("version") !in 1..10)
                            throw IOException("Nieobsługiwana wersja kopii")
                        val files = parsedManifest.getJSONArray("files")
                        val bookRows = parsedManifest.getJSONObject("tables").getJSONArray("books")
                        if (files.length() > 2500 || files.length() != bookRows.length())
                            throw IOException("Niespójny spis plików")
                        val bookIds = mutableSetOf<String>()
                        for (i in 0 until files.length()) {
                            val o = files.getJSONObject(i)
                            val id = o.getString("id")
                            val name = o.getString("entry")
                            val hash = o.getString("sha256")
                            val length = o.getLong("size")
                            if (id.isBlank() || !bookIds.add(id) ||
                                !Regex("books/[0-9]{5}\\.(epub|pdf|cbz)").matches(name) ||
                                !Regex("[a-f0-9]{64}").matches(hash) ||
                                length <= 0 || length > bookLimit || expected.containsKey(name))
                                throw IOException("Nieprawidłowe dane kopii")
                            expected[name] = BookEntry(id, name, hash, length)
                        }
                        val idsInSql = (0 until bookRows.length()).map {
                            bookRows.getJSONObject(it).getString("id")
                        }
                        if (idsInSql.size != idsInSql.toSet().size ||
                            idsInSql.toSet() != bookIds) throw IOException("Niespójne identyfikatory książek")
                    } else {
                        val item = expected[entry.name] ?: throw IOException("Nieznany element ZIP")
                        if (staged.containsKey(entry.name)) throw IOException("Powielony plik ZIP")
                        val temporary = File(staging, item.name.substringAfterLast('/'))
                        val md = MessageDigest.getInstance("SHA-256")
                        var bytes = 0L
                        temporary.outputStream().use { output ->
                            val buffer = ByteArray(32768)
                            while (true) {
                                val n = zip.read(buffer)
                                if (n < 0) break
                                bytes += n
                                payload += n
                                if (bytes > item.size || payload > archiveLimit)
                                    throw IOException("Przekroczono dozwolony rozmiar kopii")
                                output.write(buffer, 0, n)
                                md.update(buffer, 0, n)
                            }
                        }
                        val digest = md.digest().joinToString("") { "%02x".format(it) }
                        if (bytes != item.size || digest != item.sha)
                            throw IOException("Uszkodzone dane książki w archiwum")
                        // A matching hash does not establish that a payload is a valid book.
                        if (item.name.endsWith(".pdf")) {
                            val header = ByteArray(5)
                            temporary.inputStream().use { source ->
                                if (source.read(header) != 5 ||
                                    String(header, Charsets.US_ASCII) != "%PDF-")
                                    throw IOException("Kopia zawiera nieprawidłowy PDF")
                            }
                        } else if (item.name.endsWith(".cbz")) {
                            val header = ByteArray(2)
                            temporary.inputStream().use { source ->
                                if (source.read(header) != 2 ||
                                    header[0] != 'P'.code.toByte() || header[1] != 'K'.code.toByte())
                                    throw IOException("Kopia zawiera nieprawidłowy CBZ")
                            }
                        } else {
                            EpubArchive(temporary).use { it.metadata() }
                        }
                        staged[item.name] = temporary
                    }
                    zip.closeEntry()
                }
            }
            val parsed = manifest ?: throw IOException("Pusta kopia")
            if (staged.size != expected.size) throw IOException("Brak plików z kopii")
            return merge(parsed.getJSONObject("tables"),
                parsed.optJSONObject("preferences") ?: JSONObject(), expected.values, staged)
        } finally {
            staging.deleteRecursively()
        }
    }

    private fun merge(data: JSONObject, preferences: JSONObject,
                      list: Collection<BookEntry>, files: Map<String, File>): RestoreResult {
        val sql = helper.writableDatabase
        val idMap = mutableMapOf<String, String>()
        val collectionIds = mutableMapOf<Long, Long>()
        val created = mutableListOf<File>()
        val bySha = helper.allBooks().mapNotNull { book ->
            book.checksum?.let { it to book.id }
        }.toMap().toMutableMap()
        val index = list.associateBy { it.id }
        var added = 0
        var reused = 0
        var notes = 0
        var shelves = 0
        var committed = false
        try {
            sql.transaction {
                val books = data.getJSONArray("books")
            for (i in 0 until books.length()) {
                val row = books.getJSONObject(i)
                val oldId = row.getString("id")
                val item = index[oldId] ?: throw IOException("Brakuje pozycji książki")
                val existing = bySha[item.sha]
                if (existing != null) {
                    idMap[oldId] = existing
                    reused++
                    continue
                }
                val format = row.getString("format").lowercase()
                if (format !in supportedFormats ||
                    !item.name.endsWith("." + format)) throw IOException("Błędny format")
                val id = UUID.randomUUID().toString()
                val booksDir = File(context.filesDir, "books")
                if (!booksDir.exists() && !booksDir.mkdirs())
                    throw IOException("Nie można zapisać plików")
                val target = File(booksDir, "$id.$format")
                val stagedFile = files[item.name] ?: throw IOException("Brak pliku książki w archiwum: ${item.name}")
                stagedFile.copyTo(target, overwrite = false)
                created += target
                val value = contentValues(row).apply {
                    put("id", id)
                    put("path", target.absolutePath)
                    put("checksum", item.sha)
                }
                sql.insertOrThrow("books", null, value)
                bySha[item.sha] = id
                idMap[oldId] = id
                added++
            }
            val collectionRows = data.getJSONArray("collections")
            for (i in 0 until collectionRows.length()) {
                val row = collectionRows.getJSONObject(i)
                val name = row.getString("name")
                val prior = sql.rawQuery(
                    "SELECT id FROM collections WHERE name=? COLLATE NOCASE LIMIT 1",
                    arrayOf(name)
                ).use { c -> if (c.moveToFirst()) c.getLong(0) else null }
                val current = if (prior != null) prior else {
                    shelves++
                    sql.insertOrThrow("collections", null, contentValues(row).apply { remove("id") })
                }
                collectionIds[row.getLong("id")] = current
            }
            val memberships = data.getJSONArray("collection_books")
            for (i in 0 until memberships.length()) {
                val row = memberships.getJSONObject(i)
                val bookId = idMap[row.getString("book_id")] ?: continue
                val collectionId = collectionIds[row.getLong("collection_id")] ?: continue
                sql.insertWithOnConflict("collection_books", null, ContentValues().apply {
                    put("book_id", bookId)
                    put("collection_id", collectionId)
                }, SQLiteDatabase.CONFLICT_IGNORE)
            }
            // Version 1 archives had no tags. Version 2 preserves them across devices.
            val tagRows = data.optJSONArray("book_tags") ?: JSONArray()
            for (i in 0 until tagRows.length()) {
                val row = tagRows.getJSONObject(i)
                val mappedId = idMap[row.optString("book_id")] ?: continue
                val tag = row.optString("tag").trim()
                if (tag.length !in 1..60) continue
                sql.insertWithOnConflict("book_tags", null, ContentValues().apply {
                    put("book_id", mappedId)
                    put("tag", tag)
                }, SQLiteDatabase.CONFLICT_IGNORE)
            }
            // Global offline dictionary entries can be merged without mapping book IDs.
            val dictionaryRows = data.optJSONArray("dictionary_entries") ?: JSONArray()
            for (i in 0 until minOf(dictionaryRows.length(), 60_000)) {
                val row = dictionaryRows.optJSONObject(i) ?: continue
                val term = row.optString("term").trim().take(120)
                val definition = row.optString("definition").trim().take(1800)
                if (term.isBlank() || definition.isBlank()) continue
                sql.insertWithOnConflict("dictionary_entries", null, ContentValues().apply {
                    put("term", term); put("definition", definition)
                }, SQLiteDatabase.CONFLICT_IGNORE)
            }
            if (hasTable(sql, "vocab_flashcards")) {
                val flashcardRows = data.optJSONArray("vocab_flashcards") ?: JSONArray()
                for (i in 0 until minOf(flashcardRows.length(), 60_000)) {
                    val row = flashcardRows.optJSONObject(i) ?: continue
                    val term = row.optString("term").trim().take(120)
                    val definition = row.optString("definition").trim().take(1800)
                    if (term.isBlank() || definition.isBlank()) continue
                    mergeFlashcardRow(
                        sql = sql,
                        term = term,
                        definition = definition,
                        bookTitle = row.optString("book_title").trim().take(200),
                        mastery = row.optInt("mastery", 0).coerceAtLeast(0),
                        nextReviewAt = row.optLong("next_review_at", 0L).coerceAtLeast(0L),
                        createdAt = row.optLong("created_at", System.currentTimeMillis()).coerceAtLeast(0L)
                    )
                }
            }
            for (table in listOf("bookmarks", "reader_notes", "reading_sessions")) {
                val rows = data.getJSONArray(table)
                for (i in 0 until rows.length()) {
                    val row = rows.getJSONObject(i)
                    val bookId = idMap[row.getString("book_id")] ?: continue
                    val unique = when (table) {
                        "bookmarks" -> listOf("book_id", "chapter", "scroll_y", "label", "fraction")
                        "reader_notes" -> listOf("book_id", "chapter", "fraction", "quote", "comment", "created_at")
                        else -> listOf("book_id", "seconds", "started_at")
                    }
                    val parts = mutableListOf<String>()
                    val parameters = mutableListOf<String>()
                    for (key in unique) {
                        if (key != "book_id" && row.isNull(key)) {
                            parts += key + " IS NULL"
                        } else {
                            parts += key + "=?"
                            parameters += if (key == "book_id") bookId else row.get(key).toString()
                        }
                    }
                    val exists = sql.rawQuery("SELECT 1 FROM " + table + " WHERE " +
                        parts.joinToString(" AND ") + " LIMIT 1", parameters.toTypedArray())
                        .use { it.moveToFirst() }
                    if (!exists) {
                        sql.insertOrThrow(table, null, contentValues(row).apply {
                            remove("id")
                            put("book_id", bookId)
                        })
                        if (table == "reader_notes") notes++
                    }
                }
            }
            val reviewRows = data.optJSONArray("book_reviews") ?: JSONArray()
            if (reviewRows.length() > 0 && hasTable(sql, "book_reviews")) {
                val seenReviews = helper.allBookReviews().keys.toMutableSet()
                for (i in 0 until minOf(reviewRows.length(), 25_000)) {
                    val row = reviewRows.optJSONObject(i) ?: continue
                    val mappedBookId = idMap[row.optString("book_id")] ?: continue
                    if (!seenReviews.add(mappedBookId)) continue
                    val rating = row.optInt("rating", 0).coerceIn(0, 5)
                    val reviewText = row.optString("review", "")
                    val finishedAt = row.optLong("finished_at", 0L).coerceAtLeast(0L)
                    helper.saveBookReview(mappedBookId, rating, reviewText, finishedAt)
                }
            }
            val wishlistRows = data.optJSONArray("catalog_wishlist") ?: JSONArray()
            if (wishlistRows.length() > 0 && hasTable(sql, "catalog_wishlist")) {
                val seenWishlist = helper.wishlistItems()
                    .map {
                        it.title.trim().take(240).lowercase(Locale.ROOT) to
                            it.author.trim().take(200).lowercase(Locale.ROOT)
                    }
                    .toMutableSet()
                for (i in 0 until minOf(wishlistRows.length(), 10_000)) {
                    val row = wishlistRows.optJSONObject(i) ?: continue
                    val title = row.optString("title", "").trim().take(240)
                    if (title.isBlank()) continue
                    val author = row.optString("author", "").trim().take(200)
                    val key = title.lowercase(Locale.ROOT) to author.lowercase(Locale.ROOT)
                    if (!seenWishlist.add(key)) continue
                    val format = row.optString("format", "").trim()
                    val sourceHint = row.optString("source_hint", "").trim()
                    helper.addToWishlist(title, author, format, sourceHint)
                }
            }
            val characterRows = data.optJSONArray("book_characters") ?: JSONArray()
            if (characterRows.length() > 0 && hasTable(sql, "book_characters")) {
                val validCategories = setOf("character", "faction", "location", "artifact")
                val seenCharacters = helper.allCharactersSnapshot()
                    .map { entry ->
                        val cat = entry.category.trim().lowercase(Locale.ROOT)
                            .takeIf { it in validCategories } ?: "character"
                        Triple(
                            entry.bookId,
                            entry.name.trim().replace(Regex("\\s+"), " ").take(120).lowercase(Locale.ROOT),
                            cat
                        )
                    }
                    .toMutableSet()
                for (i in 0 until minOf(characterRows.length(), 25_000)) {
                    val row = characterRows.optJSONObject(i) ?: continue
                    val mappedBookId = idMap[row.optString("book_id")] ?: continue
                    val cleanName = row.optString("name", "").trim()
                        .replace(Regex("\\s+"), " ")
                        .take(120)
                    if (cleanName.isBlank()) continue
                    val rawCategory = row.optString("category", "character").trim().lowercase(Locale.ROOT)
                    val cleanCategory = rawCategory.takeIf { it in validCategories } ?: "character"
                    val key = Triple(mappedBookId, cleanName.lowercase(Locale.ROOT), cleanCategory)
                    if (!seenCharacters.add(key)) continue
                    helper.upsertCharacter(
                        bookId = mappedBookId,
                        name = cleanName,
                        category = cleanCategory,
                        description = row.optString("description", ""),
                        emblemColor = row.optInt("emblem_color", 0),
                        firstChapter = row.optInt("first_chapter", 0)
                    )
                }
            }
            }
            committed = true
        } finally {
            if (!committed) created.forEach { it.delete() }
        }
        restorePreferences(preferences, idMap)
        return RestoreResult(added, reused, notes, shelves)
    }

    private fun mergeFlashcardRow(
        sql: SQLiteDatabase,
        term: String,
        definition: String,
        bookTitle: String,
        mastery: Int,
        nextReviewAt: Long,
        createdAt: Long
    ) {
        val existing = sql.rawQuery(
            "SELECT id, definition, book_title, mastery, next_review_at, created_at FROM vocab_flashcards WHERE term=? COLLATE NOCASE LIMIT 1",
            arrayOf(term)
        ).use { c ->
            if (c.moveToFirst()) {
                ExistingFlashcardRow(
                    id = c.getLong(0),
                    definition = c.getString(1),
                    bookTitle = c.getString(2),
                    mastery = c.getInt(3),
                    nextReviewAt = c.getLong(4),
                    createdAt = c.getLong(5)
                )
            } else {
                null
            }
        }
        if (existing == null) {
            sql.insertWithOnConflict("vocab_flashcards", null, ContentValues().apply {
                put("term", term)
                put("definition", definition)
                put("book_title", bookTitle)
                put("mastery", mastery)
                put("next_review_at", nextReviewAt)
                put("created_at", createdAt)
            }, SQLiteDatabase.CONFLICT_IGNORE)
            return
        }
        val mergedMastery = maxOf(existing.mastery, mastery)
        val mergedNextReviewAt = maxOf(existing.nextReviewAt, nextReviewAt)
        val mergedDef = existing.definition.ifBlank { definition }
        val mergedBook = existing.bookTitle.ifBlank { bookTitle }
        val mergedCreatedAt = when {
            existing.createdAt <= 0L -> createdAt
            createdAt <= 0L -> existing.createdAt
            else -> minOf(existing.createdAt, createdAt)
        }
        if (mergedMastery != existing.mastery ||
            mergedNextReviewAt != existing.nextReviewAt ||
            mergedDef != existing.definition ||
            mergedBook != existing.bookTitle ||
            mergedCreatedAt != existing.createdAt
        ) {
            sql.update(
                "vocab_flashcards",
                ContentValues().apply {
                    put("definition", mergedDef)
                    put("book_title", mergedBook)
                    put("mastery", mergedMastery)
                    put("next_review_at", mergedNextReviewAt)
                    put("created_at", mergedCreatedAt)
                },
                "id=?",
                arrayOf(existing.id.toString())
            )
        }
    }

    private fun hasTable(db: SQLiteDatabase, tableName: String): Boolean =
        db.rawQuery(
            "SELECT 1 FROM sqlite_master WHERE type='table' AND name=? LIMIT 1",
            arrayOf(tableName)
        ).use { it.moveToFirst() }

    private fun rows(db: SQLiteDatabase, name: String): JSONArray =
        db.rawQuery("SELECT * FROM " + name, null).use { cursor ->
            JSONArray().apply {
                while (cursor.moveToNext()) {
                    val row = JSONObject()
                    for (i in 0 until cursor.columnCount) {
                        val value: Any = when (cursor.getType(i)) {
                            Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                            Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(i)
                            Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(i)
                            Cursor.FIELD_TYPE_STRING -> cursor.getString(i)
                            else -> throw IOException("Nieobsługiwany typ danych")
                        }
                        row.put(cursor.getColumnName(i), value)
                    }
                    put(row)
                }
            }
        }

    private fun contentValues(row: JSONObject): ContentValues = ContentValues().apply {
        val keys = row.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            when (val value = row.get(key)) {
                JSONObject.NULL -> putNull(key)
                is Int -> put(key, value)
                is Long -> put(key, value)
                is Float -> put(key, value)
                is Double -> put(key, value)
                is Boolean -> put(key, if (value) 1 else 0)
                else -> put(key, value.toString())
            }
        }
    }

    private fun savePreferences(): JSONObject = JSONObject().apply {
        ReadingRewards.totalSeconds(context) { helper.readingTimeSeconds() }
        for (name in listOf("settings", "reader_settings", "reading_goals", "library_shelf", "library_view", "reading_rewards")) {
            val stored = context.getSharedPreferences(name, Context.MODE_PRIVATE)
            val body = JSONObject()
            for ((key, value) in stored.all) {
                // Deliberately exclude source domains, credentials and transient setup flags.
                if (name == "settings" && key !in allowedSettingsKeys) continue
                val item = when (value) {
                    is Boolean -> JSONObject().put("kind", "bool").put("value", value)
                    is Int -> JSONObject().put("kind", "int").put("value", value)
                    is Long -> JSONObject().put("kind", "long").put("value", value)
                    is Float -> JSONObject().put("kind", "float").put("value", value.toDouble())
                    is String -> JSONObject().put("kind", "string").put("value", value)
                    is Set<*> -> JSONObject().put("kind", "set")
                        .put("value", JSONArray(value.filterIsInstance<String>()))
                    else -> null
                }
                if (item != null) body.put(key, item)
            }
            if (name == "reading_rewards") {
                if (!body.has("daily_pet_gift_date")) {
                    body.put("daily_pet_gift_date", JSONObject().put("kind", "string").put("value", ""))
                }
                if (!body.has("claimed_world_chests")) {
                    body.put(
                        "claimed_world_chests",
                        JSONObject().put("kind", "set").put("value", JSONArray(ReadingGame.claimedWorldChests(context)))
                    )
                }
            }
            put(name, body)
        }
        put("reading_alchemy", ReadingAlchemy.prefsSnapshotJson(context))
        put("companion_evolution", CompanionEvolution.prefsSnapshotJson(context))
        put("reading_expeditions", ReadingExpeditionStore.prefsSnapshotJson(context))
        put("sanctuary_events", SanctuaryDailyEvent.prefsSnapshotJson(context))
        put("hero_profile", HeroProfilePrefs.prefsSnapshotJson(context))
    }

    private fun restorePreferences(input: JSONObject, map: Map<String, String>) {
        val rewardsJson = input.optJSONObject("reading_rewards")
        val restoredSeconds = rewardsJson?.optJSONObject("lifetime_credited_seconds")
            ?.takeIf { it.optString("kind") == "long" || it.optString("kind") == "int" }
            ?.optLong("value")
        val restoredPet = rewardsJson?.optJSONObject("selected_pet_level")
            ?.takeIf { it.optString("kind") == "int" }
            ?.optInt("value")
        val mergedSeconds = ReadingRewards.mergeBackupRewards(
            context = context,
            maxExistingReadingSeconds = { helper.readingTimeSeconds() },
            restoredSeconds = restoredSeconds,
            restoredSelectedPet = restoredPet
        )
        if (rewardsJson != null) {
            ReadingGame.mergeBackupPreferences(context, rewardsJson, mergedSeconds)
        }
        input.optJSONObject("reading_alchemy")?.let { alchemyJson ->
            ReadingAlchemy.mergeBackupJson(context, alchemyJson)
        }
        input.optJSONObject("companion_evolution")?.let { evoJson ->
            CompanionEvolution.restoreFromBackup(context, evoJson)
        }
        input.optJSONObject("reading_expeditions")?.let { expeditionJson ->
            ReadingExpeditionStore.restoreFromBackup(context, expeditionJson)
        }
        input.optJSONObject("sanctuary_events")?.let { sanctuaryJson ->
            SanctuaryDailyEvent.restoreFromBackup(context, sanctuaryJson)
        }
        input.optJSONObject("hero_profile")?.let { heroJson ->
            HeroProfilePrefs.restoreFromBackup(context, heroJson)
        }
        val unlockedLevel = ReadingRewards.progress(
            ReadingRewards.totalEffectiveSeconds(context, mergedSeconds)
        ).level

        for (name in listOf("settings", "reader_settings", "reading_goals", "library_shelf", "library_view")) {
            val source = input.optJSONObject(name) ?: continue
            val pref = context.getSharedPreferences(name, Context.MODE_PRIVATE)
            val changes = pref.edit()
            val keys = source.keys()
            while (keys.hasNext()) {
                val original = keys.next()
                if (name == "settings" && original !in allowedSettingsKeys) continue
                val prefix = if (name == "reader_settings")
                    map.keys.firstOrNull { original.startsWith(it + ".") } else null
                val key = if (prefix != null) map[prefix] + original.substring(prefix.length) else original
                val value = source.optJSONObject(original) ?: continue
                if (name == "library_shelf" && key == "favorites") {
                    val set = pref.getStringSet(key, emptySet()).orEmpty().toMutableSet()
                    val arr = value.optJSONArray("value") ?: continue
                    for (i in 0 until arr.length()) map[arr.optString(i)]?.let { set.add(it) }
                    changes.putStringSet(key, set)
                } else if (!pref.contains(key)) {
                    if (name == "settings" && key == "uiPalette") {
                        val paletteId = value.optInt("value", 0).coerceIn(0, 11)
                        if (ReadingRewards.isThemeUnlocked(context, paletteId, unlockedLevel)) {
                            changes.putInt(key, paletteId)
                        }
                    } else when (value.optString("kind")) {
                        "bool" -> changes.putBoolean(key, value.optBoolean("value"))
                        "int" -> changes.putInt(key, value.optInt("value"))
                        "long" -> changes.putLong(key, value.optLong("value"))
                        "float" -> changes.putFloat(key, value.optDouble("value").toFloat())
                        "string" -> changes.putString(key, value.optString("value"))
                        "set" -> {
                            val array = value.optJSONArray("value") ?: continue
                            changes.putStringSet(key,
                                (0 until array.length()).map { array.optString(it) }.toSet())
                        }
                    }
                }
            }
            if (!changes.commit()) throw IOException("Nie można odtworzyć ustawień")
        }
    }

    private fun readBounded(input: InputStream, maximum: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) return output.toByteArray()
            if (output.size() + n > maximum) throw IOException("Zbyt duża lista danych kopii")
            output.write(buffer, 0, n)
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(32768)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
