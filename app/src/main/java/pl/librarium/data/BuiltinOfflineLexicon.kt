package pl.librarium.data

import java.text.Normalizer
import java.util.Locale

/**
 * Curated offline bilingual (PL/EN) literary, editorial and arcade-RPG lexicon.
 * Available immediately without importing external TSV dictionaries.
 */
object BuiltinOfflineLexicon {

    private val PL_LOCALE = Locale.forLanguageTag("pl")

    private val lexiconEntries: Map<String, String> = linkedMapOf(
        // Polish literary, bookcraft, archaic & RPG terms
        "grimuar" to "(rzecz.) Księga zaklęć, wiedzy tajemnej lub średniowieczny traktat magiczny.",
        "pergamin" to "(rzecz.) Wyprawiona skóra zwierzęca służąca w dawnych wiekach jako materiał piśmienniczy.",
        "inkunabuł" to "(rzecz.) Najstarszy druk wykonany przed 1501 rokiem w okresie narodzin sztuki drukarskiej.",
        "palimpsest" to "(rzecz.) Rękopis spisany na użytym powtórnie pergaminie, z którego zeskrobano starszy tekst.",
        "errata" to "(rzecz.) Wykaz błędów dostrzeżonych po wydrukowaniu książki wraz z ich sprostowaniem.",
        "kolofon" to "(rzecz.) Nota na końcu dawnej księgi lub wydania zawierająca dane o autorze, drukarzu i dacie.",
        "ekslibris" to "(rzecz.) Znak własnościowy książki, zwykle w formie ozdobnej wklejki na wewnętrznej stronie okładki.",
        "prolog" to "(rzecz.) Wstępna część utworu literackiego wprowadzająca w tło wydarzeń lub problematykę.",
        "epilog" to "(rzecz.) Końcowa część dzieła podsumowująca losy bohaterów lub przesłanie utworu.",
        "metafikcja" to "(rzecz.) Technika literacka podkreślająca umowność i proces powstawania samej opowieści.",
        "prokrastynacja" to "(rzecz.) Nawykowe odkładanie zadań i decyzji na później mimo świadomości konsekwencji.",
        "melodia" to "(rzecz.) Spójny układ dźwięków tworzący rozpoznawalną linię muzyczną lub śpiewną frazę.",
        "serenada" to "(rzecz.) Wieczorny utwór muzyczny lub poetycki wykonywany pod oknem ukochanej osoby.",
        "alegoria" to "(rzecz.) Obraz lub opowieść o głębszym, ukrytym znaczeniu moralnym, filozoficznym lub historycznym.",
        "alchemia" to "(rzecz.) Dawna nauka i sztuka poszukiwania kamienia filozoficznego oraz przemiany materii.",
        "anachronizm" to "(rzecz.) Błąd chronologiczny polegający na umieszczeniu pojęcia lub przedmiotu w niewłaściwej epoce.",
        "antologia" to "(rzecz.) Wybór dzieł literackich różnych autorów zebranych według wspólnego tematu lub gatunku.",
        "apokryf" to "(rzecz.) Tekst o niepewnym autorstwie lub utwór stylizowany na dawne źródło historyczne.",
        "archaizm" to "(rzecz.) Wyraz, forma gramatyczna lub konstrukcja składniowa, która wyszła już ze współczesnego użycia.",
        "archiwum" to "(rzecz.) Miejsce gromadzenia i bezpiecznego przechowywania dokumentów, akt lub ksiąg.",
        "arkadia" to "(rzecz.) Mityczna kraina wiecznego spokoju, harmonii z naturą i szczęśliwości pasterskiej.",
        "ballada" to "(rzecz.) Epicko-liryczny utwór wierszowany o nastrojowej, często tajemniczej lub dramatycznej fabule.",
        "beletrystyka" to "(rzecz.) Literatura piękna o charakterze fabularnym — powieści, opowiadania i nowele.",
        "bestiariusz" to "(rzecz.) Średniowieczny lub fantastyczny zbiór opisów stworzeń rzeczywistych i mitycznych.",
        "bibliofil" to "(rzecz.) Miłośnik i znawca pięknych, rzadkich lub cennych książek.",
        "biblioteka" to "(rzecz.) Zbiór ksiąg i dokumentów uporządkowanych do czytania, studiów oraz wypożyczania.",
        "chronologia" to "(rzecz.) Następstwo wydarzeń w czasie lub nauka o ustalaniu dokładnych dat historycznych.",
        "dedykacja" to "(rzecz.) Krótki napis na początku książki poświęcający dzieło wybranej osobie lub idei.",
        "dystopia" to "(rzecz.) Wizja ponurego świata przyszłości, w którym wolność i godność jednostki są tłumione.",
        "elegia" to "(rzecz.) Utwór liryczny o refleksyjnym, melancholijnym lub żałobnym nastroju.",
        "eliksir" to "(rzecz.) Cudowny napój lub wyciąg ziołowy przywracający siły albo obdarzający niezwykłą mocą.",
        "epigramat" to "(rzecz.) Krótki, zwięzły i często dowcipny utwór poetycki zakończony wyrazistą puentą.",
        "epopeja" to "(rzecz.) Rozbudowany utwór epicki ukazujący dzieje narodu lub bohaterów na tle przełomowych wydarzeń.",
        "erudycja" to "(rzecz.) Rozległa, gruntowna wiedza z wielu dziedzin nauki i literatury.",
        "esej" to "(rzecz.) Szkic literacko-naukowy swobodnie łączący refleksję osobistą z analizą tematu.",
        "eufemizm" to "(rzecz.) Łagodniejsze lub oględniejsze określenie użyte zamiast słowa dosadnego bądź niemiłego.",
        "fabuła" to "(rzecz.) Układ zdarzeń połączonych łańcuchem przyczyn i skutków w dziele literackim.",
        "filigran" to "(rzecz.) Delikatny znak wodny w papierze albo misterny ornament jubilerski i drukarski.",
        "foliant" to "(rzecz.) Księga dużego formatu, dawniej składana z całych arkuszy papieru (in folio).",
        "glosa" to "(rzecz.) Krótki komentarz lub objaśnienie trudnego wyrazu dopisane na marginesie tekstu.",
        "heraldyka" to "(rzecz.) Nauka pomocnicza historii zajmująca się opisem, pochodzeniem i symboliką herbów.",
        "hiperbola" to "(rzecz.) Środek stylistyczny polegający na celowym wyolbrzymieniu cechy lub zjawiska.",
        "idylla" to "(rzecz.) Sielankowy utwór ukazujący spokojne życie na łonie natury lub stan błogiej harmonii.",
        "iluminacja" to "(rzecz.) Ręcznie malowane miniatury i ozdobne inicjały zdobiące średniowieczne rękopisy.",
        "incipit" to "(rzecz.) Pierwsze słowa utworu lub rozdziału służące w dawnych kodeksach za tytuł identyfikacyjny.",
        "inwokacja" to "(rzecz.) Uroczyste wezwanie na początku poematu skierowane do muzy, bóstwa lub ojczyzny.",
        "ironia" to "(rzecz.) Ukryta drwina polegająca na wyrażeniu sądu przeciwnego do dosłownego znaczenia słów.",
        "kaligrafia" to "(rzecz.) Sztuka starannego, estetycznego i ozdobnego pisma ręcznego.",
        "kanon" to "(rzecz.) Zbiór dzieł, zasad lub wzorców uznanych za klasyczne i fundamentalne dla kultury.",
        "katarzis" to "(rzecz.) Wewnętrzne oczyszczenie i ulga emocjonalna doznawana pod wpływem tragicznej sztuki.",
        "kodeks" to "(rzecz.) Dawna księga w formie zszytych kart w oprawie, następca papirusowych zwojów.",
        "kompendium" to "(rzecz.) Zwięzły zbiór najważniejszych wiadomości z określonej dziedziny wiedzy.",
        "kronika" to "(rzecz.) Zapis wydarzeń historycznych prowadzony w porządku chronologicznym rok po roku.",
        "księgozbiór" to "(rzecz.) Uporządkowana kolekcja książek należąca do osoby prywatnej lub instytucji.",
        "labirynt" to "(rzecz.) Zawiły układ krętych ścieżek lub korytarzy, z którego trudno znaleźć wyjście.",
        "leksykon" to "(rzecz.) Słownik lub encyklopedia o układzie alfabetycznym objaśniająca pojęcia danej dziedziny.",
        "manuskrypt" to "(rzecz.) Rękopis dzieła literackiego lub historycznego spisany odręcznie przed drukiem.",
        "marginalia" to "(rzecz.) Zapiski, glosy i rysunki umieszczane przez czytelników lub skrybów na marginesach stron.",
        "metafora" to "(rzecz.) Przenośnia nadająca słowom nowe, obrazowe znaczenie dzięki nieoczekiwanemu skojarzeniu.",
        "monografia" to "(rzecz.) Wytrawne opracowanie naukowe poświęcone jednemu wybranemu zagadnieniu lub twórcy.",
        "motto" to "(rzecz.) Cytat lub zwięzła sentencja umieszczona przed utworem, sygnalizująca jego myśl przewodnią.",
        "narracja" to "(rzecz.) Sposób prowadzenia opowieści oraz relacjonowania zdarzeń przez narratora.",
        "neologizm" to "(rzecz.) Nowo utworzony wyraz lub nowe znaczenie słowa wprowadzone do języka lub literatury.",
        "nokturn" to "(rzecz.) Nastrojowy utwór muzyczny, poetycki lub malarski inspirowany nocą i ciszą.",
        "nowela" to "(rzecz.) Krótki, zwarty utwór epicki o jednowątkowej fabule zmierzającej do wyrazistej puenty.",
        "odyseja" to "(rzecz.) Długa, pełna przygód i prób wędrówka ku celowi lub powrót do domu.",
        "oksymoron" to "(rzecz.) Zestawienie wyrazów o przeciwstawnym znaczeniu tworzące zaskakujący sens poetycki.",
        "oniryzm" to "(rzecz.) Konwencja literacka kształtująca świat przedstawiony na wzór logiki i symboliki snu.",
        "panegiryk" to "(rzecz.) Uroczysty utwór pochwalny sławiący wybitną postać, wydarzenie lub mecenasa.",
        "parabola" to "(rzecz.) Przypowieść o prostej fabule służąca przekazaniu uniwersalnej prawdy moralnej.",
        "paradoks" to "(rzecz.) Twierdzenie pozornie sprzeczne ze zdrowym rozsądkiem, lecz skrywające głębszą prawdę.",
        "pastisz" to "(rzecz.) Świadome naśladowanie stylu innego twórcy lub epoki bez złośliwej przesady parodii.",
        "patos" to "(rzecz.) Podniosły, uroczysty ton wypowiedzi odwołujący się do silnych uczuć i wielkich wartości.",
        "perypetia" to "(rzecz.) Nagły, nieoczekiwany zwrot akcji zmieniający położenie bohaterów utworu.",
        "poetyka" to "(rzecz.) Zespół reguł budowy dzieła literackiego lub nauka badająca środki artystyczne.",
        "polifonia" to "(rzecz.) Wielość równorzędnych głosów, racji i punktów widzenia w powieści lub muzyce.",
        "przypis" to "(rzecz.) Objaśnienie, odsyłacz źródłowy lub komentarz dodany przez autora bądź redaktora poza tekstem głównym.",
        "rapsodia" to "(rzecz.) Heroiczna pieśń epicka lub swobodna, ekspresyjna forma muzyczno-poetycka.",
        "raptularz" to "(rzecz.) Staropolski notatnik podręczny służący do zapisywania spostrzeżeń, wierszy i cytatów.",
        "relikwiarz" to "(rzecz.) Ozdobna szkatuła lub naczynie przeznaczone do przechowywania cennych relikwii i pamiątek.",
        "retoryka" to "(rzecz.) Sztuka pięknego, jasnego i przekonującego przemawiania oraz konstruowania argumentów.",
        "rubryka" to "(rzecz.) Dawniej czerwony tytuł lub nagłówek w rękopisie; dziś wydzielona kolumna bądź dział.",
        "runa" to "(rzecz.) Znak dawnego alfabetu germańskiego lub tajemny symbol o znaczeniu magicznym.",
        "saga" to "(rzecz.) Dawna opowieść skandynawska lub wielotomowa powieść o dziejach rodu na przestrzeni pokoleń.",
        "satyra" to "(rzecz.) Utwór ośmieszający i piętnujący wady ludzkie, obyczaje lub stosunki społeczne.",
        "sentencja" to "(rzecz.) Zwięzłe, celne zdanie wyrażające ogólną mądrość życiową lub zasadę moralną.",
        "skryptorium" to "(rzecz.) Klasztorna lub dworska pracownia, w której kopistki i skrybowie przepisywali księgi.",
        "sonet" to "(rzecz.) Kunsztowny utwór liryczny złożony z czternastu wersów ułożonych w dwa czterowiersze i dwie tercyny.",
        "strofa" to "(rzecz.) Zwrotka — powtarzający się w wierszu zespół wersów o ustalonej liczbie i układzie rymów.",
        "sylwa" to "(rzecz.) Rękopiśmienna księga domowa łącząca mowy, wiersze, kroniki, listy i przepisy.",
        "traktat" to "(rzecz.) Rozbudowana rozprawa naukowa, filozoficzna lub teologiczna omawiająca ważne zagadnienie.",
        "utopia" to "(rzecz.) Wizja idealnego, sprawiedliwego społeczeństwa lub nieosiągalna mrzonka doskonałości.",
        "wolumin" to "(rzecz.) Pojedynczy oprawiony tom większego dzieła lub odrębna księga w zbiorze.",
        "zwój" to "(rzecz.) Długa wstęga papirusu lub pergaminu nawinięta na drążek, pierwotna forma książki.",

        // English literary, reading & RPG terms (concise Polish definitions)
        "epiphany" to "(rzecz.) Epifania — nagłe olśnienie i głębokie zrozumienie ukrytego sensu chwili.",
        "serendipity" to "(rzecz.) Szczęśliwy zbieg okoliczności przynoszący niespodziewane, cenne odkrycie.",
        "melancholy" to "(rzecz.) Melancholia — cichy, refleksyjny smutek i zaduma nad przemijaniem.",
        "ephemeral" to "(przym.) Ulotny, efemeryczny, krótkotrwały i przemijający jak mgnienie.",
        "labyrinth" to "(rzecz.) Labirynt — zawiła sieć przejść lub symbol skomplikowanego problemu.",
        "archive" to "(rzecz.) Archiwum — zbiór historycznych dokumentów, zapisów i pamiątek piśmienniczych.",
        "chronicle" to "(rzecz.) Kronika — rzeczowy zapis wydarzeń prowadzony w porządku dziejowym.",
        "solstice" to "(rzecz.) Przesilenie (letnie lub zimowe) — moment najdłuższego albo najkrótszego dnia w roku.",
        "parchment" to "(rzecz.) Pergamin — starannie wyprawiona skóra używana do spisywania dawnych ksiąg.",
        "grimoire" to "(rzecz.) Grimuar — dawny podręcznik magii, zaklęć, symboli i alchemicznej wiedzy.",
        "scribe" to "(rzecz.) Skryba, kopista — uczony przepisujący i zdobiący rękopisy przed erą druku.",
        "manuscript" to "(rzecz.) Manuskrypt — oryginalny rękopis dzieła spisany ręką autora lub kopisty.",
        "lexicon" to "(rzecz.) Leksykon — słownik pojęć, wyrazów oraz zasób słownictwa danej dziedziny.",
        "alchemy" to "(rzecz.) Alchemia — starożytna i średniowieczna sztuka przemiany pierwiastków i ducha.",
        "constellation" to "(rzecz.) Konstelacja, gwiazdozbiór — rozpoznawalny układ gwiazd na nocnym niebie.",
        "odyssey" to "(rzecz.) Odyseja — długa, pełna przygód i wyzwań podróż duchowa lub geograficzna.",
        "allegory" to "(rzecz.) Alegoria — opowieść lub symbol niosący ukryte znaczenie moralne albo filozoficzne.",
        "anthology" to "(rzecz.) Antologia — starannie dobrany zbiór wierszy, opowiadań lub fragmentów różnych autorów.",
        "apocrypha" to "(rzecz.) Apokryfy — pisma o niepewnym pochodzeniu pozostające poza głównym kanonem.",
        "arcane" to "(przym.) Tajemny, ezoteryczny, zrozumiały wyłącznie dla nielicznych wtajemniczonych.",
        "artifact" to "(rzecz.) Artefakt — dawny przedmiot wykonany ludzką ręką lub obiekt o szczególnej mocy.",
        "catharsis" to "(rzecz.) Katharsis — głębokie oczyszczenie emocjonalne wywołane sztuką i przeżyciem losów bohatera.",
        "chiaroscuro" to "(rzecz.) Światłocień — wyrazisty kontrast między jasnością a głębokim cieniem.",
        "codex" to "(rzecz.) Kodeks — zszyta księga z kartek pergaminu lub papieru, poprzedniczka dzisiejszej książki.",
        "colophon" to "(rzecz.) Kolofon — końcowa nota wydawnicza podająca miejsce, czas i warsztat druku.",
        "compendium" to "(rzecz.) Kompendium — zwięzłe, uporządkowane podsumowanie wiedzy z określonej dziedziny.",
        "dusk" to "(rzecz.) Zmierzch — pora między zachodem słońca a zapadnięciem pełnej nocy.",
        "eloquence" to "(rzecz.) Elokwencja, krasomówstwo — dar płynnego, barwnego i przekonującego wysławiania się.",
        "enigma" to "(rzecz.) Zagadka, tajemnica — zjawisko lub osoba trudna do przeniknięcia i wyjaśnienia.",
        "epilogue" to "(rzecz.) Epilog — końcowy rozdział zamykający fabułę i dopowiadający dalsze losy postaci.",
        "erratum" to "(rzecz.) Sprostowanie błędu drukarskiego lub redakcyjnego wykrytego po publikacji.",
        "ethos" to "(rzecz.) Etos — zespół wartości moralnych, ideałów i obyczajów kształtujących wspólnotę.",
        "fable" to "(rzecz.) Bajka lub przypowieść — krótka opowieść o charakterze dydaktycznym, często z morałem.",
        "folio" to "(rzecz.) Foliał, wielkoformatowy arkusz lub karta dawnej księgi złożona na pół.",
        "folklore" to "(rzecz.) Folklor — tradycyjna twórczość ludowa przekazywana w pieśniach, baśniach i wierzeniach.",
        "foreshadowing" to "(rzecz.) Zapowiedź fabularna — subtelny sygnał w tekście zwiastujący przyszłe zdarzenia.",
        "glossary" to "(rzecz.) Słowniczek, glosariusz — wykaz trudniejszych terminów wraz z objaśnieniami na końcu tomu.",
        "guild" to "(rzecz.) Gildia, cech — stowarzyszenie rzemieślników, uczonych lub poszukiwaczy przygód.",
        "horizon" to "(rzecz.) Horyzont — widnokrąg lub zakres wiedzy, doświadczeń i wyobraźni człowieka.",
        "hubris" to "(rzecz.) Hybris — pycha i zaślepienie bohatera prowadzące do nieuchronnego upadku.",
        "inkwell" to "(rzecz.) Kałamarz — naczynie na atrament ustawiane na biurku pisarza lub skryby.",
        "lantern" to "(rzecz.) Latarnia — osłonięte źródło światła rozjaśniające nocną lekturę i drogę.",
        "lore" to "(rzecz.) Wiedza o świecie, podania, legendy i tradycja przekazywana z pokolenia na pokolenie.",
        "memoir" to "(rzecz.) Pamiętnik, wspomnienia — osobista relacja z przeżytych wydarzeń i spotkań.",
        "motif" to "(rzecz.) Motyw — powracający obraz, temat lub element konstrukcyjny w dziele sztuki.",
        "nemesis" to "(rzecz.) Nemezis — nieubłagany los, sprawiedliwa odpłata lub najgroźniejszy przeciwnik.",
        "nostalgia" to "(rzecz.) Nostalgia — tkliwa tęsknota za przeszłością, minionym czasem lub utraconym miejscem.",
        "opus" to "(rzecz.) Dzieło, utwór numerowany w dorobku artysty lub jego najważniejsza praca życia.",
        "parable" to "(rzecz.) Przypowieść — krótka historia obrazowo przekazująca naukę etyczną lub filozoficzną.",
        "preface" to "(rzecz.) Przedmowa — słowo wstępne autora lub wydawcy poprzedzające właściwy tekst książki.",
        "prologue" to "(rzecz.) Prolog — scena albo rozdział otwierający utwór i wprowadzający w jego klimat.",
        "quill" to "(rzecz.) Gęsie pióro — tradycyjne narzędzie do kaligrafii i pisania atramentem.",
        "relic" to "(rzecz.) Relikt, pamiątka — cenny przedmiot przetrwały z minionej epoki.",
        "resilience" to "(rzecz.) Odporność psychiczna — zdolność podnoszenia się i zachowania spokoju w trudnościach.",
        "sanctuary" to "(rzecz.) Sanktuarium, azyl — ciche i bezpieczne schronienie sprzyjające skupieniu oraz lekturze.",
        "soliloquy" to "(rzecz.) Monolog wewnętrzny lub sceniczny wypowiadany przez bohatera na osobności.",
        "stanza" to "(rzecz.) Strofa, zwrotka — wyodrębniona grupa wersów tworząca jednostkę rytmiczną wiersza.",
        "synopsis" to "(rzecz.) Streszczenie, konspekt — zwięzły przegląd głównych wątków książki lub dramatu.",
        "tome" to "(rzecz.) Tomisko — okazała, gruba i poważna księga naukowa lub dawna.",
        "treatise" to "(rzecz.) Traktat — systematyczna, pogłębiona rozprawa poświęcona wybranemu zagadnieniu.",
        "twilight" to "(rzecz.) Półmrok, brzask lub zmierzch — pora łagodnego, rozproszonego światła.",
        "verisimilitude" to "(rzecz.) Prawdopodobieństwo literackie — wrażenie realizmu i spójności świata przedstawionego.",
        "vignette" to "(rzecz.) Winieta — drobny ornament graficzny albo krótki, nastrojowy szkic literacki.",
        "wanderlust" to "(rzecz.) Zew wędrówki — silne pragnienie poznawania świata i dalekich podróży.",
        "zeitgeist" to "(rzecz.) Duch czasu — dominujące nastroje, idee i wrażliwość charakterystyczne dla danej epoki.",
        "zenith" to "(rzecz.) Zenit — najwyższy punkt na niebie lub szczytowy moment rozwoju i chwały."
    )

    private val diacriticIndex: Map<String, String> by lazy {
        buildMap(lexiconEntries.size) {
            for ((key, value) in lexiconEntries) {
                val folded = foldDiacritics(key)
                if (!containsKey(folded)) put(folded, value)
            }
        }
    }

    private val ENGLISH_SUFFIXES = listOf("ies", "ves", "es", "s", "ed", "ing", "ly")
    private val POLISH_SUFFIXES = listOf(
        "ami", "ach", "owie", "owi", "ego", "emu", "ymi", "ich", "ów", "om", "em", "ie", "ze",
        "ą", "ę", "u", "y", "i", "a", "e"
    )
    private val KNOWN_INFLECTION_ENDINGS = setOf(
        "a", "e", "i", "y", "u", "o", "s", "es", "ed", "ą", "ę", "em", "om", "ow", "ów",
        "owi", "ie", "ze", "ce", "dze", "ach", "ami", "ego", "emu", "ym", "ymi", "ich", "im"
    )

    val size: Int
        get() = lexiconEntries.size

    fun allTerms(): Set<String> = lexiconEntries.keys

    fun lookup(term: String): String? {
        val normalized = normalizeTerm(term) ?: return null
        lexiconEntries[normalized]?.let { return it }

        val folded = foldDiacritics(normalized)
        diacriticIndex[folded]?.let { return it }

        for (stem in inflectionCandidates(normalized)) {
            lexiconEntries[stem]?.let { return it }
            diacriticIndex[foldDiacritics(stem)]?.let { return it }
        }

        return prefixInflectionMatch(folded)
    }

    private fun normalizeTerm(raw: String): String? {
        val clean = raw.trim()
            .trim { !it.isLetterOrDigit() }
            .lowercase(PL_LOCALE)
        if (clean.isEmpty() || clean.length > 120) return null
        return clean
    }

    private fun foldDiacritics(text: String): String {
        val preMapped = buildString(text.length) {
            for (ch in text) {
                append(
                    when (ch) {
                        'ą' -> 'a'
                        'ć' -> 'c'
                        'ę' -> 'e'
                        'ł' -> 'l'
                        'ń' -> 'n'
                        'ó' -> 'o'
                        'ś' -> 's'
                        'ź', 'ż' -> 'z'
                        'Ą' -> 'A'
                        'Ć' -> 'C'
                        'Ę' -> 'E'
                        'Ł' -> 'L'
                        'Ń' -> 'N'
                        'Ó' -> 'O'
                        'Ś' -> 'S'
                        'Ź', 'Ż' -> 'Z'
                        else -> ch
                    }
                )
            }
        }
        val decomposed = Normalizer.normalize(preMapped, Normalizer.Form.NFD)
        return buildString(decomposed.length) {
            for (ch in decomposed) {
                if (Character.getType(ch) != Character.NON_SPACING_MARK.toInt()) {
                    append(ch)
                }
            }
        }
    }

    private fun inflectionCandidates(word: String): List<String> = buildList {
        for (suffix in ENGLISH_SUFFIXES) {
            if (word.endsWith(suffix) && word.length - suffix.length >= 4) {
                val base = word.dropLast(suffix.length)
                when (suffix) {
                    "ies" -> add("${base}y")
                    "ves" -> {
                        add("${base}f")
                        add("${base}fe")
                    }
                    "ed", "ing" -> {
                        add(base)
                        add("${base}e")
                    }
                    else -> add(base)
                }
            }
        }
        for (suffix in POLISH_SUFFIXES) {
            if (word.endsWith(suffix) && word.length - suffix.length >= 4) {
                val base = word.dropLast(suffix.length)
                add(base)
                add("${base}a")
                add("${base}e")
                if (base.endsWith("c") || base.endsWith("dz")) {
                    add("${base.dropLast(1)}ka")
                }
            }
        }
    }

    private fun prefixInflectionMatch(foldedWord: String): String? {
        if (foldedWord.length < 5) return null
        var bestKey: String? = null
        var bestScore = -1
        for ((foldedKey, _) in diacriticIndex) {
            if (foldedKey.length < 4) continue
            val common = commonPrefixLength(foldedWord, foldedKey)
            val minCommon = maxOf(4, foldedKey.length - 2)
            if (common < minCommon) continue
            val wordTail = foldedWord.substring(common)
            val keyTail = foldedKey.substring(common)
            if (keyTail.length <= 2 && wordTail.length <= 4 &&
                (wordTail.isEmpty() || wordTail in KNOWN_INFLECTION_ENDINGS)
            ) {
                val score = common * 10 - keyTail.length - wordTail.length
                if (score > bestScore) {
                    bestScore = score
                    bestKey = foldedKey
                }
            }
        }
        return bestKey?.let { diacriticIndex[it] }
    }

    private fun commonPrefixLength(a: String, b: String): Int {
        val limit = minOf(a.length, b.length)
        var i = 0
        while (i < limit && a[i] == b[i]) i++
        return i
    }
}
