package pl.librarium.reader

/** Splits a chapter into safe utterances without silently truncating after 4k characters. */
object SpeechChunks {
    fun fromText(text: String, maxChars: Int = 3000): List<String> {
        require(maxChars >= 32)
        val normalized = text.replace(Regex("[\\t\\r ]+"), " ").trim()
        val result = mutableListOf<String>()
        var start = 0
        while (start < normalized.length) {
            val end = (start + maxChars).coerceAtMost(normalized.length)
            val breakAt = if (end == normalized.length) end else {
                val space = normalized.lastIndexOf(' ', end - 1)
                if (space > start + maxChars / 2) space else end
            }
            val part = normalized.substring(start, breakAt).trim()
            if (part.isNotEmpty()) result += part
            start = if (breakAt < normalized.length && normalized[breakAt] == ' ') breakAt + 1 else breakAt
        }
        return result
    }
}
