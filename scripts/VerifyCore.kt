import pl.librarium.LibraryShelf
import pl.librarium.reader.EpubArchive
import pl.librarium.reader.PageLayout
import pl.librarium.reader.SpeechChunks
import pl.librarium.reader.ReadingPosition
import pl.librarium.reader.ReadingTime
import pl.librarium.reader.ReadingPalettes
import pl.librarium.reader.ReadingPresets
import pl.librarium.reader.PdfSpread
import pl.librarium.network.SafeSourceUrl
import java.io.File

/** Runnable offline without Android dependencies: kotlin -cp core.jar:tests.jar VerifyCoreKt sample.epub */
fun main(args: Array<String>) {
    require(args.size == 1) { "Supply sample EPUB file" }
    EpubArchive(File(args[0])).use { book ->
        check(book.chapters.size >= 2)
        check(book.tableOfContents().isNotEmpty())
        check(book.html(0, 110, false, false, paginated = true, spreadColumns = 2)
            .contains("column-count:2!important"))
        val html = book.html(0, 110, true, false, paginated = true)
        check(html.contains("script-src 'none'"))
        check(html.indexOf("Content-Security-Policy") < html.indexOf("</head>"))
        for (i in 0..5) {
            val themed = book.html(0, 110, false, false, themeMode = i)
            val chosen = ReadingPalettes.byId(i)
            check(themed.contains("background:${chosen.backgroundCss()}!important"))
            check(themed.contains("color:${chosen.foregroundCss()}!important"))
            check(themed.contains("-webkit-text-fill-color:${chosen.foregroundCss()}!important"))
        }
        val hits = book.searchText("Librarium")
        check(hits.isNotEmpty() && hits.all { it.chapterIndex in book.chapters.indices && it.approximateFraction in 0f..1f })
        check(book.searchText("", limit = 5).isEmpty())
        check(book.searchText("Librarium", limit = 2).size <= 2)
        check(book.chapterWordCounts.size == book.chapters.size)
        check(book.chapterWordCounts.sum() > 0)
        println("PASS: EPUB read / TOC / search / restricted XHTML / page style")
    }
    check(ReadingPalettes.choices.size == 6)
    ReadingPalettes.choices.forEach { p -> check(ReadingPalettes.contrast(p) >= 7.0) { "Low contrast ${p.name}: ${ReadingPalettes.contrast(p)}" } }
    println("PASS: six reader themes / explicit EPUB ink / WCAG AAA-level contrast")
    check(PageLayout.spreadColumns(839, true) == 1)
    check(PageLayout.spreadColumns(840, true) == 2)
    check(PageLayout.spreadColumns(1200, false) == 1)
    check(PageLayout.clampPage(-1, 4) == 0)
    check(PageLayout.clampPage(99, 4) == 3)
    check(ReadingPosition.fraction(5, 11) == 0.5f)
    check(ReadingPosition.page(0.5f, 101) == 50)
    check(ReadingPosition.page(-3f, 101) == 0)
    check(ReadingPosition.page(Float.NaN, 10) == 0)
    check(ReadingPosition.page(1f, 11) == 10)
    check(ReadingPosition.bookProgress(2, 10, .5f) == .25f)
    check(ReadingPosition.bookProgress(2, 10, Float.NaN).isFinite())
    check(ReadingPosition.scrollFraction(200, 1200, 800) == 0.5f)
    check(ReadingPosition.scrollOffset(0.5f, 1200, 800) == 200)
    check(ReadingPosition.scrollOffset(1f, 1200, 800) == 400)
    check(ReadingPosition.scrollFraction(200, 100, 800) == 0f)
    check(ReadingPosition.scrollOffset(Float.NaN, 1200, 800) == 0)
    check(ReadingPresets.presets.size >= 4)
    check(ReadingPresets.find("Komfort na tablecie")!!.marginDp >= 30)
    check(ReadingPresets.presets.all { it.textWidthDp in 480..1000 && it.fontPercent in 80..180 && it.theme in 0..2 })
    check(PdfSpread.pages(0, 9, true) == Pair(null, 0))
    check(PdfSpread.pages(1, 9, true) == Pair(1, 2))
    check(PdfSpread.pages(4, 9, true) == Pair(3, 4))
    check(PdfSpread.pages(8, 9, true) == Pair(7, 8))
    check(PdfSpread.next(0, 9, true) == 1)
    check(PdfSpread.next(1, 9, true) == 3)
    check(PdfSpread.previous(3, 9, true) == 1)
    check(PdfSpread.previous(1, 9, true) == 0)
    check(PdfSpread.next(8, 9, true) == 7) // last logical spread is 7–8
    check(PdfSpread.next(0, 1, true) == 0)
    check(PdfSpread.pages(2, 9, false) == Pair(2, null))
    check(PdfSpread.start(7, 0, true) == 0)
    for (page in 0 until 41) {
        val percent = ReadingPosition.fraction(page, 41)
        check(ReadingPosition.page(percent, 41) == page)
        check(ReadingPosition.page(percent, 83) in 0 until 83)
    }
    check(ReadingTime.words("abc dwa trzy") == 3)
    check(ReadingTime.remainingMinutes(listOf(220, 440), 0, 0f) == 3)
    check(ReadingTime.remainingMinutes(listOf(220, 440), 1, 0.5f) == 1)
    check(ReadingTime.remainingMinutes(listOf(220), 0, Float.NaN) == 1)
    check(ReadingTime.remainingMinutes(emptyList(), 0, 0f) == 0)
    println("PASS: reading time / tablet layouts / stable reading locators / reflow")
    val text = "Wygodne czytanie na dużym tablecie. ".repeat(800)
    val utterances = SpeechChunks.fromText(text, 200)
    check(utterances.isNotEmpty() && utterances.all { it.length <= 200 })
    check(utterances.joinToString(" ") == text.trim())
    check(SafeSourceUrl.configuredDomain("https://example.org/") == "example.org")
    check(SafeSourceUrl.https("https://www.gutenberg.org/files/1/1.epub").host == "www.gutenberg.org")
    for (host in listOf("localhost", "192.168.0.1", "127.0.0.1", "my-server.local", "evil.test", "user@host.com", "host.com/path", "foo..bar.org")) {
        check(runCatching { SafeSourceUrl.configuredDomain(host) }.isFailure) { host }
    }
    check(runCatching { SafeSourceUrl.https("https://127.0.0.1/file.epub") }.isFailure)
    check(runCatching { SafeSourceUrl.https("http://example.org/file.epub") }.isFailure)
    check(runCatching { SafeSourceUrl.https("https://user:pass@example.org/") }.isFailure)
    println("PASS: catalog endpoint and redirect validation")
    data class Book(val title: String, val author: String, val format: String, val read: Long, val added: Long)
    val shelf = listOf(Book("Lalka", "Bolesław Prus", "epub", 15, 2),
        Book("Zamek", "Franz Kafka", "pdf", 0, 3),
        Book("Duma", "Jane Austen", "epub", 8, 1))
    fun select(query: String, category: String, sort: String) =
        LibraryShelf.arrange(shelf, query, category, sort, { it.title }, { it.author },
            { it.format }, { it.read }, { it.added })
    check(select("jaNe", "Wszystkie", "Ostatnio dodane").single().title == "Duma")
    check(select("", "EPUB", "Tytuł A–Z").map { it.title } == listOf("Duma", "Lalka"))
    check(select("", "Czytane", "Ostatnio czytane").map { it.title } == listOf("Lalka", "Duma"))
    check(select("", "PDF", "Ostatnio dodane").single().title == "Zamek")
    println("PASS: library shelf search / category filters / sort")
    println("PASS: TTS chunking ${utterances.size} utterances, no lost text")
}
