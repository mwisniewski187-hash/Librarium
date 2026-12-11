package pl.librarium.reader

import java.net.URLDecoder
import java.util.Locale

data class EpubFootnote(
    val id: String,
    val label: String,
    val text: String
)

/**
 * Pure-Kotlin EPUB2/EPUB3 XHTML footnote extractor.
 * Safe for JVM unit tests and offline reading without DOM/network access.
 */
object EpubFootnoteExtractor {

    private val VOID_TAGS = setOf(
        "area", "base", "br", "col", "embed", "hr", "img", "input",
        "link", "meta", "param", "source", "track", "wbr"
    )
    private val BLOCK_BREAK_TAGS = setOf(
        "p", "div", "li", "br", "tr", "blockquote", "h1", "h2", "h3", "h4", "h5", "h6", "section", "aside"
    )
    private val SCRIPT_OR_STYLE_REGEX = Regex("(?is)<(script|style)\\b[^>]*>.*?</\\1\\s*>")
    private val COMMENT_REGEX = Regex("(?s)<!--.*?-->")
    private val TAG_REGEX = Regex("<(/?)([a-zA-Z][a-zA-Z0-9:_-]*)([^<>]*)>")
    private val ATTR_REGEX = Regex("""([a-zA-Z_:][a-zA-Z0-9_.:-]*)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'=<>`]+))""")
    private val ENTITY_REGEX = Regex("&([a-zA-Z][a-zA-Z0-9]*|#\\d+|#[xX][0-9a-fA-F]+);")
    private val FN_ID_PATTERN = Regex("^(fn|footnote|endnote|przypis|note[-_]?\\d+)[-_0-9a-zA-Z.:]*$", RegexOption.IGNORE_CASE)
    private val TRAILING_DIGITS_REGEX = Regex(".*?(\\d+)$")

    private val NAMED_ENTITIES = mapOf(
        "nbsp" to " ",
        "ensp" to " ",
        "emsp" to " ",
        "thinsp" to " ",
        "amp" to "&",
        "lt" to "<",
        "gt" to ">",
        "quot" to "\"",
        "apos" to "'",
        "ndash" to "–",
        "mdash" to "—",
        "hellip" to "…",
        "lsquo" to "‘",
        "rsquo" to "’",
        "sbquo" to "‚",
        "ldquo" to "“",
        "rdquo" to "”",
        "bdquo" to "„",
        "laquo" to "«",
        "raquo" to "»",
        "lsaquo" to "‹",
        "rsaquo" to "›",
        "copy" to "©",
        "reg" to "®",
        "trade" to "™",
        "sect" to "§",
        "para" to "¶",
        "bull" to "•",
        "middot" to "·",
        "dagger" to "†",
        "Dagger" to "‡",
        "times" to "×",
        "divide" to "÷",
        "minus" to "−",
        "plusmn" to "±",
        "deg" to "°",
        "euro" to "€",
        "pound" to "£",
        "yen" to "¥",
        "cent" to "¢",
        "larr" to "←",
        "uarr" to "↑",
        "rarr" to "→",
        "darr" to "↓",
        "oacute" to "ó",
        "Oacute" to "Ó",
        "aogon" to "ą",
        "Aogon" to "Ą",
        "cacute" to "ć",
        "Cacute" to "Ć",
        "eogon" to "ę",
        "Eogon" to "Ę",
        "lstrok" to "ł",
        "Lstrok" to "Ł",
        "nacute" to "ń",
        "Nacute" to "Ń",
        "sacute" to "ś",
        "Sacute" to "Ś",
        "zacute" to "ź",
        "Zacute" to "Ź",
        "zdot" to "ż",
        "Zdot" to "Ż"
    )

    fun extractFootnotes(html: String): List<EpubFootnote> {
        if (html.isBlank()) return emptyList()
        val sanitized = sanitizeMarkup(html)
        val matches = TAG_REGEX.findAll(sanitized).toList()
        if (matches.isEmpty()) return emptyList()

        val result = mutableListOf<EpubFootnote>()
        val seenIds = mutableSetOf<String>()
        var i = 0
        while (i < matches.size) {
            val tagMatch = matches[i]
            val isClosing = tagMatch.groupValues[1] == "/"
            val tagName = tagMatch.groupValues[2].lowercase(Locale.ROOT)
            val attrRaw = tagMatch.groupValues[3]
            val selfClosing = !isClosing && (attrRaw.trimEnd().endsWith("/") || tagName in VOID_TAGS)

            if (isClosing || selfClosing) {
                i++
                continue
            }

            val attrs = parseAttributes(attrRaw)
            if (!isFootnoteElement(tagName, attrs)) {
                i++
                continue
            }

            val endMatchIndex = findClosingTagIndex(matches, i, tagName)
            val contentStart = tagMatch.range.last + 1
            val contentEnd = if (endMatchIndex in (i + 1) until matches.size) {
                matches[endMatchIndex].range.first
            } else {
                sanitized.length
            }

            if (contentEnd > contentStart) {
                val innerHtml = sanitized.substring(contentStart, contentEnd)
                val cleanText = cleanHtmlText(innerHtml)
                if (cleanText.isNotBlank()) {
                    val rawId = (attrs["id"] ?: attrs["xml:id"]).orEmpty().trim()
                    val resolvedId = rawId.ifBlank { "fn-${result.size + 1}" }
                    if (seenIds.add(resolvedId)) {
                        val label = deriveLabel(resolvedId, result.size + 1, innerHtml, cleanText)
                        result += EpubFootnote(
                            id = resolvedId,
                            label = label,
                            text = cleanText
                        )
                    }
                }
            }

            i = if (endMatchIndex > i) {
                val endMatch = matches.getOrNull(endMatchIndex)
                if (endMatch != null && endMatch.groupValues[1] == "/" &&
                    endMatch.groupValues[2].lowercase(Locale.ROOT) == tagName
                ) {
                    endMatchIndex + 1
                } else {
                    endMatchIndex
                }
            } else {
                i + 1
            }
        }
        return result
    }

    fun findFootnoteByHref(html: String, hrefOrId: String): EpubFootnote? {
        if (html.isBlank() || hrefOrId.isBlank()) return null
        val targetId = extractTargetId(hrefOrId) ?: return null

        val extracted = extractFootnotes(html)
        extracted.firstOrNull { it.id == targetId }?.let { return it }
        extracted.firstOrNull { it.id.equals(targetId, ignoreCase = true) }?.let { return it }

        val sanitized = sanitizeMarkup(html)
        val matches = TAG_REGEX.findAll(sanitized).toList()
        val exactMatch = findElementById(sanitized, matches, targetId, ignoreCase = false)
            ?: findElementById(sanitized, matches, targetId, ignoreCase = true)
        return exactMatch
    }

    private fun extractTargetId(hrefOrId: String): String? {
        val trimmed = hrefOrId.trim()
        if (trimmed.isEmpty()) return null
        val beforeHash = trimmed.substringBefore('#').trim()
        if (beforeHash.startsWith("//") ||
            beforeHash.startsWith("http:", ignoreCase = true) ||
            beforeHash.startsWith("https:", ignoreCase = true) ||
            beforeHash.startsWith("javascript:", ignoreCase = true) ||
            beforeHash.startsWith("data:", ignoreCase = true) ||
            beforeHash.startsWith("mailto:", ignoreCase = true)
        ) {
            return null
        }
        val fragment = if ('#' in trimmed) trimmed.substringAfter('#') else trimmed
        val decoded = runCatching { URLDecoder.decode(fragment, "UTF-8") }.getOrElse { fragment }
        return decoded.trim().takeIf { it.isNotEmpty() && it.length <= 160 }
    }

    private fun findElementById(
        sanitized: String,
        matches: List<MatchResult>,
        targetId: String,
        ignoreCase: Boolean
    ): EpubFootnote? {
        for (i in matches.indices) {
            val tagMatch = matches[i]
            if (tagMatch.groupValues[1] == "/") continue
            val tagName = tagMatch.groupValues[2].lowercase(Locale.ROOT)
            val attrRaw = tagMatch.groupValues[3]
            if (attrRaw.trimEnd().endsWith("/") || tagName in VOID_TAGS) continue
            val attrs = parseAttributes(attrRaw)
            val id = (attrs["id"] ?: attrs["xml:id"]).orEmpty().trim()
            if (id.isEmpty()) continue
            val same = if (ignoreCase) id.equals(targetId, ignoreCase = true) else id == targetId
            if (!same) continue

            val endMatchIndex = findClosingTagIndex(matches, i, tagName)
            val contentStart = tagMatch.range.last + 1
            val contentEnd = if (endMatchIndex in (i + 1) until matches.size) {
                matches[endMatchIndex].range.first
            } else {
                sanitized.length
            }
            if (contentEnd <= contentStart) continue
            val innerHtml = sanitized.substring(contentStart, contentEnd)
            val cleanText = cleanHtmlText(innerHtml)
            if (cleanText.isNotBlank()) {
                return EpubFootnote(
                    id = id,
                    label = deriveLabel(id, 1, innerHtml, cleanText),
                    text = cleanText
                )
            }
        }
        return null
    }

    private fun sanitizeMarkup(html: String): String =
        html.replace(SCRIPT_OR_STYLE_REGEX, " ")
            .replace(COMMENT_REGEX, " ")

    private fun parseAttributes(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        val attrs = linkedMapOf<String, String>()
        for (match in ATTR_REGEX.findAll(raw)) {
            val key = match.groupValues[1].lowercase(Locale.ROOT)
            val value = match.groupValues[2].ifEmpty {
                match.groupValues[3].ifEmpty { match.groupValues[4] }
            }
            attrs[key] = decodeEntities(value)
        }
        return attrs
    }

    private fun isFootnoteElement(tagName: String, attrs: Map<String, String>): Boolean {
        val epubTypeTokens = attrs["epub:type"].orEmpty().lowercase(Locale.ROOT).split(Regex("\\s+"))
        if ("footnote" in epubTypeTokens || "rearnote" in epubTypeTokens) return true

        val roleTokens = attrs["role"].orEmpty().lowercase(Locale.ROOT).split(Regex("\\s+"))
        if ("doc-footnote" in roleTokens || "doc-endnote" in roleTokens) return true

        val id = (attrs["id"] ?: attrs["xml:id"]).orEmpty().trim()
        val classTokens = attrs["class"].orEmpty().lowercase(Locale.ROOT).split(Regex("\\s+"))

        if (tagName == "aside" && id.isNotEmpty()) return true

        if (tagName == "div" &&
            classTokens.any { it == "footnote" || it == "endnote" || it == "footnote-item" }
        ) {
            return true
        }

        if ((tagName == "li" || tagName == "p") &&
            (FN_ID_PATTERN.matches(id) || classTokens.any { it == "footnote" || it == "endnote" })
        ) {
            return true
        }

        return false
    }

    private fun findClosingTagIndex(
        matches: List<MatchResult>,
        openIndex: Int,
        targetTag: String
    ): Int {
        var depth = 1
        var j = openIndex + 1
        while (j < matches.size) {
            val next = matches[j]
            val closing = next.groupValues[1] == "/"
            val name = next.groupValues[2].lowercase(Locale.ROOT)
            val attrRaw = next.groupValues[3]
            val selfClosing = !closing && (attrRaw.trimEnd().endsWith("/") || name in VOID_TAGS)

            if (!selfClosing) {
                if (name == targetTag) {
                    if (closing) {
                        depth--
                        if (depth == 0) return j
                    } else {
                        // Implicit close for unclosed <p> or <li> when a sibling <p>/<li> opens at depth 1.
                        if ((targetTag == "p" || targetTag == "li") && depth == 1) {
                            return j
                        }
                        depth++
                    }
                } else if (closing && depth == 1 && (targetTag == "p" || targetTag == "li") &&
                    name in setOf("ol", "ul", "div", "section", "aside", "body")
                ) {
                    return j
                }
            }
            j++
        }
        return matches.size
    }

    internal fun cleanHtmlText(innerHtml: String): String {
        val withBreaks = innerHtml.replace(TAG_REGEX) { match ->
            val tag = match.groupValues[2].lowercase(Locale.ROOT)
            if (tag in BLOCK_BREAK_TAGS) " " else ""
        }
        val decoded = decodeEntities(withBreaks)
        return decoded
            .replace('\u00A0', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
            .replace(Regex("\\s*[↩↵↑]+$"), "")
            .trim()
            .take(4000)
    }

    internal fun decodeEntities(input: String): String {
        if ('&' !in input) return input
        return ENTITY_REGEX.replace(input) { match ->
            val token = match.groupValues[1]
            when {
                token.startsWith("#x", ignoreCase = true) -> {
                    val code = token.substring(2).toIntOrNull(16)
                    code?.takeIf { it in 1..0x10FFFF }?.let { String(Character.toChars(it)) }
                        ?: match.value
                }
                token.startsWith("#") -> {
                    val code = token.substring(1).toIntOrNull(10)
                    code?.takeIf { it in 1..0x10FFFF }?.let { String(Character.toChars(it)) }
                        ?: match.value
                }
                else -> NAMED_ENTITIES[token]
                    ?: NAMED_ENTITIES[token.lowercase(Locale.ROOT)]
                    ?: match.value
            }
        }
    }

    private fun deriveLabel(
        id: String,
        ordinal: Int,
        innerHtml: String,
        cleanText: String
    ): String {
        val supMatch = Regex("(?is)^\\s*(?:<[^>]+>\\s*)*(?:<sup>|<span\\b[^>]*class=[\"'][^\"']*label[^\"']*[\"'][^>]*>)\\s*([0-9]+|[a-zA-Z*†‡])\\.?\\s*</(?:sup|span)>")
            .find(innerHtml)
        if (supMatch != null) return supMatch.groupValues[1]

        val prefixNum = Regex("^\\[?(\\d{1,3})]?[.)]?\\s+").find(cleanText)
        if (prefixNum != null) return prefixNum.groupValues[1]

        val idDigits = TRAILING_DIGITS_REGEX.find(id)?.groupValues?.getOrNull(1)
        if (!idDigits.isNullOrBlank()) return idDigits

        return if (id.length in 1..12 && !id.startsWith("fn-")) id else ordinal.toString()
    }
}
