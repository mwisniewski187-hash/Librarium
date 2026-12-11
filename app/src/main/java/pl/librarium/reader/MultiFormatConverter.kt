package pl.librarium.reader

import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.StringReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.Locale
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Converts local DRM-free text ebook formats (.fb2, .fb2.zip, .mobi, .azw, .azw3,
 * .txt, .md, .html, .htm) into standard local EPUB archives so they share the full
 * EPUB reader pipeline (two-column layout, paper palettes, bookmarks, notes, search, TTS).
 */
object MultiFormatConverter {

    val CONVERTIBLE_FORMATS = setOf(
        "fb2", "fb2.zip", "mobi", "azw", "azw3", "txt", "md", "html", "htm"
    )

    val ALL_IMPORT_FORMATS = setOf("epub", "pdf", "cbz") + CONVERTIBLE_FORMATS

    private const val MAX_TEXT_BYTES = 64 * 1024 * 1024
    private const val MAX_CHAPTER_CHARS = 18_000
    private const val MAX_EMBEDDED_ASSETS = 500
    private const val MAX_ASSET_BYTES = 16 * 1024 * 1024
    private const val MAX_TOTAL_ASSET_BYTES = 120 * 1024 * 1024

    data class ConversionResult(
        val title: String,
        val author: String,
        val chapterCount: Int
    )

    private data class ChapterContent(
        val title: String,
        val bodyXhtml: String
    )

    private data class EmbeddedAsset(
        val fileName: String,
        val mimeType: String,
        val bytes: ByteArray,
        val isCover: Boolean = false
    )

    fun isConvertibleFormat(format: String): Boolean =
        format.lowercase(Locale.ROOT) in CONVERTIBLE_FORMATS

    /**
     * Detects the real container/ebook format using magic bytes first, then filename extension,
     * then MIME type. Returns canonical lowercase format id or null if unrecognized.
     */
    fun detectFormat(file: File, fileName: String? = null, mimeType: String? = null): String? {
        val header = ByteArray(4096)
        val headerLen = runCatching {
            file.inputStream().use { input ->
                var total = 0
                while (total < header.size) {
                    val n = input.read(header, total, header.size - total)
                    if (n < 0) break
                    total += n
                }
                total
            }
        }.getOrDefault(0)

        if (headerLen >= 5 &&
            header[0] == '%'.code.toByte() &&
            header[1] == 'P'.code.toByte() &&
            header[2] == 'D'.code.toByte() &&
            header[3] == 'F'.code.toByte() &&
            header[4] == '-'.code.toByte()
        ) {
            return "pdf"
        }

        if (headerLen >= 68) {
            val ident = String(header, 60, 8, StandardCharsets.US_ASCII)
            if (ident == "BOOKMOBI" || ident == "TEXtREAd") {
                val lowerName = fileName.orEmpty().lowercase(Locale.ROOT)
                return when {
                    lowerName.endsWith(".azw3") -> "azw3"
                    lowerName.endsWith(".azw") -> "azw"
                    else -> "mobi"
                }
            }
        }

        if (headerLen >= 4 &&
            header[0] == 'P'.code.toByte() &&
            header[1] == 'K'.code.toByte() &&
            (header[2].toInt() == 3 || header[2].toInt() == 5) &&
            (header[3].toInt() == 4 || header[3].toInt() == 6)
        ) {
            inspectZipFormat(file)?.let { return it }
        }

        val lowerName = (fileName ?: file.name).lowercase(Locale.ROOT)
        if (headerLen > 0) {
            val sniff = decodePrefixForSniff(header, headerLen)
            if (sniff.contains("<FictionBook", ignoreCase = true)) {
                return "fb2"
            }
            val trimmed = sniff.trimStart()
            if (trimmed.startsWith("<!DOCTYPE html", ignoreCase = true) ||
                trimmed.startsWith("<html", ignoreCase = true)
            ) {
                if (!lowerName.endsWith(".fb2")) return "html"
            }
        }

        val extFormat = when {
            lowerName.endsWith(".fb2.zip") -> "fb2.zip"
            lowerName.endsWith(".epub") -> "epub"
            lowerName.endsWith(".pdf") -> "pdf"
            lowerName.endsWith(".cbz") -> "cbz"
            lowerName.endsWith(".fb2") -> "fb2"
            lowerName.endsWith(".mobi") -> "mobi"
            lowerName.endsWith(".azw3") -> "azw3"
            lowerName.endsWith(".azw") -> "azw"
            lowerName.endsWith(".txt") -> "txt"
            lowerName.endsWith(".md") || lowerName.endsWith(".markdown") -> "md"
            lowerName.endsWith(".html") -> "html"
            lowerName.endsWith(".htm") -> "htm"
            else -> null
        }
        if (extFormat != null) return extFormat

        return when (mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)) {
            "application/epub+zip" -> "epub"
            "application/pdf" -> "pdf"
            "application/x-cbz", "application/vnd.comicbook+zip" -> "cbz"
            "application/x-fictionbook+xml", "application/x-fb2" -> "fb2"
            "application/x-mobipocket-ebook" -> "mobi"
            "application/vnd.amazon.ebook", "application/x-mobi8-ebook" -> "azw3"
            "text/markdown", "text/x-markdown" -> "md"
            "text/html" -> "html"
            "text/plain" -> "txt"
            else -> null
        }
    }

    private fun inspectZipFormat(file: File): String? = runCatching {
        ZipFile(file).use { zip ->
            if (zip.size() > 10_000) return@use null
            var hasFb2 = false
            var hasImage = false
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.isDirectory) continue
                val name = entry.name
                if (EpubArchive.safeEntry(name) == null) continue
                if (name == "META-INF/container.xml") return@use "epub"
                if (name == "mimetype") {
                    val mimeBytes = zip.getInputStream(entry).use { it.readNBytesCompat(64) }
                    if (String(mimeBytes, StandardCharsets.US_ASCII).trim() == "application/epub+zip") {
                        return@use "epub"
                    }
                }
                val lower = name.lowercase(Locale.ROOT)
                if (!lower.startsWith("__macosx/")) {
                    if (lower.endsWith(".fb2")) hasFb2 = true
                    if (CbzArchive.isSupportedImagePath(lower)) hasImage = true
                }
            }
            when {
                hasFb2 -> "fb2.zip"
                hasImage -> "cbz"
                else -> null
            }
        }
    }.getOrNull()

    fun convertToEpub(
        source: File,
        format: String,
        outputEpub: File,
        fallbackTitle: String = source.nameWithoutExtension.ifBlank { "Książka" },
        fallbackAuthor: String = ""
    ): ConversionResult {
        if (!source.isFile || source.length() == 0L) {
            throw IOException("Plik źródłowy jest pusty")
        }
        val cleanFallbackTitle = cleanMeta(fallbackTitle).ifBlank { "Książka" }
        val cleanFallbackAuthor = cleanMeta(fallbackAuthor)
        val normalized = format.lowercase(Locale.ROOT)

        val parsed = when (normalized) {
            "fb2" -> parseFb2(readBoundedFile(source), cleanFallbackTitle, cleanFallbackAuthor)
            "fb2.zip" -> parseFb2Zip(source, cleanFallbackTitle, cleanFallbackAuthor)
            "mobi", "azw", "azw3" -> parseMobi(source, cleanFallbackTitle, cleanFallbackAuthor)
            "txt" -> parseTxt(readBoundedFile(source), cleanFallbackTitle, cleanFallbackAuthor)
            "md" -> parseMarkdown(readBoundedFile(source), cleanFallbackTitle, cleanFallbackAuthor)
            "html", "htm" -> parseHtmlFile(readBoundedFile(source), cleanFallbackTitle, cleanFallbackAuthor)
            else -> throw IOException("Nieobsługiwany format do konwersji: $format")
        }

        val chapters = parsed.chapters.ifEmpty {
            listOf(ChapterContent(parsed.title, "<p>Brak treści do wyświetlenia.</p>"))
        }
        writeEpub(
            outputEpub = outputEpub,
            title = parsed.title.ifBlank { cleanFallbackTitle },
            author = parsed.author.ifBlank { cleanFallbackAuthor },
            language = parsed.language.ifBlank { "pl" },
            chapters = chapters,
            assets = parsed.assets
        )
        return ConversionResult(
            title = parsed.title.ifBlank { cleanFallbackTitle },
            author = parsed.author.ifBlank { cleanFallbackAuthor },
            chapterCount = chapters.size
        )
    }

    private data class ParsedBook(
        val title: String,
        val author: String,
        val language: String,
        val chapters: List<ChapterContent>,
        val assets: List<EmbeddedAsset> = emptyList()
    )

    // -------------------------------------------------------------------------
    // FB2 & FB2.ZIP
    // -------------------------------------------------------------------------

    private fun parseFb2Zip(source: File, fallbackTitle: String, fallbackAuthor: String): ParsedBook {
        ZipFile(source).use { zip ->
            if (zip.size() > 10_000) throw IOException("Archiwum FB2.ZIP zawiera zbyt wiele plików")
            val entries = zip.entries()
            var fb2Entry: ZipEntry? = null
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                val normalized = EpubArchive.safeEntry(entry.name.removeSuffix("/"))
                    ?: throw IOException("Niebezpieczna ścieżka w FB2.ZIP")
                if (!entry.isDirectory && normalized.lowercase(Locale.ROOT).endsWith(".fb2")) {
                    fb2Entry = entry
                    break
                }
            }
            val target = fb2Entry ?: throw IOException("Archiwum nie zawiera pliku .fb2")
            if (target.size > MAX_TEXT_BYTES) throw IOException("Plik FB2 przekracza limit rozmiaru")
            val bytes = zip.getInputStream(target).use { it.readBounded(MAX_TEXT_BYTES) }
            return parseFb2(bytes, fallbackTitle, fallbackAuthor)
        }
    }

    private fun parseFb2(bytes: ByteArray, fallbackTitle: String, fallbackAuthor: String): ParsedBook {
        val preview = decodePrefixForSniff(bytes, minOf(bytes.size, 8192))
        if (preview.contains("<!DOCTYPE", ignoreCase = true)) {
            throw IOException("Plik FB2 nie może zawierać deklaracji DTD")
        }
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
        builder.setEntityResolver { _, _ -> org.xml.sax.InputSource(StringReader("")) }
        val doc = builder.parse(ByteArrayInputStream(bytes))

        val titleInfo = firstElement(doc.documentElement, "title-info")
        val bookTitle = titleInfo?.let { firstElementText(it, "book-title") }.orEmpty().ifBlank { fallbackTitle }
        val author = titleInfo?.let { extractFb2Authors(it) }.orEmpty().ifBlank { fallbackAuthor }
        val language = titleInfo?.let { firstElementText(it, "lang") }.orEmpty().ifBlank { "pl" }

        val coverRef = titleInfo?.let { firstElement(it, "coverpage") }
            ?.let { firstElement(it, "image") }
            ?.let { extractHrefAttr(it) }
            ?.removePrefix("#")

        // Decode embedded <binary> images
        val binaryNodes = doc.getElementsByTagNameNS("*", "binary")
        val assetsById = linkedMapOf<String, EmbeddedAsset>()
        var totalAssetBytes = 0L
        for (i in 0 until binaryNodes.length) {
            if (assetsById.size >= MAX_EMBEDDED_ASSETS) break
            val el = binaryNodes.item(i) as? Element ?: continue
            val id = el.getAttribute("id").trim()
            if (id.isEmpty()) continue
            val contentType = el.getAttribute("content-type").trim().ifBlank { "image/jpeg" }
            val ext = mimeToExt(contentType, id) ?: continue
            val b64 = el.textContent.replace(Regex("\\s+"), "")
            val decoded = runCatching { Base64.getDecoder().decode(b64) }.getOrNull() ?: continue
            if (decoded.isEmpty() || decoded.size > MAX_ASSET_BYTES) continue
            totalAssetBytes += decoded.size
            if (totalAssetBytes > MAX_TOTAL_ASSET_BYTES) break
            val safeName = sanitizeAssetName("fb2_${assetsById.size + 1}_$id", ext)
            val isCover = coverRef != null && id == coverRef
            assetsById[id] = EmbeddedAsset(
                fileName = safeName,
                mimeType = normalizeImageMime(contentType, ext),
                bytes = decoded,
                isCover = isCover
            )
        }

        // First pass: map all element IDs inside bodies to their chapter filename
        val bodies = directChildren(doc.documentElement, "body")
        val rawSections = mutableListOf<Pair<String, Element>>()
        val chapterNotesMap = mutableMapOf<String, String>()

        bodies.forEachIndexed { bodyIdx, body ->
            val bodyName = body.getAttribute("name").trim().lowercase(Locale.ROOT)
            val topSections = directChildren(body, "section")
            if (topSections.isNotEmpty()) {
                topSections.forEachIndexed { secIdx, sec ->
                    val fallbackSecTitle = if (bodyName == "notes") "Przypisy" else "Rozdział ${rawSections.size + 1}"
                    val secTitle = extractFb2SectionTitle(sec).ifBlank {
                        if (bodyIdx == 0 && topSections.size == 1) bookTitle else "$fallbackSecTitle${if (bodyName == "notes" && secIdx > 0) " ${secIdx + 1}" else ""}"
                    }
                    val fileName = "ch%03d.xhtml".format(rawSections.size + 1)
                    collectElementIds(sec, fileName, chapterNotesMap)
                    rawSections.add(secTitle to sec)
                }
            } else {
                val fileName = "ch%03d.xhtml".format(rawSections.size + 1)
                collectElementIds(body, fileName, chapterNotesMap)
                rawSections.add((if (bodyName == "notes") "Przypisy" else bookTitle) to body)
            }
        }

        val chapters = rawSections.mapIndexed { idx, (secTitle, elem) ->
            val currentFile = "ch%03d.xhtml".format(idx + 1)
            val rawBody = renderFb2ElementChildren(elem, assetsById, chapterNotesMap, currentFile, headingLevel = 1)
            val elemId = elem.getAttribute("id").trim()
            val htmlBody = if (elemId.isNotEmpty()) {
                "<div id=\"${escapeXmlAttr(elemId)}\">\n$rawBody</div>\n"
            } else {
                rawBody
            }
            ChapterContent(secTitle, htmlBody)
        }

        return ParsedBook(
            title = cleanMeta(bookTitle),
            author = cleanMeta(author),
            language = language.take(16),
            chapters = chapters,
            assets = assetsById.values.toList()
        )
    }

    private fun extractFb2Authors(titleInfo: Element): String {
        val authors = directChildren(titleInfo, "author")
        return authors.mapNotNull { authorEl ->
            val first = firstElementText(authorEl, "first-name")
            val middle = firstElementText(authorEl, "middle-name")
            val last = firstElementText(authorEl, "last-name")
            val nick = firstElementText(authorEl, "nickname")
            val full = listOf(first, middle, last).filter { it.isNotBlank() }.joinToString(" ")
            full.ifBlank { nick }.takeIf { it.isNotBlank() }
        }.joinToString(", ")
    }

    private fun extractFb2SectionTitle(section: Element): String {
        val titleEl = directChildren(section, "title").firstOrNull() ?: return ""
        return titleEl.textContent.replace(Regex("\\s+"), " ").trim().take(120)
    }

    private fun collectElementIds(node: Element, fileName: String, out: MutableMap<String, String>) {
        val id = node.getAttribute("id").trim()
        if (id.isNotEmpty()) out[id] = fileName
        val children = node.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i) as? Element ?: continue
            collectElementIds(child, fileName, out)
        }
    }

    private fun renderFb2ElementChildren(
        parent: Element,
        assets: Map<String, EmbeddedAsset>,
        idToFile: Map<String, String>,
        currentFile: String,
        headingLevel: Int
    ): String {
        val sb = StringBuilder()
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            when (node.nodeType) {
                Node.TEXT_NODE -> {
                    val t = node.textContent
                    if (t.isNotBlank()) sb.append(escapeXml(t))
                }
                Node.ELEMENT_NODE -> {
                    val el = node as Element
                    sb.append(renderFb2Element(el, assets, idToFile, currentFile, headingLevel))
                }
            }
        }
        return sb.toString()
    }

    private fun renderFb2Element(
        el: Element,
        assets: Map<String, EmbeddedAsset>,
        idToFile: Map<String, String>,
        currentFile: String,
        headingLevel: Int
    ): String {
        val tag = (el.localName ?: el.tagName).lowercase(Locale.ROOT)
        val idAttr = el.getAttribute("id").trim().takeIf { it.isNotEmpty() }
            ?.let { " id=\"${escapeXmlAttr(it)}\"" }.orEmpty()
        return when (tag) {
            "section" -> {
                val inner = renderFb2ElementChildren(
                    el, assets, idToFile, currentFile, (headingLevel + 1).coerceAtMost(6)
                )
                "<section$idAttr>$inner</section>\n"
            }
            "title" -> {
                val h = headingLevel.coerceIn(1, 6)
                val inner = renderFb2TitleInline(el)
                "<h$h$idAttr>$inner</h$h>\n"
            }
            "subtitle" -> {
                val inner = renderFb2InlineChildren(el, assets, idToFile, currentFile)
                "<h3 class=\"subtitle\"$idAttr>$inner</h3>\n"
            }
            "p" -> {
                val inner = renderFb2InlineChildren(el, assets, idToFile, currentFile)
                "<p$idAttr>$inner</p>\n"
            }
            "empty-line" -> "<p class=\"spacer\">&#160;</p>\n"
            "epigraph" -> {
                val inner = renderFb2ElementChildren(el, assets, idToFile, currentFile, headingLevel)
                "<blockquote class=\"epigraph\"$idAttr>$inner</blockquote>\n"
            }
            "cite" -> {
                val inner = renderFb2ElementChildren(el, assets, idToFile, currentFile, headingLevel)
                "<blockquote$idAttr>$inner</blockquote>\n"
            }
            "poem" -> {
                val inner = renderFb2ElementChildren(el, assets, idToFile, currentFile, headingLevel)
                "<div class=\"poem\"$idAttr>$inner</div>\n"
            }
            "stanza" -> {
                val inner = renderFb2ElementChildren(el, assets, idToFile, currentFile, headingLevel)
                "<div class=\"stanza\"$idAttr>$inner</div>\n"
            }
            "v" -> {
                val inner = renderFb2InlineChildren(el, assets, idToFile, currentFile)
                "<p class=\"verse\"$idAttr>$inner</p>\n"
            }
            "text-author" -> {
                val inner = renderFb2InlineChildren(el, assets, idToFile, currentFile)
                "<p class=\"text-author\"$idAttr>$inner</p>\n"
            }
            "date" -> {
                val inner = renderFb2InlineChildren(el, assets, idToFile, currentFile)
                "<p class=\"date\"$idAttr>$inner</p>\n"
            }
            "annotation" -> {
                val inner = renderFb2ElementChildren(el, assets, idToFile, currentFile, headingLevel)
                "<aside class=\"annotation\"$idAttr>$inner</aside>\n"
            }
            "table" -> {
                val inner = renderFb2ElementChildren(el, assets, idToFile, currentFile, headingLevel)
                "<table$idAttr>$inner</table>\n"
            }
            "tr" -> "<tr$idAttr>${renderFb2ElementChildren(el, assets, idToFile, currentFile, headingLevel)}</tr>\n"
            "th" -> "<th$idAttr>${renderFb2InlineChildren(el, assets, idToFile, currentFile)}</th>"
            "td" -> "<td$idAttr>${renderFb2InlineChildren(el, assets, idToFile, currentFile)}</td>"
            "image" -> renderFb2Image(el, assets)
            else -> renderFb2Inline(el, assets, idToFile, currentFile)
        }
    }

    private fun renderFb2TitleInline(titleEl: Element): String {
        val parts = mutableListOf<String>()
        val children = titleEl.childNodes
        for (i in 0 until children.length) {
            val n = children.item(i)
            when (n.nodeType) {
                Node.TEXT_NODE -> {
                    val t = n.textContent.replace(Regex("\\s+"), " ").trim()
                    if (t.isNotEmpty()) parts.add(escapeXml(t))
                }
                Node.ELEMENT_NODE -> {
                    val t = n.textContent.replace(Regex("\\s+"), " ").trim()
                    if (t.isNotEmpty()) parts.add(escapeXml(t))
                }
            }
        }
        return parts.joinToString("<br/>")
    }

    private fun renderFb2InlineChildren(
        parent: Element,
        assets: Map<String, EmbeddedAsset>,
        idToFile: Map<String, String>,
        currentFile: String
    ): String {
        val sb = StringBuilder()
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val n = children.item(i)
            when (n.nodeType) {
                Node.TEXT_NODE -> sb.append(escapeXml(n.textContent))
                Node.ELEMENT_NODE -> sb.append(renderFb2Inline(n as Element, assets, idToFile, currentFile))
            }
        }
        return sb.toString()
    }

    private fun renderFb2Inline(
        el: Element,
        assets: Map<String, EmbeddedAsset>,
        idToFile: Map<String, String>,
        currentFile: String
    ): String {
        val tag = (el.localName ?: el.tagName).lowercase(Locale.ROOT)
        val inner = renderFb2InlineChildren(el, assets, idToFile, currentFile)
        return when (tag) {
            "emphasis" -> "<em>$inner</em>"
            "strong" -> "<strong>$inner</strong>"
            "strikethrough" -> "<del>$inner</del>"
            "sub" -> "<sub>$inner</sub>"
            "sup" -> "<sup>$inner</sup>"
            "code" -> "<code>$inner</code>"
            "style" -> "<span>$inner</span>"
            "a" -> {
                val rawHref = extractHrefAttr(el)
                val targetId = rawHref.removePrefix("#")
                val targetFile = if (rawHref.startsWith("#")) idToFile[targetId] else null
                val resolvedHref = when {
                    targetFile == currentFile -> "#$targetId"
                    targetFile != null -> "$targetFile#$targetId"
                    rawHref.startsWith("#") -> rawHref
                    else -> "#"
                }
                val isNote = el.getAttribute("type").equals("note", ignoreCase = true) || targetFile != null
                if (isNote) {
                    "<a href=\"${escapeXmlAttr(resolvedHref)}\" class=\"noteref\" epub:type=\"noteref\">$inner</a>"
                } else {
                    "<a href=\"${escapeXmlAttr(resolvedHref)}\">$inner</a>"
                }
            }
            "image" -> renderFb2Image(el, assets)
            else -> inner
        }
    }

    private fun renderFb2Image(el: Element, assets: Map<String, EmbeddedAsset>): String {
        val href = extractHrefAttr(el).removePrefix("#")
        val asset = assets[href] ?: return ""
        val alt = el.getAttribute("alt").ifBlank { el.getAttribute("title") }
        return "<figure><img src=\"images/${escapeXmlAttr(asset.fileName)}\" alt=\"${escapeXmlAttr(alt)}\"/></figure>\n"
    }

    private fun extractHrefAttr(el: Element): String {
        val direct = el.getAttribute("l:href").ifBlank {
            el.getAttribute("xlink:href").ifBlank { el.getAttribute("href") }
        }
        if (direct.isNotBlank()) return direct
        val attrs = el.attributes
        for (i in 0 until attrs.length) {
            val attr = attrs.item(i)
            if (attr.localName == "href" || attr.nodeName.endsWith(":href")) {
                return attr.nodeValue.orEmpty()
            }
        }
        return ""
    }

    // -------------------------------------------------------------------------
    // MOBI / AZW / AZW3 (PalmDB + PalmDOC LZ77 + EXTH)
    // -------------------------------------------------------------------------

    private fun parseMobi(source: File, fallbackTitle: String, fallbackAuthor: String): ParsedBook {
        val data = readBoundedFile(source)
        if (data.size < 86) throw IOException("Nieprawidłowy plik MOBI/AZW (zbyt mały nagłówek)")

        val ident = String(data, 60, 8, StandardCharsets.US_ASCII)
        if (ident != "BOOKMOBI" && ident != "TEXtREAd") {
            throw IOException("Nieobsługiwany nagłówek PalmDB: $ident")
        }

        val dbName = decodeNullTerminated(data, 0, 32, Charset.forName("windows-1252"))
        val numRecords = readUInt16BE(data, 76)
        if (numRecords <= 0 || 78 + numRecords * 8 > data.size) {
            throw IOException("Uszkodzona tablica rekordów PalmDB")
        }

        val recordOffsets = IntArray(numRecords)
        for (i in 0 until numRecords) {
            val off = readUInt32BE(data, 78 + i * 8).toInt()
            if (off < 0 || off > data.size || (i > 0 && off < recordOffsets[i - 1])) {
                throw IOException("Nieprawidłowe przesunięcie rekordu PalmDB #$i")
            }
            recordOffsets[i] = off
        }

        fun recordBytes(index: Int): ByteArray {
            if (index !in 0 until numRecords) return ByteArray(0)
            val start = recordOffsets[index]
            val end = if (index + 1 < numRecords) recordOffsets[index + 1] else data.size
            if (end <= start) return ByteArray(0)
            return data.copyOfRange(start, end)
        }

        val rec0 = recordBytes(0)
        if (rec0.size < 16) throw IOException("Uszkodzony rekord 0 MOBI")

        val compression = readUInt16BE(rec0, 0)
        val textLength = readUInt32BE(rec0, 4)
        val textRecordCount = readUInt16BE(rec0, 8)
        val encryptionType = readUInt16BE(rec0, 12)

        if (encryptionType != 0) {
            throw IOException("Plik MOBI/AZW jest zabezpieczony DRM (szyfrowanie=$encryptionType) i nie może zostać otwarty")
        }
        if (compression !in listOf(1, 2)) {
            throw IOException("Nieobsługiwana kompresja MOBI/AZW (kod=$compression; np. HUFF/CDIC)")
        }

        var charset: Charset = Charset.forName("windows-1252")
        var mobiTitle = ""
        var mobiAuthor = ""
        var mobiLanguage = "pl"
        var firstImageIndex = -1
        var coverOffset = -1
        var extraDataFlags = 0

        if (rec0.size >= 24 && String(rec0, 16, 4, StandardCharsets.US_ASCII) == "MOBI") {
            val mobiHeaderLength = readUInt32BE(rec0, 20).toInt()
            if (rec0.size >= 32) {
                val encodingCode = readUInt32BE(rec0, 28)
                charset = when (encodingCode) {
                    65001L -> StandardCharsets.UTF_8
                    1252L -> Charset.forName("windows-1252")
                    else -> StandardCharsets.UTF_8
                }
            }
            if (rec0.size >= 92) {
                val fullNameOffset = readUInt32BE(rec0, 84).toInt()
                val fullNameLen = readUInt32BE(rec0, 88).toInt()
                if (fullNameOffset in 0 until rec0.size && fullNameLen > 0 && fullNameOffset + fullNameLen <= rec0.size) {
                    mobiTitle = String(rec0, fullNameOffset, fullNameLen, charset)
                }
            }
            if (rec0.size >= 112) {
                val firstImg = readUInt32BE(rec0, 108).toInt()
                if (firstImg in 1 until numRecords) firstImageIndex = firstImg
            }
            if (mobiHeaderLength >= 228 && rec0.size >= 244) {
                val rawFlags = readUInt32BE(rec0, 240)
                if (rawFlags != 0xFFFFFFFFL) {
                    extraDataFlags = rawFlags.toInt()
                }
            }
            val exthFlags = if (rec0.size >= 132) readUInt32BE(rec0, 128) else 0L
            val exthStart = 16 + mobiHeaderLength
            if ((exthFlags and 0x40L) != 0L && exthStart + 12 <= rec0.size &&
                String(rec0, exthStart, 4, StandardCharsets.US_ASCII) == "EXTH"
            ) {
                val exthRecCount = readUInt32BE(rec0, exthStart + 8).toInt().coerceIn(0, 2000)
                var pos = exthStart + 12
                val authors = mutableListOf<String>()
                for (r in 0 until exthRecCount) {
                    if (pos + 8 > rec0.size) break
                    val recType = readUInt32BE(rec0, pos).toInt()
                    val recLen = readUInt32BE(rec0, pos + 4).toInt()
                    if (recLen < 8 || pos + recLen > rec0.size) break
                    val payloadStart = pos + 8
                    val payloadLen = recLen - 8
                    when (recType) {
                        100 -> {
                            val a = String(rec0, payloadStart, payloadLen, charset).trim()
                            if (a.isNotBlank()) authors.add(a)
                        }
                        201 -> if (payloadLen >= 4) {
                            coverOffset = readUInt32BE(rec0, payloadStart).toInt()
                        }
                        503 -> {
                            val t = String(rec0, payloadStart, payloadLen, charset).trim()
                            if (t.isNotBlank()) mobiTitle = t
                        }
                        524 -> {
                            val l = String(rec0, payloadStart, payloadLen, charset).trim()
                            if (l.isNotBlank()) mobiLanguage = l.take(16)
                        }
                    }
                    pos += recLen
                }
                if (authors.isNotEmpty()) mobiAuthor = authors.joinToString(", ")
            }
        }

        val maxTextRecords = minOf(textRecordCount, numRecords - 1).coerceAtLeast(0)
        val rawOut = ByteArrayOutputStream()
        for (i in 1..maxTextRecords) {
            val rec = recordBytes(i)
            val trimmed = stripMobiTrailingBytes(rec, extraDataFlags)
            val decompressed = when (compression) {
                1 -> trimmed
                2 -> decompressPalmDocLz77(trimmed)
                else -> trimmed
            }
            rawOut.write(decompressed)
            if (rawOut.size() > MAX_TEXT_BYTES) {
                throw IOException("Rozpakowany tekst MOBI przekracza limit")
            }
        }

        val allBytes = rawOut.toByteArray()
        val effectiveBytes = if (textLength in 1 until allBytes.size.toLong()) {
            allBytes.copyOf(textLength.toInt())
        } else {
            allBytes
        }
        val decodedText = String(effectiveBytes, charset)

        // Extract embedded images from image records
        val assets = mutableListOf<EmbeddedAsset>()
        val recindexMap = mutableMapOf<Int, String>()
        if (firstImageIndex in 1 until numRecords) {
            var totalBytes = 0L
            for (idx in firstImageIndex until numRecords) {
                if (assets.size >= MAX_EMBEDDED_ASSETS) break
                val imgBytes = recordBytes(idx)
                if (imgBytes.size < 8) continue
                val magicStr = String(imgBytes, 0, minOf(4, imgBytes.size), StandardCharsets.US_ASCII)
                if (magicStr == "FLIS" || magicStr == "FCIS" || magicStr == "FDST" || magicStr == "EOF\r") {
                    break
                }
                val detected = detectImageFormat(imgBytes) ?: continue
                if (imgBytes.size > MAX_ASSET_BYTES) continue
                totalBytes += imgBytes.size
                if (totalBytes > MAX_TOTAL_ASSET_BYTES) break
                val imgOffset = idx - firstImageIndex
                val oneBased = imgOffset + 1
                val fileName = "mobi_%04d.%s".format(oneBased, detected.first)
                val isCover = (coverOffset >= 0 && imgOffset == coverOffset) || (coverOffset < 0 && assets.isEmpty())
                assets.add(EmbeddedAsset(fileName, detected.second, imgBytes, isCover = isCover))
                recindexMap[oneBased] = "images/$fileName"
            }
        }

        val finalTitle = cleanMeta(mobiTitle).ifBlank { cleanMeta(dbName) }.ifBlank { fallbackTitle }
        val finalAuthor = cleanMeta(mobiAuthor).ifBlank { fallbackAuthor }

        val looksLikeHtml = decodedText.contains("<html", ignoreCase = true) ||
            decodedText.contains("<body", ignoreCase = true) ||
            decodedText.contains("<p", ignoreCase = true) ||
            decodedText.contains("<div", ignoreCase = true) ||
            decodedText.contains("<mbp:pagebreak", ignoreCase = true)

        val chapters = if (looksLikeHtml) {
            convertHtmlStringToChapters(decodedText, finalTitle, recindexMap)
        } else {
            splitPlainTextChapters(decodedText, finalTitle)
        }

        return ParsedBook(
            title = finalTitle,
            author = finalAuthor,
            language = mobiLanguage,
            chapters = chapters,
            assets = assets
        )
    }

    internal fun decompressPalmDocLz77(input: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(input.size * 2)
        var i = 0
        while (i < input.size) {
            val b = input[i++].toInt() and 0xFF
            when {
                b == 0 -> out.write(0)
                b in 1..8 -> {
                    val count = minOf(b, input.size - i)
                    out.write(input, i, count)
                    i += count
                }
                b in 0x09..0x7F -> out.write(b)
                b in 0x80..0xBF -> {
                    if (i >= input.size) break
                    val next = input[i++].toInt() and 0xFF
                    val pair = (b shl 8) or next
                    val distance = (pair ushr 3) and 0x7FF
                    val length = (pair and 0x07) + 3
                    if (distance in 1..out.size()) {
                        val current = out.toByteArray()
                        var srcIdx = current.size - distance
                        // Copy byte-by-byte to support overlapping runs (distance < length)
                        val buf = ArrayList<Byte>(length)
                        for (k in 0 until length) {
                            val byteVal = if (srcIdx < current.size) {
                                current[srcIdx++]
                            } else {
                                buf[srcIdx++ - current.size]
                            }
                            buf.add(byteVal)
                            out.write(byteVal.toInt() and 0xFF)
                        }
                    }
                }
                else -> { // 0xC0..0xFF -> space + (b xor 0x80)
                    out.write(0x20)
                    out.write(b xor 0x80)
                }
            }
        }
        return out.toByteArray()
    }

    private fun stripMobiTrailingBytes(record: ByteArray, extraFlags: Int): ByteArray {
        if (extraFlags == 0 || record.isEmpty()) return record
        var end = record.size
        // Trailing variable-width entries for bits 1..15
        for (bit in 15 downTo 1) {
            if ((extraFlags and (1 shl bit)) == 0) continue
            val size = readTrailingVarInt(record, end)
            if (size <= 0 || size > end) return record
            end -= size
        }
        // Multibyte UTF-8 character overlap (bit 0)
        if ((extraFlags and 1) != 0 && end > 0) {
            val trailCount = (record[end - 1].toInt() and 0x03) + 1
            if (trailCount in 1..end) {
                end -= trailCount
            }
        }
        return if (end == record.size) record else record.copyOf(end)
    }

    private fun readTrailingVarInt(data: ByteArray, end: Int): Int {
        var value = 0
        var shift = 0
        var pos = end - 1
        while (pos >= 0 && pos >= end - 4) {
            val b = data[pos].toInt() and 0xFF
            value = value or ((b and 0x7F) shl shift)
            if ((b and 0x80) != 0) return value
            shift += 7
            pos--
        }
        return 0
    }

    // -------------------------------------------------------------------------
    // TXT
    // -------------------------------------------------------------------------

    private fun parseTxt(bytes: ByteArray, fallbackTitle: String, fallbackAuthor: String): ParsedBook {
        val text = decodeTextAuto(bytes)
        val chapters = splitPlainTextChapters(text, fallbackTitle)
        return ParsedBook(
            title = fallbackTitle,
            author = fallbackAuthor,
            language = "pl",
            chapters = chapters
        )
    }

    private fun splitPlainTextChapters(rawText: String, fallbackTitle: String): List<ChapterContent> {
        val normalized = rawText.replace("\r\n", "\n").replace('\r', '\n')
        val blocks = normalized.split(Regex("\n\\s*\n+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (blocks.isEmpty()) {
            return listOf(ChapterContent(fallbackTitle, "<p>Brak treści.</p>"))
        }

        val headingRegex = Regex(
            """^(?:Rozdział|ROZDZIAŁ|Chapter|CHAPTER|Część|CZĘŚĆ|Part|PART|Tom|TOM|Księga|KSIĘGA|Prolog|PROLOG|Epilog|EPILOG)\b.{0,80}$|^[IVXLC]{1,8}\.?$"""
        )

        val chapters = mutableListOf<ChapterContent>()
        var currentTitle = fallbackTitle
        val currentHtml = StringBuilder()
        var currentChars = 0

        fun flushChapter() {
            if (currentHtml.isNotEmpty()) {
                chapters.add(ChapterContent(currentTitle, currentHtml.toString()))
                currentHtml.setLength(0)
                currentChars = 0
            }
        }

        for (block in blocks) {
            val singleLine = !block.contains('\n')
            val isHeading = singleLine && block.length <= 90 && headingRegex.matches(block)
            if (isHeading) {
                if (currentChars > 0) flushChapter()
                currentTitle = block.take(120)
                currentHtml.append("<h1>").append(escapeXml(block)).append("</h1>\n")
                currentChars += block.length
                continue
            }

            if (currentChars >= MAX_CHAPTER_CHARS) {
                flushChapter()
                currentTitle = "Część ${chapters.size + 1}"
            }

            val lines = block.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
            currentHtml.append("<p>")
            currentHtml.append(lines.joinToString("<br/>\n") { escapeXml(it) })
            currentHtml.append("</p>\n")
            currentChars += block.length
        }
        flushChapter()
        return chapters
    }

    // -------------------------------------------------------------------------
    // Markdown (.md)
    // -------------------------------------------------------------------------

    private fun parseMarkdown(bytes: ByteArray, fallbackTitle: String, fallbackAuthor: String): ParsedBook {
        val text = decodeTextAuto(bytes).replace("\r\n", "\n").replace('\r', '\n')
        val lines = text.split('\n')

        var detectedTitle = ""
        val chapters = mutableListOf<ChapterContent>()
        var currentTitle = fallbackTitle
        val body = StringBuilder()
        var currentChars = 0

        fun flushChapter() {
            if (body.isNotEmpty()) {
                chapters.add(ChapterContent(currentTitle, body.toString()))
                body.setLength(0)
                currentChars = 0
            }
        }

        var i = 0
        val paragraphBuf = mutableListOf<String>()
        fun flushParagraph() {
            if (paragraphBuf.isNotEmpty()) {
                val joined = paragraphBuf.joinToString(" ") { it.trim() }
                body.append("<p>").append(renderMarkdownInline(joined)).append("</p>\n")
                currentChars += joined.length
                paragraphBuf.clear()
            }
        }

        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()

            // Fenced code block
            if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
                flushParagraph()
                val fence = trimmed.take(3)
                i++
                val codeLines = mutableListOf<String>()
                while (i < lines.size && !lines[i].trim().startsWith(fence)) {
                    codeLines.add(lines[i])
                    i++
                }
                body.append("<pre><code>")
                    .append(escapeXml(codeLines.joinToString("\n")))
                    .append("</code></pre>\n")
                currentChars += codeLines.sumOf { it.length + 1 }
                i++
                continue
            }

            if (trimmed.isEmpty()) {
                flushParagraph()
                if (currentChars >= MAX_CHAPTER_CHARS) {
                    flushChapter()
                    currentTitle = "Część ${chapters.size + 1}"
                }
                i++
                continue
            }

            // ATX Heading
            val headingMatch = Regex("""^(#{1,6})\s+(.+?)\s*#*$""").find(trimmed)
            if (headingMatch != null) {
                flushParagraph()
                val level = headingMatch.groupValues[1].length
                val headingText = headingMatch.groupValues[2].trim()
                if (level == 1 && detectedTitle.isEmpty()) detectedTitle = headingText
                if (level <= 2 && currentChars > 0) {
                    flushChapter()
                    currentTitle = headingText.take(120)
                } else if (chapters.isEmpty() && currentChars == 0 && level <= 2) {
                    currentTitle = headingText.take(120)
                }
                body.append("<h$level>").append(renderMarkdownInline(headingText)).append("</h$level>\n")
                currentChars += headingText.length
                i++
                continue
            }

            // Horizontal rule
            if (Regex("""^(?:[-*_]\s*){3,}$""").matches(trimmed)) {
                flushParagraph()
                body.append("<hr/>\n")
                i++
                continue
            }

            // Blockquote
            if (trimmed.startsWith(">")) {
                flushParagraph()
                val quoteLines = mutableListOf<String>()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    quoteLines.add(lines[i].trim().removePrefix(">").trimStart())
                    i++
                }
                body.append("<blockquote><p>")
                    .append(renderMarkdownInline(quoteLines.joinToString(" ")))
                    .append("</p></blockquote>\n")
                currentChars += quoteLines.sumOf { it.length }
                continue
            }

            // Unordered list
            if (Regex("""^[-*+]\s+.+$""").matches(trimmed)) {
                flushParagraph()
                body.append("<ul>\n")
                while (i < lines.size && Regex("""^[-*+]\s+.+$""").matches(lines[i].trim())) {
                    val item = lines[i].trim().replaceFirst(Regex("""^[-*+]\s+"""), "")
                    body.append("<li>").append(renderMarkdownInline(item)).append("</li>\n")
                    currentChars += item.length
                    i++
                }
                body.append("</ul>\n")
                continue
            }

            // Ordered list
            if (Regex("""^\d+\.\s+.+$""").matches(trimmed)) {
                flushParagraph()
                body.append("<ol>\n")
                while (i < lines.size && Regex("""^\d+\.\s+.+$""").matches(lines[i].trim())) {
                    val item = lines[i].trim().replaceFirst(Regex("""^\d+\.\s+"""), "")
                    body.append("<li>").append(renderMarkdownInline(item)).append("</li>\n")
                    currentChars += item.length
                    i++
                }
                body.append("</ol>\n")
                continue
            }

            paragraphBuf.add(line)
            i++
        }

        flushParagraph()
        flushChapter()

        val finalTitle = detectedTitle.ifBlank { fallbackTitle }
        return ParsedBook(
            title = cleanMeta(finalTitle),
            author = fallbackAuthor,
            language = "pl",
            chapters = chapters
        )
    }

    private fun renderMarkdownInline(raw: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < raw.length) {
            // Inline code `...`
            if (raw[i] == '`') {
                val close = raw.indexOf('`', i + 1)
                if (close > i + 1) {
                    sb.append("<code>").append(escapeXml(raw.substring(i + 1, close))).append("</code>")
                    i = close + 1
                    continue
                }
            }
            // Bold **...** or __...__
            if (i + 1 < raw.length && ((raw[i] == '*' && raw[i + 1] == '*') || (raw[i] == '_' && raw[i + 1] == '_'))) {
                val marker = raw.substring(i, i + 2)
                val close = raw.indexOf(marker, i + 2)
                if (close > i + 2) {
                    sb.append("<strong>").append(renderMarkdownInline(raw.substring(i + 2, close))).append("</strong>")
                    i = close + 2
                    continue
                }
            }
            // Italic *...* or _..._
            if ((raw[i] == '*' || raw[i] == '_')) {
                val marker = raw[i]
                val close = raw.indexOf(marker, i + 1)
                if (close > i + 1 && !raw.substring(i + 1, close).startsWith(" ")) {
                    sb.append("<em>").append(renderMarkdownInline(raw.substring(i + 1, close))).append("</em>")
                    i = close + 1
                    continue
                }
            }
            // Link [label](url) -> safe span/text (no external navigation)
            if (raw[i] == '[') {
                val closeBracket = raw.indexOf(']', i + 1)
                if (closeBracket > i && closeBracket + 1 < raw.length && raw[closeBracket + 1] == '(') {
                    val closeParen = raw.indexOf(')', closeBracket + 2)
                    if (closeParen > closeBracket + 1) {
                        val label = raw.substring(i + 1, closeBracket)
                        sb.append("<span class=\"link\">").append(renderMarkdownInline(label)).append("</span>")
                        i = closeParen + 1
                        continue
                    }
                }
            }
            sb.append(escapeXmlChar(raw[i]))
            i++
        }
        return sb.toString()
    }

    // -------------------------------------------------------------------------
    // HTML / HTM
    // -------------------------------------------------------------------------

    private fun parseHtmlFile(bytes: ByteArray, fallbackTitle: String, fallbackAuthor: String): ParsedBook {
        val asciiHead = String(bytes, 0, minOf(bytes.size, 2048), StandardCharsets.ISO_8859_1)
        val metaCharset = Regex("""charset\s*=\s*["']?([A-Za-z0-9._-]+)""", RegexOption.IGNORE_CASE)
            .find(asciiHead)?.groupValues?.get(1)
        val rawHtml = if (metaCharset != null) {
            runCatching { String(bytes, Charset.forName(metaCharset)) }.getOrElse { decodeTextAuto(bytes) }
        } else {
            decodeTextAuto(bytes)
        }

        val titleFromHead = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(rawHtml)?.groupValues?.get(1)
            ?.let { decodeHtmlEntities(it).replace(Regex("\\s+"), " ").trim() }
            .orEmpty()
        val finalTitle = cleanMeta(titleFromHead).ifBlank { fallbackTitle }
        val chapters = convertHtmlStringToChapters(rawHtml, finalTitle)
        return ParsedBook(
            title = finalTitle,
            author = fallbackAuthor,
            language = "pl",
            chapters = chapters
        )
    }

    private fun convertHtmlStringToChapters(
        rawHtml: String,
        fallbackTitle: String,
        recindexMap: Map<Int, String> = emptyMap()
    ): List<ChapterContent> {
        var cleaned = rawHtml
            .replace(Regex("(?is)<!DOCTYPE[^>]*>"), "")
            .replace(Regex("(?is)<!--.*?-->"), "")
            .replace(Regex("(?is)<(script|style|noscript|iframe|object|embed|head|guide)[^>]*>.*?</\\1>"), "")
            .replace(Regex("(?is)<(script|style|noscript|iframe|object|embed|head|guide)[^>]*/\\s*>"), "")

        val bodyMatch = Regex("(?is)<body[^>]*>(.*)</body>").find(cleaned)
        if (bodyMatch != null) cleaned = bodyMatch.groupValues[1]

        // Split on MOBI pagebreaks first if present
        val pageBreakParts = cleaned.split(Regex("(?is)<mbp:pagebreak[^>]*/?>"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val rawSegments = if (pageBreakParts.size > 1) {
            pageBreakParts
        } else {
            splitHtmlByHeadingsOrSize(cleaned)
        }

        val chapters = rawSegments.mapIndexedNotNull { idx, segment ->
            val xhtml = sanitizeHtmlSegmentToXhtml(segment, recindexMap)
            val plainCheck = xhtml.replace(Regex("<[^>]+>"), "").trim()
            if (plainCheck.isEmpty() && !xhtml.contains("<img")) return@mapIndexedNotNull null
            val heading = Regex("(?is)<h[12][^>]*>(.*?)</h[12]>").find(xhtml)?.groupValues?.get(1)
                ?.replace(Regex("<[^>]+>"), "")
                ?.replace(Regex("\\s+"), " ")
                ?.trim()
                ?.take(120)
            val title = heading?.ifBlank { null }
                ?: if (rawSegments.size == 1) fallbackTitle else "Rozdział ${idx + 1}"
            ChapterContent(title, xhtml)
        }

        return chapters.ifEmpty {
            listOf(ChapterContent(fallbackTitle, sanitizeHtmlSegmentToXhtml(cleaned, recindexMap)))
        }
    }

    private fun splitHtmlByHeadingsOrSize(html: String): List<String> {
        val headingSplits = Regex("(?is)(?=<h[12](?:\\s[^>]*)?>)").split(html)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val baseChunks = if (headingSplits.size > 1) headingSplits else listOf(html)
        val result = mutableListOf<String>()
        for (chunk in baseChunks) {
            if (chunk.length <= MAX_CHAPTER_CHARS * 2) {
                result.add(chunk)
            } else {
                // Sub-split large blocks at </p> or </div> boundaries
                var start = 0
                while (start < chunk.length) {
                    val targetEnd = (start + MAX_CHAPTER_CHARS).coerceAtMost(chunk.length)
                    if (targetEnd >= chunk.length) {
                        result.add(chunk.substring(start))
                        break
                    }
                    val pEnd = chunk.indexOf("</p>", targetEnd, ignoreCase = true)
                    val divEnd = chunk.indexOf("</div>", targetEnd, ignoreCase = true)
                    val cut = listOf(pEnd, divEnd).filter { it in targetEnd until (start + MAX_CHAPTER_CHARS * 2) }
                        .minOrNull()
                    val actualEnd = if (cut != null) {
                        chunk.indexOf('>', cut) + 1
                    } else {
                        targetEnd
                    }
                    result.add(chunk.substring(start, actualEnd))
                    start = actualEnd
                }
            }
        }
        return result
    }

    private val VOID_TAGS = setOf("br", "hr", "img")
    private val BLOCK_TAGS = setOf(
        "h1", "h2", "h3", "h4", "h5", "h6", "p", "div", "blockquote", "pre",
        "ul", "ol", "li", "section", "article", "header", "footer", "aside",
        "figure", "figcaption", "table", "thead", "tbody", "tr", "th", "td", "dl", "dt", "dd"
    )
    private val INLINE_TAGS = setOf(
        "b", "strong", "i", "em", "u", "s", "del", "ins", "sub", "sup",
        "code", "kbd", "samp", "small", "mark", "q", "cite", "span", "a"
    )

    private fun sanitizeHtmlSegmentToXhtml(segment: String, recindexMap: Map<Int, String>): String {
        val out = StringBuilder()
        val openStack = ArrayDeque<String>()
        val tagRegex = Regex("<(/?)([a-zA-Z0-9:]+)([^>]*)>")
        var cursor = 0

        fun closeTag(tag: String) {
            val idx = openStack.lastIndexOf(tag)
            if (idx < 0) return
            while (openStack.size > idx) {
                val popped = openStack.removeLast()
                out.append("</").append(popped).append(">")
            }
        }

        for (match in tagRegex.findAll(segment)) {
            if (match.range.first > cursor) {
                val text = decodeHtmlEntities(segment.substring(cursor, match.range.first))
                out.append(escapeXml(text))
            }
            cursor = match.range.last + 1
            val isClosing = match.groupValues[1] == "/"
            val rawTag = match.groupValues[2].lowercase(Locale.ROOT)
            val attrsRaw = match.groupValues[3]
            val selfClosing = attrsRaw.trimEnd().endsWith("/")

            val tag = when (rawTag) {
                "mbp:section", "mbp:nu" -> continue
                else -> rawTag.substringAfter(':')
            }

            if (tag in VOID_TAGS) {
                if (isClosing) continue
                when (tag) {
                    "br" -> out.append("<br/>")
                    "hr" -> out.append("<hr/>")
                    "img" -> {
                        val recAttr = extractAttr(attrsRaw, "recindex")?.toIntOrNull()
                        val resolvedSrc = recAttr?.let { recindexMap[it] }
                        if (resolvedSrc != null) {
                            val alt = extractAttr(attrsRaw, "alt").orEmpty()
                            out.append("<img src=\"").append(escapeXmlAttr(resolvedSrc))
                                .append("\" alt=\"").append(escapeXmlAttr(alt)).append("\"/>")
                        }
                    }
                }
                continue
            }

            if (tag !in BLOCK_TAGS && tag !in INLINE_TAGS) {
                continue
            }

            if (isClosing) {
                closeTag(tag)
            } else {
                // Auto-close unclosed <p> or <li> when a new block starts
                if (tag == "p" && openStack.lastOrNull() == "p") {
                    closeTag("p")
                } else if (tag == "li" && openStack.lastOrNull() == "li") {
                    closeTag("li")
                }
                val idAttr = extractAttr(attrsRaw, "id")
                    ?.takeIf { it.matches(Regex("[A-Za-z_][A-Za-z0-9_.:-]{0,80}")) }
                val attrSb = StringBuilder()
                if (idAttr != null) {
                    attrSb.append(" id=\"").append(escapeXmlAttr(idAttr)).append("\"")
                }
                if (tag == "a") {
                    val href = extractAttr(attrsRaw, "href")
                    if (href != null && href.startsWith("#")) {
                        attrSb.append(" href=\"").append(escapeXmlAttr(href)).append("\"")
                    }
                }
                out.append("<").append(tag).append(attrSb)
                if (selfClosing) {
                    out.append("/>")
                } else {
                    out.append(">")
                    openStack.addLast(tag)
                }
            }
        }

        if (cursor < segment.length) {
            out.append(escapeXml(decodeHtmlEntities(segment.substring(cursor))))
        }
        while (openStack.isNotEmpty()) {
            out.append("</").append(openStack.removeLast()).append(">")
        }

        val result = out.toString().trim()
        return if (result.startsWith("<")) result else "<p>$result</p>"
    }

    private fun extractAttr(attrsRaw: String, name: String): String? {
        val m = Regex("""\b$name\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'=<>`]+))""", RegexOption.IGNORE_CASE)
            .find(attrsRaw) ?: return null
        return m.groupValues[1].ifEmpty { m.groupValues[2].ifEmpty { m.groupValues[3] } }
    }

    // -------------------------------------------------------------------------
    // Standard EPUB writer
    // -------------------------------------------------------------------------

    private fun writeEpub(
        outputEpub: File,
        title: String,
        author: String,
        language: String,
        chapters: List<ChapterContent>,
        assets: List<EmbeddedAsset>
    ) {
        val bookUuid = UUID.randomUUID().toString()
        val safeTitle = cleanMeta(title).ifBlank { "Książka" }
        val safeAuthor = cleanMeta(author).ifBlank { "Nieznany autor" }
        val safeLang = language.replace(Regex("[^A-Za-z0-9-]"), "").ifBlank { "pl" }

        outputEpub.parentFile?.mkdirs()
        val tempOut = File.createTempFile("conv-", ".epub.tmp", outputEpub.parentFile)
        try {
            ZipOutputStream(tempOut.outputStream().buffered()).use { zip ->
                // 1. mimetype must be first and STORED uncompressed per EPUB spec
                val mimeBytes = "application/epub+zip".toByteArray(StandardCharsets.US_ASCII)
                val mimeEntry = ZipEntry("mimetype").apply {
                    method = ZipEntry.STORED
                    size = mimeBytes.size.toLong()
                    compressedSize = mimeBytes.size.toLong()
                    crc = CRC32().apply { update(mimeBytes) }.value
                }
                zip.putNextEntry(mimeEntry)
                zip.write(mimeBytes)
                zip.closeEntry()

                fun putText(path: String, text: String) {
                    zip.putNextEntry(ZipEntry(path))
                    zip.write(text.toByteArray(StandardCharsets.UTF_8))
                    zip.closeEntry()
                }

                // 2. META-INF/container.xml
                putText(
                    "META-INF/container.xml",
                    """<?xml version="1.0" encoding="UTF-8"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
  <rootfiles>
    <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
  </rootfiles>
</container>
"""
                )

                // 3. OEBPS/style.css
                putText(
                    "OEBPS/style.css",
                    """
body { line-height: 1.65; }
h1, h2, h3 { margin-top: 1.2em; margin-bottom: 0.6em; line-height: 1.25; }
p { margin: 0 0 0.85em 0; text-indent: 0; }
blockquote { margin: 1em 1.5em; font-style: italic; }
.epigraph { margin: 0.8em 0 1.4em 25%; font-style: italic; }
.poem { margin: 1em 1.5em; }
.stanza { margin-bottom: 0.9em; }
.verse { margin: 0; }
.text-author { text-align: right; font-style: italic; }
.spacer { margin: 0.6em 0; }
figure { margin: 1em auto; text-align: center; }
img { max-width: 100%; height: auto; }
pre { padding: 0.8em; overflow-x: auto; }
""".trimIndent()
                )

                // 4. Embedded images
                var coverAssetId: String? = null
                val manifestAssets = StringBuilder()
                assets.forEachIndexed { idx, asset ->
                    val itemId = if (asset.isCover && coverAssetId == null) {
                        coverAssetId = "cover-image"
                        "cover-image"
                    } else {
                        "img-${idx + 1}"
                    }
                    val entryPath = "OEBPS/images/${asset.fileName}"
                    zip.putNextEntry(ZipEntry(entryPath))
                    zip.write(asset.bytes)
                    zip.closeEntry()
                    val props = if (itemId == "cover-image") " properties=\"cover-image\"" else ""
                    manifestAssets.append("    <item id=\"$itemId\" href=\"images/${escapeXmlAttr(asset.fileName)}\" media-type=\"${escapeXmlAttr(asset.mimeType)}\"$props/>\n")
                }

                // 5. Chapters
                val manifestChapters = StringBuilder()
                val spineItems = StringBuilder()
                val navPoints = StringBuilder()
                chapters.forEachIndexed { index, ch ->
                    val num = index + 1
                    val fileName = "ch%03d.xhtml".format(num)
                    val chTitle = cleanMeta(ch.title).ifBlank { "Rozdział $num" }
                    val xhtml = """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops" xml:lang="$safeLang">
<head>
  <meta charset="UTF-8"/>
  <title>${escapeXml(chTitle)}</title>
  <link rel="stylesheet" type="text/css" href="style.css"/>
</head>
<body>
${ch.bodyXhtml}
</body>
</html>
"""
                    putText("OEBPS/$fileName", xhtml)
                    val id = "ch$num"
                    manifestChapters.append("    <item id=\"$id\" href=\"$fileName\" media-type=\"application/xhtml+xml\"/>\n")
                    spineItems.append("    <itemref idref=\"$id\"/>\n")
                    navPoints.append(
                        """    <navPoint id="navPoint-$num" playOrder="$num">
      <navLabel><text>${escapeXml(chTitle)}</text></navLabel>
      <content src="$fileName"/>
    </navPoint>
"""
                    )
                }

                // 6. OEBPS/content.opf
                val coverMeta = if (coverAssetId != null) {
                    "\n    <meta name=\"cover\" content=\"$coverAssetId\"/>"
                } else ""
                putText(
                    "OEBPS/content.opf",
                    """<?xml version="1.0" encoding="UTF-8"?>
<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="BookId">
  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
    <dc:title>${escapeXml(safeTitle)}</dc:title>
    <dc:creator>${escapeXml(safeAuthor)}</dc:creator>
    <dc:language>$safeLang</dc:language>
    <dc:identifier id="BookId">urn:uuid:$bookUuid</dc:identifier>$coverMeta
  </metadata>
  <manifest>
    <item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>
    <item id="css" href="style.css" media-type="text/css"/>
$manifestChapters$manifestAssets  </manifest>
  <spine toc="ncx">
$spineItems  </spine>
</package>
"""
                )

                // 7. OEBPS/toc.ncx
                putText(
                    "OEBPS/toc.ncx",
                    """<?xml version="1.0" encoding="UTF-8"?>
<ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1">
  <head>
    <meta name="dtb:uid" content="urn:uuid:$bookUuid"/>
    <meta name="dtb:depth" content="1"/>
  </head>
  <docTitle><text>${escapeXml(safeTitle)}</text></docTitle>
  <navMap>
$navPoints  </navMap>
</ncx>
"""
                )
            }
            if (outputEpub.exists()) outputEpub.delete()
            if (!tempOut.renameTo(outputEpub)) {
                tempOut.copyTo(outputEpub, overwrite = true)
            }
        } finally {
            tempOut.delete()
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private fun readBoundedFile(file: File): ByteArray {
        if (file.length() > MAX_TEXT_BYTES) {
            throw IOException("Plik przekracza maksymalny rozmiar konwersji (64 MB)")
        }
        return file.inputStream().use { it.readBounded(MAX_TEXT_BYTES) }
    }

    private fun java.io.InputStream.readBounded(limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (true) {
            val n = read(buf)
            if (n < 0) break
            if (out.size() + n > limit) throw IOException("Zawartość przekracza limit rozmiaru")
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun java.io.InputStream.readNBytesCompat(max: Int): ByteArray {
        val buf = ByteArray(max)
        var total = 0
        while (total < max) {
            val n = read(buf, total, max - total)
            if (n < 0) break
            total += n
        }
        return buf.copyOf(total)
    }

    private fun decodeTextAuto(bytes: ByteArray): String {
        if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        ) {
            return String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
        }
        if (bytes.size >= 2) {
            if (bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
                return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
            }
            if (bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
                return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
            }
        }
        val utf8Decoder = StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return runCatching {
            utf8Decoder.decode(ByteBuffer.wrap(bytes)).toString()
        }.getOrElse {
            String(bytes, Charset.forName("windows-1250"))
        }
    }

    private fun decodePrefixForSniff(bytes: ByteArray, len: Int): String {
        val slice = bytes.copyOf(len)
        return runCatching { decodeTextAuto(slice) }
            .getOrElse { String(slice, StandardCharsets.ISO_8859_1) }
    }

    private fun decodeNullTerminated(bytes: ByteArray, offset: Int, maxLen: Int, charset: Charset): String {
        var end = offset
        val limit = minOf(offset + maxLen, bytes.size)
        while (end < limit && bytes[end] != 0.toByte()) end++
        return String(bytes, offset, end - offset, charset).trim()
    }

    private fun readUInt16BE(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)

    private fun readUInt32BE(data: ByteArray, offset: Int): Long =
        ByteBuffer.wrap(data, offset, 4).order(ByteOrder.BIG_ENDIAN).int.toLong() and 0xFFFFFFFFL

    private fun detectImageFormat(bytes: ByteArray): Pair<String, String>? {
        if (bytes.size < 8) return null
        if (bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()) {
            return "jpg" to "image/jpeg"
        }
        if (bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        ) {
            return "png" to "image/png"
        }
        if (bytes[0] == 'G'.code.toByte() && bytes[1] == 'I'.code.toByte() && bytes[2] == 'F'.code.toByte()) {
            return "gif" to "image/gif"
        }
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()
        ) {
            return "webp" to "image/webp"
        }
        return null
    }

    private fun mimeToExt(mime: String, id: String): String? = when (mime.lowercase(Locale.ROOT)) {
        "image/jpeg", "image/jpg" -> "jpg"
        "image/png" -> "png"
        "image/gif" -> "gif"
        "image/webp" -> "webp"
        else -> when (id.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
            "jpg", "jpeg" -> "jpg"
            "png" -> "png"
            "gif" -> "gif"
            "webp" -> "webp"
            else -> null
        }
    }

    private fun normalizeImageMime(mime: String, ext: String): String = when (ext) {
        "jpg" -> "image/jpeg"
        "png" -> "image/png"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        else -> mime
    }

    private fun sanitizeAssetName(base: String, ext: String): String {
        val clean = base.replace(Regex("[^A-Za-z0-9_-]"), "_").take(64).ifBlank { "asset" }
        return "$clean.$ext"
    }

    private fun directChildren(parent: Element, localName: String): List<Element> {
        val out = mutableListOf<Element>()
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val el = children.item(i) as? Element ?: continue
            if ((el.localName ?: el.tagName).equals(localName, ignoreCase = true)) {
                out.add(el)
            }
        }
        return out
    }

    private fun firstElement(parent: Element, localName: String): Element? =
        parent.getElementsByTagNameNS("*", localName).item(0) as? Element
            ?: parent.getElementsByTagName(localName).item(0) as? Element

    private fun firstElementText(parent: Element, localName: String): String =
        firstElement(parent, localName)?.textContent?.replace(Regex("\\s+"), " ")?.trim().orEmpty()

    private fun cleanMeta(raw: String): String =
        raw.replace(Regex("[\\u0000-\\u001F]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(200)

    private fun decodeHtmlEntities(input: String): String {
        if (!input.contains('&')) return input
        return input
            .replace("&nbsp;", "\u00A0")
            .replace("&mdash;", "\u2014")
            .replace("&ndash;", "\u2013")
            .replace("&hellip;", "\u2026")
            .replace("&laquo;", "\u00AB")
            .replace("&raquo;", "\u00BB")
            .replace("&bdquo;", "\u201E")
            .replace("&rdquo;", "\u201D")
            .replace("&ldquo;", "\u201C")
            .replace("&lsquo;", "\u2018")
            .replace("&rsquo;", "\u2019")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")
            .replace(Regex("&#x([0-9a-fA-F]{1,6});")) { m ->
                val cp = m.groupValues[1].toIntOrNull(16) ?: return@replace ""
                if (isValidXmlCodePoint(cp)) String(Character.toChars(cp)) else ""
            }
            .replace(Regex("&#([0-9]{1,7});")) { m ->
                val cp = m.groupValues[1].toIntOrNull() ?: return@replace ""
                if (isValidXmlCodePoint(cp)) String(Character.toChars(cp)) else ""
            }
    }

    private fun isValidXmlCodePoint(cp: Int): Boolean =
        cp == 0x9 || cp == 0xA || cp == 0xD ||
            (cp in 0x20..0xD7FF) ||
            (cp in 0xE000..0xFFFD) ||
            (cp in 0x10000..0x10FFFF)

    private fun escapeXml(text: String): String {
        val sb = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val charCount = Character.charCount(cp)
            if (isValidXmlCodePoint(cp)) {
                when (cp) {
                    '&'.code -> sb.append("&amp;")
                    '<'.code -> sb.append("&lt;")
                    '>'.code -> sb.append("&gt;")
                    else -> sb.appendCodePoint(cp)
                }
            }
            i += charCount
        }
        return sb.toString()
    }

    private fun escapeXmlChar(c: Char): String = when (c) {
        '&' -> "&amp;"
        '<' -> "&lt;"
        '>' -> "&gt;"
        else -> if (c.code == 0x9 || c.code == 0xA || c.code == 0xD || c.code >= 0x20) c.toString() else ""
    }

    private fun escapeXmlAttr(text: String): String =
        escapeXml(text).replace("\"", "&quot;").replace("'", "&#39;")
}
