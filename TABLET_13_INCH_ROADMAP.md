# Librarium — tryb czytnika dla tabletu 13-calowego

## Urządzenie docelowe i główna zasada

Użytkownik korzysta z dużego tabletu o przekątnej około 13 cali. Rozmiar fizyczny sam w sobie nie definiuje układu: aplikacja ma reagować na **bieżącą szerokość okna w dp**, bo tablet może być obracany i używany w trybie podzielonego ekranu.

**Priorytet:** komfort wielogodzinnej lektury EPUB i PDF, a nie wizualne efekty. Podgląd webowy w `preview/tablet.html` to demonstracja interakcji, nie silnik odczytu EPUB.

## Wdrożone w źródłach Android v0.2 (do kompilacji/testów)

1. W oknie o szerokości >= 840 dp dolny pasek nawigacji przechodzi w boczny NavigationRail.
2. W czytniku EPUB treść jest wyśrodkowana i ma regulowaną **maksymalną szerokość bloku tekstu** (480–1000 dp). Ogranicza to męczące, zbyt długie wiersze na 13-calowym ekranie.
3. Regulacja interlinii (130–210%), marginesów poziomych oraz wybór fontu Georgia / serif / sans-serif.
4. Tryb skupienia chowa większość kontrolek, pozostawiając możliwość szybkiego ich przywrócenia.
5. Ustawienia typografii są zapisywane lokalnie.

UWAGA: EPUB w tej wersji nadal renderowany jest przez WebView z przewijaniem rozdziałów, a nie przez profesjonalny silnik paginacji; żadne dwie "prawdziwe strony" nie zostały wdrożone w APK. Zmiana typografii może przesunąć miejsce czytania, ponieważ aktualny model zapisuje piksel przewinięcia, nie stabilny EPUB CFI / Readium Locator. Kompilacja i uruchomienie na Androidzie nie były zweryfikowane.

## Priorytet 1 — właściwa paginacja EPUB na tablecie

- Docelowy silnik: Readium Kotlin Navigator; obsługa reflowable EPUB i fixed-layout z uwzględnieniem ich odmiennych możliwości.
- Poziomo przy odpowiedniej szerokości okna: 2 strony obok siebie, oddzielone subtelną linią grzbietu; pionowo: 1 strona.
- Opcjonalne wymuszenie 1 strony nawet w poziomie; tryb przewijania jako osobna opcja.
- Automatyczne przeliczanie układu przy zmianie orientacji, fontu, interlinii, marginesów i wejściu w split-screen.
- Zachowanie pozycji czytania za pomocą stabilnych lokalizatorów, zamiast scrollY.
- Konfigurowalne obszary dotyku, swipe oraz klawisze strzałek i głośności.
- Płynna, natychmiastowa zmiana stron, bez agresywnych animacji.

Dokumentacja Readium potwierdza możliwość obsługi dwóch kolumn przez `columnCount` w EPUB reflowable **tylko w trybie stronicowanym** (`scroll=false`). Dla treści fixed-layout obowiązują inne ustawienia `spread`.

## Priorytet 2 — długie czytanie

- Profile typografii: „Jak na papierze”, „Noc”, „Duży druk”, „Nauka / dokumenty”.
- Wysoka czytelność: świadome sterowanie szerokością linii, interlinią, odstępem między akapitami, justowaniem i dzieleniem wyrazów z poszanowaniem języka publikacji.
- Przypisy dolne w lekkim oknie, bez tracenia miejsca czytania.
- Słownik po dotknięciu słowa, wyszukiwanie, szybkie tłumaczenie zaznaczenia.
- Zapisywanie zakładek, podkreśleń i notatek ze stabilnymi lokalizatorami.
- Opcjonalne przedłużenie czasu wygaszania tylko podczas aktywnej lektury; nigdy trwałe wyłączanie blokady systemowej.
- Współpraca z systemowym filtrem światła niebieskiego i jasnością, z poszanowaniem ograniczeń Androida.
- Tryb „czytaj na głos” z regulacją tempa, pauzą i sterowaniem z ekranu blokady.

## Priorytet 3 — dokumenty PDF na 13 calach

- Fit to width, A4 na ekranie, przycinanie białych marginesów, zapamiętywanie skali dla danego pliku.
- Dwie strony PDF w poziomie, jeśli szerokość okna wystarczy; skanowane PDF zachowują pełną stronę.
- Wygodne przewijanie/powiększanie i nawigacja po miniaturkach.
- Adnotacje rysikiem, eksport zakreśleń; OCR wyłącznie dla skanów, gdzie jest potrzebne, jako osobny etap.
- Ostrożność z dużymi plikami — renderowanie tylko stron w pobliżu bieżącej pozycji i pamięć podręczna miniatur.

## Propozycje domyślnych ustawień na 13-calowym tablecie

| Opcja | Pionowo | Poziomo |
|---|---|---|
| Układ | 1 strona | 2 strony, jeśli okno >= 840 dp |
| Limit szerokości tekstu | 620–740 dp | dwie kolumny po ok. 420–520 dp |
| Font | Georgia lub font książki | Georgia lub font książki |
| Interlinia | 160–180% | 160–180% |
| Motyw | papier/sepia | papier/sepia |
| Sterowanie | strefy tapnięcia | strefy tapnięcia, klawiatura |

Proponowane szerokości są orientacyjne. Właściwa czytelność zależy od rozdzielczości, skali Androida, rzeczywistej szerokości okna, wielkości fontu i osobistych preferencji.

## Zasady testów

1. Emulator tabletu w orientacji pionowej i poziomej, rozdzielczość odzwierciedlająca realną szerokość w dp.
2. Realne pliki EPUB (mały i bardzo długi rozdział, przypisy, osadzone obrazy), PDF (A4 tekstowy, A4 skan, 100+ stron).
3. Zmiana orientacji i split-screen bez utraty miejsca czytania.
4. Tryb wysokiego kontrastu, większa czcionka systemowa i TalkBack.
5. Pomiar szybkości zmiany strony i zużycia RAM.
6. Build APK i rzeczywiste uruchomienie na urządzeniu — **jeszcze nie wykonane**.
