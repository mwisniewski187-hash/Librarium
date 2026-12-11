package pl.librarium.reader

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReadingFocusToolsTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before
    fun clearPrefs() {
        context.getSharedPreferences("reader_settings", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun bionicOffReturnsExactInputWithoutStyleOrTags() {
        val html = "<html><head><title>Test</title></head><body><p>Zażółć gęślą jaźń.</p></body></html>"
        assertEquals(html, BionicHtmlProcessor.apply(html, BionicStrength.OFF))
    }

    @Test
    fun polishDiacriticsArePreservedAndBoldedCleanly() {
        val html = "<p>żółć książka źdźbło ĄĆĘŁŃÓŚŹŻ</p>"
        val light = BionicHtmlProcessor.apply(html, BionicStrength.LIGHT)
        val medium = BionicHtmlProcessor.apply(html, BionicStrength.MEDIUM)
        val strong = BionicHtmlProcessor.apply(html, BionicStrength.STRONG)

        assertTrue(light.contains("<b class=\"lib-bionic\">ż</b>ółć"))
        assertTrue(light.contains("<b class=\"lib-bionic\">ks</b>iążka"))
        assertTrue(light.contains("<b class=\"lib-bionic\">źd</b>źbło"))

        assertTrue(medium.contains("<b class=\"lib-bionic\">żó</b>łć"))
        assertTrue(medium.contains("<b class=\"lib-bionic\">ksi</b>ążka"))
        assertTrue(medium.contains("<b class=\"lib-bionic\">źdź</b>bło"))

        assertTrue(strong.contains("<b class=\"lib-bionic\">ksią</b>żka"))
        assertTrue(strong.contains("<b class=\"lib-bionic\">ĄĆĘŁŃ</b>ÓŚŹŻ"))
    }

    @Test
    fun skipsHeadScriptStyleCodePreAndSvgBlocks() {
        val html = """
            <html>
              <head>
                <title>Książka w nagłówku</title>
              </head>
              <body>
                <script>if (alpha < beta && gamma > delta) { var word = "biblioteka"; }</script>
                <style>.sample-word { color: red; }</style>
                <pre><code>val zmienna = "książka"</code></pre>
                <code>funkcja(parametr)</code>
                <svg viewBox="0 0 10 10"><text>wykres</text></svg>
                <!-- komentarz z wyrazami -->
                <p>biblioteka</p>
              </body>
            </html>
        """.trimIndent()

        val result = BionicHtmlProcessor.apply(html, BionicStrength.MEDIUM)

        assertTrue(result.contains("<title>Książka w nagłówku</title>"))
        assertTrue(result.contains("if (alpha < beta && gamma > delta) { var word = \"biblioteka\"; }"))
        assertTrue(result.contains(".sample-word { color: red; }"))
        assertTrue(result.contains("<code>val zmienna = \"książka\"</code>"))
        assertTrue(result.contains("<code>funkcja(parametr)</code>"))
        assertTrue(result.contains("<svg viewBox=\"0 0 10 10\"><text>wykres</text></svg>"))
        assertTrue(result.contains("<!-- komentarz z wyrazami -->"))
        assertTrue(result.contains("<p><b class=\"lib-bionic\">bibli</b>oteka</p>"))
    }

    @Test
    fun preservesHtmlAttributesAndQuotesContainingAngleBrackets() {
        val html = "<p class=\"foo bar\" data-book=\"książka żółć\" title=\"a > b\">tekst</p>"
        val result = BionicHtmlProcessor.apply(html, BionicStrength.MEDIUM)

        assertTrue(result.contains("<p class=\"foo bar\" data-book=\"książka żółć\" title=\"a > b\">"))
        assertTrue(result.contains("<b class=\"lib-bionic\">te</b>kst</p>"))
    }

    @Test
    fun preservesHtmlEntitiesWithoutSplittingIntoWords() {
        val html = "<p>słowo&nbsp;drugie &mdash;powiedział A&amp;B &#123;test&#125; &#x1F600;</p>"
        val result = BionicHtmlProcessor.apply(html, BionicStrength.MEDIUM)

        assertTrue(result.contains("&nbsp;"))
        assertTrue(result.contains("&mdash;"))
        assertTrue(result.contains("&amp;"))
        assertTrue(result.contains("&#123;"))
        assertTrue(result.contains("&#125;"))
        assertTrue(result.contains("&#x1F600;"))
        assertFalse(result.contains("nb</b>"))
        assertFalse(result.contains("mdash</b>"))
        assertFalse(result.contains("amp</b>"))
        assertTrue(result.contains("<b class=\"lib-bionic\">sł</b>owo&nbsp;<b class=\"lib-bionic\">dru</b>gie"))
        assertTrue(result.contains("&mdash;<b class=\"lib-bionic\">powie</b>dział"))
    }

    @Test
    fun distinguishesLightMediumAndStrongLevels() {
        val html = "<p>w biblioteka czytelnictwo i książka</p>"
        val light = BionicHtmlProcessor.apply(html, BionicStrength.LIGHT)
        val medium = BionicHtmlProcessor.apply(html, BionicStrength.MEDIUM)
        val strong = BionicHtmlProcessor.apply(html, BionicStrength.STRONG)

        // 1-letter words are omitted on LIGHT, bolded on MEDIUM and STRONG
        assertTrue(light.contains("<p>w "))
        assertFalse(light.contains("<b class=\"lib-bionic\">w</b>"))
        assertTrue(medium.contains("<p><b class=\"lib-bionic\">w</b> "))
        assertTrue(strong.contains("<p><b class=\"lib-bionic\">w</b> "))

        fun totalBoldedLetters(output: String): Int {
            val regex = Regex("<b class=\"lib-bionic\">(.*?)</b>")
            return regex.findAll(output).sumOf { it.groupValues[1].length }
        }

        val lightBold = totalBoldedLetters(light)
        val mediumBold = totalBoldedLetters(medium)
        val strongBold = totalBoldedLetters(strong)

        assertTrue("Expected LIGHT ($lightBold) < MEDIUM ($mediumBold)", lightBold < mediumBold)
        assertTrue("Expected MEDIUM ($mediumBold) < STRONG ($strongBold)", mediumBold < strongBold)
    }

    @Test
    fun injectsStyleIntoHeadOrPrependsWithoutDuplicates() {
        val withHead = "<html><head><meta charset=\"utf-8\"></head><body><p>Ala</p></body></html>"
        val styledWithHead = BionicHtmlProcessor.apply(withHead, BionicStrength.LIGHT)
        assertTrue(
            styledWithHead.contains(
                "<style id=\"librarium-bionic-style\">.lib-bionic{font-weight:700 !important;}</style></head>"
            )
        )

        val withoutHead = "<p>Ala</p>"
        val styledWithoutHead = BionicHtmlProcessor.apply(withoutHead, BionicStrength.LIGHT)
        assertTrue(
            styledWithoutHead.startsWith(
                "<style id=\"librarium-bionic-style\">.lib-bionic{font-weight:700 !important;}</style>"
            )
        )

        val reapplied = BionicHtmlProcessor.apply(styledWithHead, BionicStrength.LIGHT)
        val styleCount = Regex("librarium-bionic-style").findAll(reapplied).count()
        assertEquals(1, styleCount)
    }

    @Test
    fun readingFocusPrefsDefaultsRoundTripAndClamping() {
        val defaults = ReadingFocusPrefs.load(context)
        assertEquals(BionicStrength.OFF, defaults.bionicStrength)
        assertFalse(defaults.rulerEnabled)
        assertEquals(0.44f, defaults.rulerPositionFraction, 0.0001f)
        assertEquals(76, defaults.rulerBandHeightDp)
        assertEquals(0.45f, defaults.rulerDimAlpha, 0.0001f)

        val valid = ReadingFocusConfig(
            bionicStrength = BionicStrength.STRONG,
            rulerEnabled = true,
            rulerPositionFraction = 0.62f,
            rulerBandHeightDp = 96,
            rulerDimAlpha = 0.60f
        )
        ReadingFocusPrefs.save(context, valid)
        val loadedValid = ReadingFocusPrefs.load(context)
        assertEquals(valid, loadedValid)

        // Clamp lower bounds
        ReadingFocusPrefs.save(
            context,
            ReadingFocusConfig(
                bionicStrength = BionicStrength.LIGHT,
                rulerEnabled = true,
                rulerPositionFraction = -0.5f,
                rulerBandHeightDp = 10,
                rulerDimAlpha = 0.01f
            )
        )
        val clampedLow = ReadingFocusPrefs.load(context)
        assertEquals(BionicStrength.LIGHT, clampedLow.bionicStrength)
        assertEquals(0.12f, clampedLow.rulerPositionFraction, 0.0001f)
        assertEquals(48, clampedLow.rulerBandHeightDp)
        assertEquals(0.25f, clampedLow.rulerDimAlpha, 0.0001f)

        // Clamp upper bounds
        ReadingFocusPrefs.save(
            context,
            ReadingFocusConfig(
                bionicStrength = BionicStrength.MEDIUM,
                rulerEnabled = false,
                rulerPositionFraction = 1.5f,
                rulerBandHeightDp = 400,
                rulerDimAlpha = 0.99f
            )
        )
        val clampedHigh = ReadingFocusPrefs.load(context)
        assertEquals(BionicStrength.MEDIUM, clampedHigh.bionicStrength)
        assertFalse(clampedHigh.rulerEnabled)
        assertEquals(0.88f, clampedHigh.rulerPositionFraction, 0.0001f)
        assertEquals(140, clampedHigh.rulerBandHeightDp)
        assertEquals(0.75f, clampedHigh.rulerDimAlpha, 0.0001f)

        // Non-finite floats fall back safely to defaults
        ReadingFocusPrefs.save(
            context,
            ReadingFocusConfig(
                rulerPositionFraction = Float.NaN,
                rulerDimAlpha = Float.POSITIVE_INFINITY
            )
        )
        val sanitized = ReadingFocusPrefs.load(context)
        assertEquals(0.44f, sanitized.rulerPositionFraction, 0.0001f)
        assertEquals(0.45f, sanitized.rulerDimAlpha, 0.0001f)

        assertEquals(BionicStrength.OFF, BionicStrength.fromLevel(-1))
        assertEquals(BionicStrength.LIGHT, BionicStrength.fromLevel(1))
        assertEquals(BionicStrength.MEDIUM, BionicStrength.fromLevel(2))
        assertEquals(BionicStrength.STRONG, BionicStrength.fromLevel(3))
        assertEquals(BionicStrength.OFF, BionicStrength.fromLevel(99))
    }
}
