package pl.librarium.reader

import android.content.Context
import androidx.core.content.edit
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Intensity levels for Bionic Reading bolding inside EPUB chapters.
 */
internal enum class BionicStrength(val level: Int, val labelPl: String) {
    OFF(0, "Wył."),
    LIGHT(1, "Lekki"),
    MEDIUM(2, "Średni"),
    STRONG(3, "Mocny");

    companion object {
        fun fromLevel(level: Int): BionicStrength =
            entries.firstOrNull { it.level == level } ?: OFF
    }
}

/**
 * Persisted configuration for reader focus aids: Bionic Reading (EPUB) and the Reading Ruler.
 */
internal data class ReadingFocusConfig(
    val bionicStrength: BionicStrength = BionicStrength.OFF,
    val rulerEnabled: Boolean = false,
    val rulerPositionFraction: Float = 0.44f,
    val rulerBandHeightDp: Int = 76,
    val rulerDimAlpha: Float = 0.45f
)

/**
 * Persistence store inside `"reader_settings"` SharedPreferences so focus settings are
 * automatically included in Librarium backups.
 */
internal object ReadingFocusPrefs {
    private const val PREFS_NAME = "reader_settings"
    private const val KEY_BIONIC_STRENGTH = "focus_bionic_strength"
    private const val KEY_RULER_ENABLED = "focus_ruler_enabled"
    private const val KEY_RULER_POS = "focus_ruler_pos"
    private const val KEY_RULER_HEIGHT_DP = "focus_ruler_height_dp"
    private const val KEY_RULER_DIM_ALPHA = "focus_ruler_dim_alpha"

    internal const val DEFAULT_RULER_POS = 0.44f
    internal const val MIN_RULER_POS = 0.12f
    internal const val MAX_RULER_POS = 0.88f

    internal const val DEFAULT_RULER_HEIGHT_DP = 76
    internal const val MIN_RULER_HEIGHT_DP = 48
    internal const val MAX_RULER_HEIGHT_DP = 140

    internal const val DEFAULT_RULER_DIM_ALPHA = 0.45f
    internal const val MIN_RULER_DIM_ALPHA = 0.25f
    internal const val MAX_RULER_DIM_ALPHA = 0.75f

    internal fun clampConfig(config: ReadingFocusConfig): ReadingFocusConfig = ReadingFocusConfig(
        bionicStrength = config.bionicStrength,
        rulerEnabled = config.rulerEnabled,
        rulerPositionFraction = if (config.rulerPositionFraction.isFinite()) {
            config.rulerPositionFraction.coerceIn(MIN_RULER_POS, MAX_RULER_POS)
        } else {
            DEFAULT_RULER_POS
        },
        rulerBandHeightDp = config.rulerBandHeightDp.coerceIn(MIN_RULER_HEIGHT_DP, MAX_RULER_HEIGHT_DP),
        rulerDimAlpha = if (config.rulerDimAlpha.isFinite()) {
            config.rulerDimAlpha.coerceIn(MIN_RULER_DIM_ALPHA, MAX_RULER_DIM_ALPHA)
        } else {
            DEFAULT_RULER_DIM_ALPHA
        }
    )

    fun load(context: Context): ReadingFocusConfig {
        val prefs = (context.applicationContext ?: context)
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = ReadingFocusConfig(
            bionicStrength = BionicStrength.fromLevel(
                prefs.getInt(KEY_BIONIC_STRENGTH, BionicStrength.OFF.level)
            ),
            rulerEnabled = prefs.getBoolean(KEY_RULER_ENABLED, false),
            rulerPositionFraction = prefs.getFloat(KEY_RULER_POS, DEFAULT_RULER_POS),
            rulerBandHeightDp = prefs.getInt(KEY_RULER_HEIGHT_DP, DEFAULT_RULER_HEIGHT_DP),
            rulerDimAlpha = prefs.getFloat(KEY_RULER_DIM_ALPHA, DEFAULT_RULER_DIM_ALPHA)
        )
        return clampConfig(raw)
    }

    fun save(context: Context, config: ReadingFocusConfig) {
        val safe = clampConfig(config)
        (context.applicationContext ?: context)
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit(commit = true) {
                putInt(KEY_BIONIC_STRENGTH, safe.bionicStrength.level)
                putBoolean(KEY_RULER_ENABLED, safe.rulerEnabled)
                putFloat(KEY_RULER_POS, safe.rulerPositionFraction)
                putInt(KEY_RULER_HEIGHT_DP, safe.rulerBandHeightDp)
                putFloat(KEY_RULER_DIM_ALPHA, safe.rulerDimAlpha)
            }
    }
}

/**
 * Deterministic stateful HTML processor that applies Bionic Reading emphasis (`<b class="lib-bionic">`)
 * strictly to visible text nodes outside tags, HTML entities, and non-prose blocks.
 */
internal object BionicHtmlProcessor {
    internal const val STYLE_ID = "librarium-bionic-style"
    internal const val BIONIC_STYLE_TAG =
        "<style id=\"$STYLE_ID\">.lib-bionic{font-weight:700 !important;}</style>"

    private val SKIP_STACK_TAGS = setOf("head", "code", "pre", "svg")
    private val RAW_SKIP_TAGS = setOf("script", "style")
    private val HEAD_CLOSE_REGEX = Regex("</head>", RegexOption.IGNORE_CASE)
    private val HEAD_OPEN_REGEX = Regex("<head(?:\\s[^>]*)?>", RegexOption.IGNORE_CASE)

    fun apply(html: String, strength: BionicStrength): String {
        if (strength == BionicStrength.OFF || html.isEmpty()) return html

        val n = html.length
        val out = StringBuilder(n + n / 3 + BIONIC_STYLE_TAG.length)
        val skipStack = ArrayList<String>(4)
        var i = 0

        while (i < n) {
            val ch = html[i]
            if (ch == '<') {
                if (html.startsWith("<!--", i)) {
                    val closeComment = html.indexOf("-->", i + 4)
                    val end = if (closeComment >= 0) closeComment + 3 else n
                    out.append(html, i, end)
                    i = end
                    continue
                }
                if (html.startsWith("<![CDATA[", i)) {
                    val closeCdata = html.indexOf("]]>", i + 9)
                    val end = if (closeCdata >= 0) closeCdata + 3 else n
                    out.append(html, i, end)
                    i = end
                    continue
                }

                val gtIndex = findTagCloseIndex(html, i + 1)
                if (gtIndex < 0) {
                    out.append(html, i, n)
                    i = n
                    continue
                }

                val tagEnd = gtIndex + 1
                out.append(html, i, tagEnd)

                val parsedTag = parseTagHeader(html, i + 1, gtIndex)
                i = tagEnd

                if (parsedTag != null) {
                    val tagName = parsedTag.name
                    if (!parsedTag.isClosing && !parsedTag.isSelfClosing && tagName in RAW_SKIP_TAGS) {
                        val rawCloseEnd = findRawTagCloseEnd(html, i, tagName)
                        if (rawCloseEnd < 0) {
                            out.append(html, i, n)
                            i = n
                        } else {
                            out.append(html, i, rawCloseEnd)
                            i = rawCloseEnd
                        }
                    } else if (tagName in SKIP_STACK_TAGS) {
                        if (parsedTag.isClosing) {
                            val matchIdx = skipStack.lastIndexOf(tagName)
                            if (matchIdx >= 0) {
                                while (skipStack.size > matchIdx) {
                                    skipStack.removeAt(skipStack.lastIndex)
                                }
                            }
                        } else if (!parsedTag.isSelfClosing) {
                            skipStack.add(tagName)
                        }
                    }
                }
                continue
            }

            if (skipStack.isNotEmpty()) {
                val nextTag = html.indexOf('<', i)
                val end = if (nextTag >= 0) nextTag else n
                out.append(html, i, end)
                i = end
                continue
            }

            if (ch == '&') {
                val entityEnd = matchHtmlEntityEnd(html, i)
                if (entityEnd > i) {
                    out.append(html, i, entityEnd)
                    i = entityEnd
                    continue
                }
            }

            val cp = Character.codePointAt(html, i)
            if (!Character.isLetter(cp)) {
                val cpLen = Character.charCount(cp)
                out.append(html, i, i + cpLen)
                i += cpLen
                continue
            }

            var wordEnd = i
            var letterCount = 0
            while (wordEnd < n) {
                val nextCp = Character.codePointAt(html, wordEnd)
                if (!Character.isLetter(nextCp)) break
                letterCount++
                wordEnd += Character.charCount(nextCp)
            }

            val boldLetters = boldPrefixLength(letterCount, strength)
            if (boldLetters <= 0) {
                out.append(html, i, wordEnd)
            } else if (boldLetters >= letterCount) {
                out.append("<b class=\"lib-bionic\">")
                out.append(html, i, wordEnd)
                out.append("</b>")
            } else {
                val splitIdx = html.offsetByCodePoints(i, boldLetters)
                out.append("<b class=\"lib-bionic\">")
                out.append(html, i, splitIdx)
                out.append("</b>")
                out.append(html, splitIdx, wordEnd)
            }
            i = wordEnd
        }

        return injectBionicStyle(out.toString())
    }

    internal fun boldPrefixLength(wordLength: Int, strength: BionicStrength): Int {
        if (wordLength <= 0 || strength == BionicStrength.OFF) return 0
        if (wordLength == 1) {
            return when (strength) {
                BionicStrength.OFF, BionicStrength.LIGHT -> 0
                BionicStrength.MEDIUM, BionicStrength.STRONG -> 1
            }
        }
        val ratio = when (strength) {
            BionicStrength.OFF -> 0f
            BionicStrength.LIGHT -> 0.35f
            BionicStrength.MEDIUM -> 0.45f
            BionicStrength.STRONG -> 0.55f
        }
        return (wordLength * ratio).roundToInt().coerceIn(1, wordLength - 1)
    }

    private data class TagHeader(
        val name: String,
        val isClosing: Boolean,
        val isSelfClosing: Boolean
    )

    private fun findTagCloseIndex(html: String, start: Int): Int {
        var j = start
        val n = html.length
        var quote = '\u0000'
        while (j < n) {
            val ch = html[j]
            if (quote != '\u0000') {
                if (ch == quote) quote = '\u0000'
            } else {
                if (ch == '\'' || ch == '"') {
                    quote = ch
                } else if (ch == '>') {
                    return j
                }
            }
            j++
        }
        return -1
    }

    private fun parseTagHeader(html: String, start: Int, gtIndex: Int): TagHeader? {
        var k = start
        while (k < gtIndex && html[k].isWhitespace()) k++
        if (k >= gtIndex) return null
        val first = html[k]
        if (first == '!' || first == '?') return null

        val isClosing = first == '/'
        if (isClosing) {
            k++
            while (k < gtIndex && html[k].isWhitespace()) k++
        }
        val nameStart = k
        while (k < gtIndex && (html[k].isLetterOrDigit() || html[k] == '-' || html[k] == ':' || html[k] == '_')) {
            k++
        }
        if (k == nameStart) return null
        val name = html.substring(nameStart, k).lowercase(Locale.ROOT)

        var tail = gtIndex - 1
        while (tail >= start && html[tail].isWhitespace()) tail--
        val isSelfClosing = !isClosing && tail >= start && html[tail] == '/'

        return TagHeader(name = name, isClosing = isClosing, isSelfClosing = isSelfClosing)
    }

    private fun findRawTagCloseEnd(html: String, start: Int, tagName: String): Int {
        val n = html.length
        var pos = start
        while (pos < n) {
            val lt = html.indexOf("</", pos)
            if (lt < 0) return -1
            val nameStart = lt + 2
            val nameEnd = nameStart + tagName.length
            if (nameEnd <= n && html.regionMatches(nameStart, tagName, 0, tagName.length, ignoreCase = true)) {
                if (nameEnd < n) {
                    val after = html[nameEnd]
                    if (after == '>') return nameEnd + 1
                    if (after.isWhitespace()) {
                        var gt = nameEnd + 1
                        while (gt < n && html[gt] != '>') gt++
                        if (gt < n) return gt + 1
                    }
                }
            }
            pos = lt + 2
        }
        return -1
    }

    private fun matchHtmlEntityEnd(html: String, ampersandIndex: Int): Int {
        val n = html.length
        var pos = ampersandIndex + 1
        if (pos >= n) return -1

        if (html[pos] == '#') {
            pos++
            if (pos >= n) return -1
            if (html[pos] == 'x' || html[pos] == 'X') {
                pos++
                val hexStart = pos
                var count = 0
                while (pos < n && count < 6 && isHexDigit(html[pos])) {
                    pos++
                    count++
                }
                if (pos > hexStart && pos < n && html[pos] == ';') {
                    return pos + 1
                }
            } else {
                val decStart = pos
                var count = 0
                while (pos < n && count < 7 && html[pos] in '0'..'9') {
                    pos++
                    count++
                }
                if (pos > decStart && pos < n && html[pos] == ';') {
                    return pos + 1
                }
            }
            return -1
        }

        val first = html[pos]
        if (!((first in 'a'..'z') || (first in 'A'..'Z'))) return -1
        pos++
        var len = 1
        while (pos < n && len < 32 && isAsciiAlphaNum(html[pos])) {
            pos++
            len++
        }
        return if (pos < n && html[pos] == ';') pos + 1 else -1
    }

    private fun isHexDigit(ch: Char): Boolean =
        ch in '0'..'9' || ch in 'a'..'f' || ch in 'A'..'F'

    private fun isAsciiAlphaNum(ch: Char): Boolean =
        ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9'

    private fun injectBionicStyle(html: String): String {
        if (html.contains(STYLE_ID, ignoreCase = true)) return html
        val headClose = HEAD_CLOSE_REGEX.find(html)
        if (headClose != null) {
            return html.substring(0, headClose.range.first) +
                BIONIC_STYLE_TAG +
                html.substring(headClose.range.first)
        }
        val headOpen = HEAD_OPEN_REGEX.find(html)
        if (headOpen != null) {
            val insertAt = headOpen.range.last + 1
            return html.substring(0, insertAt) + BIONIC_STYLE_TAG + html.substring(insertAt)
        }
        return BIONIC_STYLE_TAG + html
    }
}
