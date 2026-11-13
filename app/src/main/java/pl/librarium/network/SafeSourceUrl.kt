package pl.librarium.network

import java.io.IOException
import java.net.URI

/** Validate user-provided provider endpoints and redirect targets before making requests. */
object SafeSourceUrl {
    private val domain = Regex("^[a-zA-Z0-9-]+(\\.[a-zA-Z0-9-]+)+$")

    fun https(url: String): URI {
        val parsed = try { URI(url) } catch (_: Exception) { throw IOException("Nieprawidłowy adres URL") }
        if (!parsed.scheme.equals("https", ignoreCase = true) || parsed.rawUserInfo != null ||
            parsed.host.isNullOrBlank() || parsed.port != -1) throw IOException("Wymagany publiczny adres HTTPS")
        val hostname = parsed.host.lowercase(java.util.Locale.ROOT)
        if (!validHost(hostname)) throw IOException("Niedozwolony host")
        return parsed
    }

    fun configuredDomain(value: String): String {
        val hostname = value.trim().removePrefix("https://").trimEnd('/').lowercase(java.util.Locale.ROOT)
        if (!validHost(hostname)) throw IOException("Podaj nazwę publicznej domeny, bez ścieżki")
        return hostname
    }

    fun isSafeHttps(url: String): Boolean = runCatching { https(url) }.isSuccess

    fun normalizeDomainOrNull(value: String): String? = runCatching { configuredDomain(value) }.getOrNull()

    fun isSameOrSubdomain(url: String, domain: String): Boolean {
        val parsed = runCatching { https(url) }.getOrNull() ?: return false
        val normalizedDomain = normalizeDomainOrNull(domain) ?: return false
        val host = parsed.host.lowercase(java.util.Locale.ROOT)
        return host == normalizedDomain || host.endsWith(".$normalizedDomain")
    }

    private fun validHost(value: String): Boolean {
        if (value.length > 253 || !domain.matches(value)) return false
        if (value.endsWith(".local") || value.endsWith(".internal") ||
            value.endsWith(".localhost") || value.endsWith(".test") || value.endsWith(".invalid")) return false
        if (value.split('.').any { it.startsWith('-') || it.endsWith('-') || it.length > 63 }) return false
        // Reject literal IPs; the application is intended to reach named public catalog services.
        if (value.matches(Regex("[0-9.]+"))) return false
        return true
    }
}
