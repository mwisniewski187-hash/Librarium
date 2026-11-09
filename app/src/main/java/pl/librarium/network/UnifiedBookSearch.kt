package pl.librarium.network

import kotlinx.coroutines.async
import kotlinx.coroutines.supervisorScope

/**
 * Public-source federated search. One failed provider must not erase successful
 * results from the other providers. Each edition stays separately selectable.
 */
object UnifiedBookSearch {
    suspend fun search(query: String, remote: RemoteCatalog, opdsTemplate: String): List<CatalogBook> =
        supervisorScope {
            val clean = query.trim().take(150)
            if (clean.length < 2) return@supervisorScope emptyList()
            val work = listOf(
                async { runCatching { remote.searchGutenberg(clean) }.getOrDefault(emptyList()) },
                async { runCatching { remote.searchWolneLektury(clean) }.getOrDefault(emptyList()) },
                async { runCatching { remote.searchOpenLibrary(clean) }.getOrDefault(emptyList()) }
            ) + if (opdsTemplate.isNotBlank()) listOf(
                async { runCatching { OpdsCatalog().search(opdsTemplate, clean) }.getOrDefault(emptyList()) }
            ) else emptyList()
            rank(work.flatMap { it.await() }, clean)
        }

    fun rank(books: List<CatalogBook>, query: String): List<CatalogBook> {
        val key = query.trim().lowercase(java.util.Locale.ROOT)
        return books.distinctBy { it.provider to it.id }.sortedWith(
            compareByDescending<CatalogBook> {
                it.title.lowercase(java.util.Locale.ROOT).startsWith(key)
            }.thenByDescending {
                it.downloadUrl != null
            }.thenBy {
                it.title.lowercase(java.util.Locale.ROOT)
            }.thenBy { it.provider }
        ).take(90)
    }
}
