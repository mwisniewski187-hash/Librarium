package pl.librarium.reader

import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipFile
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

/** Simple DRM-free EPUB2/EPUB3 ZIP parser. No remote entities or arbitrary filesystem access. */
data class EpubTocEntry(val title: String, val chapterIndex: Int)
data class EpubSearchHit(val chapterIndex: Int, val excerpt: String, val approximateFraction: Float = 0f)

class EpubArchive(file: File) : Closeable {
    private val zip = ZipFile(file)
    private val opfPath: String
    private val opf: Document
    private val manifest: Map<String, String>
    val chapters: List<String>
    private val coverPath: String?
    // Small bounded cache avoids ZIP decompression during adjacent chapter turns.
    // Never cache huge XHTML pages or persist book text outside the EPUB.
    private val chapterCache = object : LinkedHashMap<Int, String>(4, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, String>?) =
            size > 3
    }

    @Synchronized
    fun rawChapter(index: Int): String {
        require(index in chapters.indices) { "Rozdział poza książką" }
        chapterCache[index]?.let { return it }
        val raw = String(readEntry(chapters[index]), StandardCharsets.UTF_8)
        if (raw.length <= 800_000) chapterCache[index] = raw
        return raw
    }

    fun prefetchNearby(index: Int) {
        listOf(index + 1, index - 1).filter { it in chapters.indices }.forEach { next ->
            runCatching { rawChapter(next) }
        }
    }


    init {
        try {
            val container = xml(readEntry("META-INF/container.xml"))
            val rootFile = container.getElementsByTagNameNS("*", "rootfile").item(0) as? Element
                ?: throw IOException("Brak rootfile w EPUB")
            opfPath = safeEntry(rootFile.getAttribute("full-path"))
                ?: throw IOException("Niepoprawna ścieżka OPF")
            opf = xml(readEntry(opfPath))
            val items = opf.getElementsByTagNameNS("*", "item")
            val mapped = linkedMapOf<String, String>()
            var explicitCover: String? = null
            for (i in 0 until items.length) {
                val el = items.item(i) as Element
                val name = resolveRelative(opfPath, el.getAttribute("href")) ?: continue
                mapped[el.getAttribute("id")] = name
                if (el.getAttribute("properties").split(' ').contains("cover-image")) explicitCover = name
            }
            manifest = mapped
            val meta = opf.getElementsByTagNameNS("*", "meta")
            var legacyCover: String? = null
            for (i in 0 until meta.length) {
                val el = meta.item(i) as? Element ?: continue
                if (el.getAttribute("name") == "cover") {
                    legacyCover = mapped[el.getAttribute("content")]
                    break
                }
            }
            coverPath = explicitCover ?: legacyCover
                ?: mapped.entries.firstOrNull { it.key.contains("cover", true) &&
                    it.value.substringAfterLast('.').lowercase() in listOf("png", "jpg", "jpeg") }?.value
            // Fail early on malicious archives before exposing any content to the reader.
            // A compressed EPUB may otherwise contain thousands of entries or an extreme
            // decompression ratio even when the original file is below the import limit.
            if (zip.size() > 10000) throw IOException("EPUB zawiera zbyt wiele plików")
            val entries = zip.entries()
            var declaredTotal = 0L
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (safeEntry(entry.name.removeSuffix("/")) != entry.name.removeSuffix("/"))
                    throw IOException("Niebezpieczna ścieżka EPUB")
                if (entry.size > 16L * 1024L * 1024L) throw IOException("Za duży element EPUB")
                if (entry.size >= 0) {
                    declaredTotal += entry.size
                    if (declaredTotal > 300L * 1024L * 1024L)
                        throw IOException("EPUB przekracza limit rozpakowania")
                }
            }
            val spine = opf.getElementsByTagNameNS("*", "itemref")
            chapters = buildList {
                for (i in 0 until spine.length) {
                    val id = (spine.item(i) as Element).getAttribute("idref")
                    mapped[id]?.let { add(it) }
                }
            }
            if (chapters.isEmpty()) throw IOException("EPUB nie zawiera rozdziałów")
        } catch (e: Exception) {
            zip.close()
            throw e
        }
    }

    /** Read navigation documents when supplied; otherwise fall back to linear chapters. */
    fun tableOfContents(): List<EpubTocEntry> {
        val items = opf.getElementsByTagNameNS("*", "item")
        var nav: String? = null
        var ncx: String? = null
        for (i in 0 until items.length) {
            val item = items.item(i) as? Element ?: continue
            val properties = item.getAttribute("properties").split(Regex("\\s+"))
            val path = resolveRelative(opfPath, item.getAttribute("href")) ?: continue
            if ("nav" in properties) nav = path
            if (item.getAttribute("media-type") == "application/x-dtbncx+xml") ncx = path
        }
        fun extract(path: String, tag: String, hrefAttribute: String): List<EpubTocEntry> = runCatching {
            val doc = xml(readEntry(path))
            val elements = doc.getElementsByTagNameNS("*", tag)
            buildList<EpubTocEntry> {
                for (i in 0 until elements.length) {
                    val el = elements.item(i) as? Element ?: continue
                    val href = el.getAttribute(hrefAttribute)
                    val resolved = resolveRelative(path, href) ?: continue
                    val idx = chapters.indexOf(resolved)
                    if (idx < 0) continue
                    val label = if (tag == "content")
                        (el.parentNode as? Element)?.getElementsByTagNameNS("*", "text")?.item(0)?.textContent.orEmpty()
                    else el.textContent.orEmpty()
                    val text = label.trim().replace(Regex("\\s+"), " ").take(120)
                    if (text.isNotBlank() && none { it.chapterIndex == idx }) add(EpubTocEntry(text, idx))
                }
            }
        }.getOrDefault(emptyList())
        val fromNav = nav?.let { extract(it, "a", "href") }.orEmpty()
        val fromNcx = ncx?.let { extract(it, "content", "src") }.orEmpty()
        return (fromNav.ifEmpty { fromNcx }).ifEmpty {
            chapters.mapIndexed { i, _ -> EpubTocEntry("Rozdział ${i + 1}", i) }
        }
    }

    /** Offline full-book search, capped to avoid blocking on huge books. No network or JS. */
    fun searchText(query: String, limit: Int = 60): List<EpubSearchHit> {
        val needle = query.trim().lowercase(java.util.Locale.ROOT)
        if (needle.length < 2 || limit <= 0) return emptyList()
        val hits = ArrayList<EpubSearchHit>()
        chapters.forEachIndexed { chapterIndex, path ->
            val raw = runCatching { String(readEntry(path), StandardCharsets.UTF_8) }.getOrNull()
                ?: return@forEachIndexed
            val cleaned = raw.replace(Regex("(?is)<(script|style)[^>]*>.*?</\\1>"), " ")
                .replace(Regex("(?s)<[^>]+>"), " ")
                .replace("&nbsp;", " ").replace("&amp;", "&")
                .replace("&lt;", "<").replace("&gt;", ">")
                .replace(Regex("\\s+"), " ").trim()
            val lower = cleaned.lowercase(java.util.Locale.ROOT)
            var start = 0
            while (hits.size < limit) {
                val index = lower.indexOf(needle, start)
                if (index < 0) break
                val from = (index - 55).coerceAtLeast(0)
                val to = (index + needle.length + 65).coerceAtMost(cleaned.length)
                val excerpt = (if (from > 0) "…" else "") + cleaned.substring(from, to) +
                    (if (to < cleaned.length) "…" else "")
                hits.add(EpubSearchHit(chapterIndex, excerpt, index.toFloat() / cleaned.length.coerceAtLeast(1)))
                start = index + needle.length
            }
            if (hits.size >= limit) return hits
        }
        return hits
    }

    /** Cached estimates for comfortable reading on a large tablet; no network access. */
    val chapterWordCounts: List<Int> by lazy {
        chapters.map { path ->
            runCatching {
                val content = String(readEntry(path), StandardCharsets.UTF_8)
                val plain = content.replace(Regex("(?is)<(script|style)[^>]*>.*?</\\1>"), " ")
                    .replace(Regex("(?s)<[^>]+>"), " ")
                ReadingTime.words(plain)
            }.getOrDefault(0)
        }
    }

    /**
     * Resolve a footnote inside this EPUB, including references to another XHTML file.
     * External links, traversal, missing fragments and non-manifest targets are refused.
     */
    fun footnoteText(sourceChapter: Int, href: String): String? {
        if (sourceChapter !in chapters.indices || href.length !in 2..600 ||
            href.startsWith("http:", true) || href.startsWith("https:", true) ||
            href.startsWith("//")) return null
        val fragment = href.substringAfter('#', "").takeIf { it.isNotBlank() } ?: return null
        val targetId = runCatching {
            java.net.URLDecoder.decode(fragment, "UTF-8")
        }.getOrNull()?.takeIf { it.length in 1..160 } ?: return null
        val filePath = href.substringBefore('#')
        val path = if (filePath.isEmpty()) chapters[sourceChapter]
            else resolveRelative(chapters[sourceChapter], filePath) ?: return null
        return footnoteEntryText(path, targetId)
    }

    fun footnoteEntryText(entry: String, fragment: String): String? {
        val path = safeEntry(entry) ?: return null
        if (path !in manifest.values && path !in chapters) return null
        if (fragment.length !in 1..160 ||
            path.substringAfterLast('.').lowercase() !in listOf("xhtml", "html", "htm")) return null
        val targetId = fragment
        return runCatching {
            val document = xml(readEntry(path))
            val elements = document.getElementsByTagName("*")
            for (i in 0 until elements.length) {
                val element = elements.item(i) as? Element ?: continue
                if (element.getAttribute("id") == targetId ||
                    element.getAttribute("xml:id") == targetId) {
                    return@runCatching element.textContent.replace(Regex("\\s+"), " ")
                        .trim().take(4000).takeIf { it.isNotEmpty() }
                }
            }
            null
        }.getOrNull()
    }

    fun coverBytes(): ByteArray? = coverPath?.let { runCatching { readEntry(it) }.getOrNull() }

    fun metadata(): Pair<String, String> {
        val title = opf.getElementsByTagNameNS("*", "title").item(0)?.textContent?.trim().orEmpty()
        val creator = opf.getElementsByTagNameNS("*", "creator").item(0)?.textContent?.trim().orEmpty()
        return title to creator
    }

    fun readEntry(path: String): ByteArray {
        val normalized = safeEntry(path) ?: throw IOException("Zabroniona ścieżka w EPUB")
        val entry = zip.getEntry(normalized) ?: throw IOException("Brak pliku: $normalized")
        if (entry.size > 16L * 1024L * 1024L) throw IOException("Za duży element EPUB")
        zip.getInputStream(entry).use { source ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val read = source.read(buffer)
                if (read < 0) break
                if (output.size() + read > 16 * 1024 * 1024) throw IOException("Element EPUB przekracza limit")
                output.write(buffer, 0, read)
            }
            return output.toByteArray()
        }
    }

    fun html(
        index: Int, fontPercent: Int, dark: Boolean, sepia: Boolean,
        contentWidthDp: Int = 720, pagePaddingDp: Int = 26,
        lineHeight: Float = 1.72f, fontFamily: Int = 0,
        paginated: Boolean = false, spreadColumns: Int = 1, themeMode: Int = if (dark) 1 else if (sepia) 2 else 0,
        overridePalette: ReadingPalette? = null
    ): String {
        val raw = rawChapter(index)
        val palette = overridePalette ?: ReadingPalettes.byId(themeMode)
        val bg = palette.backgroundCss()
        val fg = palette.foregroundCss()
        val family = when (fontFamily) {
            1 -> "'Noto Serif', Georgia, serif"
            2 -> "Arial, sans-serif"
            else -> "Georgia, serif"
        }
        val pageColumns = spreadColumns.coerceIn(1, 2)
        val paginationCss = if (!paginated) "" else """
            html { height:100%!important; overflow-x:auto!important; overflow-y:hidden!important; }
            body {
                max-width:none!important; width:100vw!important; height:100vh!important;
                margin:0!important; padding:24px ${pagePaddingDp}px 24px!important;
                column-count:$pageColumns!important; column-gap:${if (pageColumns == 2) 48 else 0}px!important;
                column-fill:auto!important; overflow:visible!important;
            }
            h1,h2,h3,blockquote,figure { break-inside:avoid; }
            p { orphans:2; widows:2; }
            """.trimIndent()
        // Untrusted EPUB scripts and outbound requests are prohibited. The app issues only its
        // own page-navigation JS via evaluateJavascript; no JavaScript interface is exposed.
        val policy = """<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'none'; connect-src 'none'; frame-src 'none'; object-src 'none'; img-src https://librarium.local data:; font-src https://librarium.local data:; style-src 'unsafe-inline' https://librarium.local">"""
        val css = """<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover"/>
            $policy
            <style>
            html {background:$bg!important; color:$fg!important; color-scheme:normal!important; scroll-behavior:auto;}
            *, *::before, *::after { box-sizing:border-box; }
            body { background:$bg!important; color:$fg!important;
              max-width:${contentWidthDp}px!important; width:100%!important;
              margin:0 auto!important;
              padding:25px ${pagePaddingDp}px 55px!important;
              font-size:${fontPercent}%!important; font-family:$family!important;
              line-height:${lineHeight}!important; overflow-wrap:break-word;
              -webkit-font-smoothing:antialiased; }
            /* Books may contain hard-coded white or dark ink, colored spans or text shadows.
               Override text surfaces after book CSS at a higher specificity and keep diagrams intact. */
            html body :is(p,div,span,section,article,main,aside,header,footer,li,ul,ol,
               h1,h2,h3,h4,h5,h6,blockquote,em,strong,b,i,small,font,label,dt,dd,summary,figcaption,td,th,pre,code),
            html body { color:$fg!important; -webkit-text-fill-color:$fg!important; text-shadow:none!important; }
            html body :is(p,div,span,section,article,main,aside,header,footer,li,ul,ol,
               h1,h2,h3,h4,h5,h6,blockquote,em,strong,b,i,small,font,label,dt,dd,summary,figcaption) {
               background-color:transparent!important; }
            html body :is(a,a span) { color:${palette.accentCss()}!important;
               -webkit-text-fill-color:${palette.accentCss()}!important; }
            p, li {line-height:${lineHeight}!important;}
            /* Smooth page-turning is handled by host rAF animation, not body transforms. */
            @media (prefers-reduced-motion:reduce) { *,*::before,*::after {
              scroll-behavior:auto!important; animation-duration:0ms!important; } }
            img,svg,video,table {max-width:100%!important;height:auto!important;}
            pre, code {overflow-wrap:anywhere;white-space:pre-wrap;}
            a {color:${palette.accentCss()}!important;}
            $paginationCss
            </style>""".trimIndent()
        // Place CSP before book-owned scripts or links, not at the end of <head>.
        val headTag = Regex("<head(?:\\s[^>]*)?>", RegexOption.IGNORE_CASE).find(raw)
        return if (headTag != null) {
            raw.substring(0, headTag.range.last + 1) + css + raw.substring(headTag.range.last + 1)
        } else "<html><head>$css</head><body>$raw</body></html>"
    }

    fun mime(path: String): String = when (path.substringAfterLast('.').lowercase()) {
        "css" -> "text/css"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "gif" -> "image/gif"
        "svg" -> "image/svg+xml"
        "woff" -> "font/woff"
        "woff2" -> "font/woff2"
        "ttf" -> "font/ttf"
        "otf" -> "font/otf"
        "xhtml", "html", "htm" -> "text/html"
        else -> "application/octet-stream"
    }

    @Synchronized
    override fun close() {
        chapterCache.clear()
        zip.close()
    }

    companion object {
        /** Resolves a relative EPUB path; refuses traversal beyond the ZIP root. */
        fun safeEntry(path: String): String? {
            if (path.startsWith('/') || path.contains('\\') || path.contains('\u0000')) return null
            val parts = mutableListOf<String>()
            for (part in path.split('/')) {
                when (part) {
                    "", "." -> Unit
                    ".." -> if (parts.isEmpty()) return null else parts.removeAt(parts.lastIndex)
                    else -> parts.add(part)
                }
            }
            return parts.takeIf { it.isNotEmpty() }?.joinToString("/")
        }

        fun resolveRelative(parent: String, href: String): String? {
            val cleaned = href.substringBefore('#').substringBefore('?')
                .replace("%20", " ")
            val directory = parent.substringBeforeLast('/', "")
            return safeEntry(if (directory.isEmpty()) cleaned else "$directory/$cleaned")
        }

        private fun xml(bytes: ByteArray): Document {
            // Also reject DOCTYPE explicitly because Android XML implementations differ
            // in which SAX hardening flags they recognize.
            if (String(bytes, StandardCharsets.UTF_8).contains("<!DOCTYPE", ignoreCase = true))
                throw IOException("EPUB XML nie może zawierać DTD")
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                setExpandEntityReferences(false)
                runCatching { isXIncludeAware = false }
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
                runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
            }
            val builder = factory.newDocumentBuilder()
            builder.setEntityResolver { _, _ -> org.xml.sax.InputSource(java.io.StringReader("")) }
            return builder.parse(ByteArrayInputStream(bytes))
        }
    }
}
