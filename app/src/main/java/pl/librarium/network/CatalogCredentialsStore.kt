package pl.librarium.network

import android.content.Context
import androidx.core.content.edit

data class AnnaAccount(
    val domain: String,
    val memberKey: String = ""
)

/**
 * Persists user-configured catalog mirrors, Z-Library session cookies/tokens,
 * and optional Anna's Archive member keys in SharedPreferences (`catalog_accounts`).
 * Never stores plaintext passwords or hardcoded credentials.
 */
class CatalogCredentialsStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        const val PREFS_NAME = "catalog_accounts"
        private const val KEY_Z_DOMAIN = "z_domain"
        private const val KEY_Z_HOST = "z_host"
        private const val KEY_Z_USER_ID = "z_user_id"
        private const val KEY_Z_USER_KEY = "z_user_key"
        private const val KEY_Z_COOKIE_HEADER = "z_cookie_header"
        private const val KEY_ANNA_DOMAIN = "anna_domain"
        private const val KEY_ANNA_MEMBER_KEY = "anna_member_key"

        val DEFAULT_ANNA_MIRRORS = listOf(
            "annas-archive.org",
            "annas-archive.li",
            "annas-archive.se"
        )

        val KNOWN_ZLIBRARY_HOSTS = listOf(
            "z-lib.gs",
            "z-library.sk",
            "1lib.sk",
            "singlelogin.re",
            "z-lib.gd"
        )
    }

    fun loadZLibraryDomain(): String {
        val raw = prefs.getString(KEY_Z_DOMAIN, "").orEmpty()
        return SafeSourceUrl.normalizeDomainOrNull(raw) ?: ""
    }

    fun saveZLibraryDomain(domain: String) {
        val normalized = if (domain.isBlank()) "" else SafeSourceUrl.configuredDomain(domain)
        prefs.edit { putString(KEY_Z_DOMAIN, normalized) }
    }

    fun loadZLibrarySession(): ZLibrarySession? {
        val host = SafeSourceUrl.normalizeDomainOrNull(prefs.getString(KEY_Z_HOST, "").orEmpty())
            ?: return null
        val userId = prefs.getString(KEY_Z_USER_ID, "").orEmpty().trim()
        val userKey = prefs.getString(KEY_Z_USER_KEY, "").orEmpty().trim()
        val cookieHeader = prefs.getString(KEY_Z_COOKIE_HEADER, "").orEmpty().trim()
        val hasTokens = userId.matches(Regex("[0-9]{1,32}")) &&
            userKey.matches(Regex("[A-Za-z0-9_-]{8,512}"))
        if (!hasTokens && cookieHeader.isBlank()) return null
        return ZLibrarySession(
            host = host,
            userId = if (hasTokens) userId else "",
            userKey = if (hasTokens) userKey else "",
            cookieHeader = cookieHeader
        )
    }

    fun saveZLibrarySession(session: ZLibrarySession) {
        val host = SafeSourceUrl.configuredDomain(session.host)
        val cleanCookie = session.cookieHeader.replace("\r", "").replace("\n", "").trim()
        prefs.edit {
            putString(KEY_Z_HOST, host)
            putString(KEY_Z_USER_ID, session.userId.trim())
            putString(KEY_Z_USER_KEY, session.userKey.trim())
            putString(KEY_Z_COOKIE_HEADER, cleanCookie)
            if (loadZLibraryDomain().isBlank()) putString(KEY_Z_DOMAIN, host)
        }
    }

    fun clearZLibrarySession() {
        prefs.edit {
            remove(KEY_Z_HOST)
            remove(KEY_Z_USER_ID)
            remove(KEY_Z_USER_KEY)
            remove(KEY_Z_COOKIE_HEADER)
        }
    }

    fun loadAnnaDomain(): String {
        val raw = prefs.getString(KEY_ANNA_DOMAIN, "").orEmpty()
        return SafeSourceUrl.normalizeDomainOrNull(raw) ?: DEFAULT_ANNA_MIRRORS.first()
    }

    fun saveAnnaDomain(domain: String) {
        val normalized = if (domain.isBlank()) {
            DEFAULT_ANNA_MIRRORS.first()
        } else {
            SafeSourceUrl.configuredDomain(domain)
        }
        prefs.edit { putString(KEY_ANNA_DOMAIN, normalized) }
    }

    fun loadAnnaMemberKey(): String =
        prefs.getString(KEY_ANNA_MEMBER_KEY, "").orEmpty().trim()

    fun saveAnnaMemberKey(memberKey: String) {
        val clean = memberKey.replace("\r", "").replace("\n", "").trim().take(1024)
        prefs.edit {
            if (clean.isBlank()) remove(KEY_ANNA_MEMBER_KEY) else putString(KEY_ANNA_MEMBER_KEY, clean)
        }
    }

    fun clearAnnaMemberKey() {
        prefs.edit { remove(KEY_ANNA_MEMBER_KEY) }
    }

    fun loadAnnaAccount(): AnnaAccount = AnnaAccount(
        domain = loadAnnaDomain(),
        memberKey = loadAnnaMemberKey()
    )

    fun annaMirrorCandidates(preferredDomain: String = loadAnnaDomain()): List<String> =
        buildList {
            SafeSourceUrl.normalizeDomainOrNull(preferredDomain)?.let { add(it) }
            SafeSourceUrl.normalizeDomainOrNull(prefs.getString(KEY_ANNA_DOMAIN, "").orEmpty())?.let { add(it) }
            addAll(DEFAULT_ANNA_MIRRORS)
        }.distinct()

    fun zLibraryHostCandidates(preferredDomain: String = loadZLibraryDomain()): List<String> =
        buildList {
            SafeSourceUrl.normalizeDomainOrNull(preferredDomain)?.let { add(it) }
            SafeSourceUrl.normalizeDomainOrNull(prefs.getString(KEY_Z_HOST, "").orEmpty())?.let { add(it) }
            SafeSourceUrl.normalizeDomainOrNull(prefs.getString(KEY_Z_DOMAIN, "").orEmpty())?.let { add(it) }
            addAll(KNOWN_ZLIBRARY_HOSTS)
        }.distinct()

    suspend fun findWorkingZLibraryHost(
        preferredDomain: String = loadZLibraryDomain(),
        client: ShadowCatalogClient = ShadowCatalogClient()
    ): String? {
        val host = client.discoverWorkingDomain(preferredDomain, zLibraryHostCandidates(preferredDomain))
        if (host != null && loadZLibraryDomain().isBlank()) {
            saveZLibraryDomain(host)
        }
        return host
    }
}
