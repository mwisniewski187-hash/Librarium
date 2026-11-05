# Librarium 2.0 — MASTER ROADMAP (0.14–0.20)

**Stan:** plan do wykonania, nie lista funkcji już działających. **Punkt startowy:** 0.13.0-library-plus (main, listopad 2026).
**Urządzenie priorytetowe:** tablet Android około 13 cali, poziomo; obowiązkowa adaptacja do telefonu, pionu i split-screen.

## Cel produktu

Offline-first czytnik EPUB2/3 i PDF klasy Moon+ Reader: prawdziwa rozkładówka na dużym tablecie, typografia premium, stabilna pozycja po zmianie układu, adnotacje, przypisy, wyszukiwanie, notatki, TTS, własne półki, bezpieczne kopie danych i opcjonalne źródła online. Funkcję uznajemy za gotową tylko wtedy, gdy działa w natywnym APK, zapisuje dane i ma testy; podgląd HTML nie zastępuje aplikacji.

### Obecny stan 0.13 (zweryfikowany w źródłach)

- Kotlin 2.2.21 / Compose / Material3 Adaptive; compileSdk 35, minSdk 26; SQLite v5, WorkManager; kolekcje, statusy czytania i eksport notatek.
- Własny silnik EPUB oparty na WebView: rozkładówki, spis treści, wyszukiwanie, motywy, TTS i notatki. Pozycja jest częściowo przybliżonym ułamkiem rozdziału, nie stabilnym CFI.
- PdfRenderer: jedno/dwustronicowy PDF i ręczne przycinanie; brak potwierdzonego pełnego tekstowego wyszukiwania i automatycznego cropu.
- Coil, ColorPicker i sześć wzorców Roborazzi. APK/JVM przeszły CI; test fizycznego 13-calowego tabletu nadal należy wykonać.
- Eksperymentalny adapter Z-Library z konfigurowaną domeną; niezweryfikowana produkcyjna kompatybilność.
- AndroidManifest ma wyłączony automatyczny backup aplikacji, brak pełnego eksportu/restore książek z bazą i podpisanego kanału wydawniczego.
- Niektóre README/STATUS.md opisują historyczne wersje; w 0.14 zostaną uporządkowane.

## Reguły prowadzenia dużych aktualizacji

Każda fala = spójne duże wydanie, zwykle 2–4 PR (architektura, funkcje, UI/testy), a następnie jeden instalacyjny APK. Wdrożenie tylko z osobnej gałęzi do main po spełnieniu bramek:

1. Zbudowany debug APK z finalnego SHA; testy JVM i migracji zaliczone.
2. Wszystkie istniejące natywne wzorce Roborazzi zaliczone; nowe ekrany otrzymują testy. Świadome zmiany wzorców wymagają osobnej akceptacji — bez cichego nadpisywania.
3. Testy nieprawidłowych EPUB/PDF, brak sieci, restart, mało miejsca, orientacja i 13-calowy ekran; bez utraty książek, notatek i postępów.
4. Oddzielne statusy: kod ukończony / CI zaliczone / sprawdzone na prawdziwym tablecie. Nie deklarujemy nieprzeprowadzonych testów.
5. Dla większej aktualizacji Android SDK/Gradle/Readium najpierw osobny eksperyment i możliwość cofnięcia zmiany.
6. Po każdym merge sprawdzić build na main i wydać APK z instrukcją, ograniczeniami i changelogiem.
7. Nie rozpoczynać następnej fali przed zamknięciem jakościowych blokerów bieżącej. Bez automatycznego działania w tle między sesjami.

---

## FALA 1 — v0.14: Foundation & Data Safety [P0]

**Cel:** ochronić dorobek czytelnika przed głęboką zmianą silnika.

Zakres:
- Rozdzielić duży MainActivity/ReaderScreen na nawigację, stan czytnika, repozytoria oraz interfejs renderera, bez przepisywania wszystkiego na raz.
- Wprowadzić stabilny model lokalizacji w książce z adapterem dla starszego chapter+fraction.
- Ręczny pełny eksport biblioteki do ZIP przez Android Storage Access Framework: pliki EPUB/PDF, baza/metadane, półki, zakładki, notatki, statystyki, profile i motywy.
- Import/restore: manifest z wersją, SHA-256, walidacja długości i archiwum, ochrona przed path traversal/ZIP bomb, staging, merge/replace po świadomym wyborze, rollback przy błędzie.
- Ekran „Kopie zapasowe” (eksport, import, zakres danych, miejsce zapisu). Bez obowiązkowej chmury i bez cichej wysyłki danych.
- Zaktualizowane README, STATUS i pojedyncza instrukcja budowania/testowania.

**Warunki odbioru:** round-trip minimum 20 książek z kolekcjami, notatkami i motywami; zgodna liczba rekordów i sumy kontrolne; uszkodzony ZIP nie niszczy istniejących danych; działająca migracja v0.13; CI zielone.
**Rezultat:** APK 0.14 + specyfikacja formatu backupu i testy odtwarzania.

## FALA 2 — v0.15: EPUB Engine 2.0 [P0/P1]

**Decyzja na wejściu:** porównać [Readium Kotlin Toolkit](https://readium.org/kotlin-toolkit/latest/) z obecnym WebView na tych samych EPUB2/EPUB3. Sprawdzić wersję biblioteki, Gradle/Kotlin/SDK i funkcje (CFI, reflow, przypisy, obrazy, EPUB3, lokalizacje, wydajność). Istnienie Readium 3.4.0 nie oznacza automatycznie kompatybilności z obecnym compileSdk 35. Sporządzić ADR i wybrać: częściowa integracja lub utwardzenie własnego silnika. Nie wdrażać wielkiego przepisywania bez parytetu.

Zakres:
- Stabilne lokalizacje EPUB CFI lub równoważne kotwice; migracja starszych zapisów i fallback.
- Prawdziwa rozkładówka na tablecie 13 cali w poziomie, jedna strona w pionie, poprawna zmiana okna/split-screen bez zgubienia akapitu.
- Rozmiar i krój pisma (w tym własne fonty), szerokość tekstu, marginesy, interlinia, odstępy akapitów, justowanie, dzielenie wyrazów gdy wspierane.
- Gesty/tap-zones, klawiatura, zmiana stron, opcjonalny slide/flip i ustawienie ograniczenia animacji; obrazy i tabele EPUB3.
- Nienachalny HUD: postęp, tytuł rozdziału, szacowany czas pozostały, szybkie Aa.
- Preload sąsiedniej strony/rozdziału, bez niepotrzebnego resetowania WebView.

**Odbiór:** 20 reprezentatywnych EPUB; po reflow, zmianie orientacji, rozmiaru fontu i restarcie powrót do tego samego fragmentu, bez ucięć i białego tekstu na białym tle. Pomiar klatek i pamięci na referencyjnym tablecie.
**Rezultat:** APK 0.15 + porównanie silników, zestaw książek testowych.

## FALA 3 — v0.16: Research Desk / Annotations [P1]

Zakres:
- Stabilne zaznaczenia kilku kolorów, cytaty, komentarze, edycja/usuwanie/cofanie; kotwice odporne na reflow.
- Przypisy między plikami XHTML i rozdziałami w bocznym panelu, przycisk powrotu do tekstu.
- Pełnoksiążkowe wyszukiwanie: fragmenty wyników, precyzyjny skok, następny/poprzedni wynik i indeksowanie przyjazne pamięci.
- Panel notatek na marginesie, filtry po rozdziale i kolorze, dziennik biblioteki.
- Eksport i import notatek/zaznaczeń w Markdown i JSON, bez automatycznego wysyłania cytatów online.
- Słownik offline, jeśli dostępny jest odpowiedni lokalny zasób; tłumaczenie zewnętrzne tylko po wyraźnym kliknięciu.
- TTS z pauzą, prędkością, wyborem głosu, timerem i śledzeniem miejsca, jeśli pozwala wybrany renderer.

**Odbiór:** minimum 100 adnotacji w długim EPUB przetrwa przeformatowanie; przypisy między plikami prowadzą do właściwego miejsca; wyniki wyszukiwania mają klikalny dokładny kontekst.
**Rezultat:** APK 0.16 + testy odtwarzania adnotacji.

## FALA 4 — v0.17: Intelligent PDF Studio [P1]

Zakres:
- Ocena kompatybilnej biblioteki PDF do warstwy tekstowej; zachowanie działającego PdfRenderer jako stabilnego trybu awaryjnego.
- Jedna/dwie strony, płynny przewijany PDF, miniatury stron, pamięć zoomu i lokalizacji, orientacja i otwieranie dużych plików.
- Automatyczne przycinanie białych marginesów lokalnie z ręczną korektą; nie usuwać przypisów w marginesach.
- Wyszukiwanie, selekcja i kopiowanie z PDF **wyłącznie przy istniejącej warstwie tekstowej**; skan nie ma domyślnie OCR.
- Eksperymentalne adnotacje rysikiem na osobnej warstwie, bez nadpisywania oryginalnego PDF; eksport jako osobny sprawdzony etap.
- Kafelkowe renderowanie/cache oraz ograniczenie zużycia pamięci.

**Odbiór:** PDF 200+ stron bez zawieszania, pamięć zoomu, niezawodne przejścia, poprawne rozpoznanie „brak warstwy tekstowej”, zachowany oryginał PDF. OCR osobnym opcjonalnym eksperymentem.
**Rezultat:** APK 0.17 + macierz PDF i benchmark.

## FALA 5 — v0.18: Library & Discovery 3.0 [P1/P2]

Zakres:
- Masowe zaznaczanie/przenoszenie/oznaczanie książek, edycja metadanych i okładek, autor/serie/tagi, zaawansowane filtry, inteligentne półki.
- Lokalny indeks tytułów, autorów, notatek i metadanych; duża biblioteka 1000 pozycji i płynna siatka z Coil.
- Import pliku i folderu przez SAF, ewentualnie udostępnij-otwórz-w Librarium; bez niepotrzebnych szerokich uprawnień dysku.
- Warstwa CatalogSource: ujednolicone wyszukiwanie, ocena jakości metadanych, pobieranie, retry/anulowanie, przywracanie stanu.
- Pewne źródła: Gutenberg/Gutendex i skonfigurowane przez użytkownika katalogi OPDS 1.2/2.0 oraz inne licencjonowane źródła.
- **Z-Library opcjonalnie i warunkowo:** osobny adapter tylko przy sprawdzonym, autoryzowanym dostępie i realnym interfejsie usługi; żadnego obiecywania nieistniejącego API, przechwytywania haseł ani obchodzenia DRM/opłat. Gdy integracja jest niestabilna — jasno oznaczone otwieranie zewnętrznego źródła.
- Kontrola HTTPS, przekierowań, rozmiaru plików, MIME, ZIP i hashy; awaria katalogu nie blokuje czytania offline.

**Odbiór:** import 100 EPUB/PDF; 1000 książek nie powoduje wielosekundowego blokowania UI; awaria źródła nie narusza DB; każdy pobrany plik ma zweryfikowane źródło.
**Rezultat:** APK 0.18 + tabela wspieranych katalogów.

## FALA 6 — v0.19: Premium Tablet UX + Accessibility [P1]

Zakres:
- Jeden system design tokens: papier/atrament/akcent, spójne stany, brak fioletowych elementów domyślnego Material, kontrastowe motywy dzienne/nocne/AMOLED.
- Układ master-detail na tablecie: biblioteka i szczegóły, czytnik i panel notatek, bez rozciągniętych ekranów telefonowych.
- Panel Aa z podglądem na żywo; edytowalne profile typografii i wygodne gesty w poziomie oraz pionie.
- Rozmiary okien 360dp / 10 cali / 13 cali / split-screen; obsługa klawiatury, rysika i TalkBack.
- Dostępność: duży font, 48dp cele dotykowe tam gdzie możliwe, prawidłowe etykiety, fokus, ograniczenie animacji, wysoki kontrast.
- Statystyki czytania, roczne zestawienie, cele i streaki jako funkcja lokalna i opcjonalna.
- Subtelne animacje i blur tylko gdy płynność i czytelność są zachowane.

**Odbiór:** zatwierdzona matryca zrzutów dla telefonu, 10 cali, 13 cali i podzielonego ekranu; test obsługi TalkBack; brak zbyt małych elementów i obciętego tekstu.
**Rezultat:** APK 0.19 + przewodnik ekranów i testy dostępności.

## FALA 7 — v0.20: Release Candidate & Distribution [P0]

Zakres:
- End-to-end: backup/restore, EPUB/PDF, annotacje, pobieranie, offline, aktualizacja z v0.13.
- Spójny podpis wydawniczy APK (klucz wyłącznie w zabezpieczonych GitHub Secrets, nigdy w repozytorium), automatyczne wydania i changelogi.
- Diagnostyka błędów lokalna lub telemetryczna wyłącznie opt-in, bez zbierania tekstu książek i notatek.
- Testy odporności: uszkodzone archiwa, zerwany download, mało miejsca, zabicie procesu, błędne metadane, nietypowe EPUB3/PDF, orientacja.
- Testy bezpieczeństwa: WebView/EPUB z zewnętrznymi zasobami, ZIP path traversal, niebezpieczne przekierowania, migracje bazy, integralność backupu.
- Instrukcja instalacji/aktualizacji, rollback, polski podręcznik, jednoznaczne ograniczenia.
- Synchronizacja przez WebDAV lub własny backend **dopiero po** projekcie szyfrowania, konfliktów i prywatności; brak wymogu logowania do czytania.

**Odbiór:** zielone CI na finalnym main, test instalacji podpisanego APK, udane odtworzenie danych po reinstalacji, fizyczny test długotrwały na tablecie, brak znanych blokujących błędów utraty danych.
**Rezultat:** podpisany APK v0.20 RC i komplet dokumentacji.

---

## Priorytety techniczne i zależności

| Ryzyko | Decyzja |
|---|---|
| Duży silnik EPUB w jednym kroku | test porównawczy Readium z rollbackiem, bez ryzykownego big bang |
| Utrata pozycji czytania | locator z migracją i fallback przed przeprojektowaniem stron |
| Utrata biblioteki | v0.14 backup/restore ZANIM duże zmiany readera |
| Scanned PDF | nie obiecywać OCR/wybierania tekstu bez implementacji |
| Niezaufane katalogi | izolowany adapter, HTTPS i weryfikacja zawartości |
| GitHub CI | jeden wiodący PR/gałąź na falę; aktualizacja goldens wyłącznie świadoma |
| Interfejs | realny Compose i testy Android, nie HTML makieta |

## Plan następnego wykonania

**Pierwsze duże wdrożenie to FALA 1 — v0.14:** format kopii bezpieczeństwa, pełny eksport i import przez systemowy wybór pliku, test round-trip na przykładowej bibliotece, a następnie rozdzielenie stanu i repozytoriów. Po tej fali dopiero zaczyna się eksperyment z silnikiem Readium (FALA 2).

### Obowiązkowa lista zamknięcia każdego wydania
- [ ] Funkcje natywne i trwały zapis działają
- [ ] Migracja/przywracanie danych przetestowane
- [ ] Gradle assembleDebug + testDebugUnitTest — PASS
- [ ] Regresja Roborazzi + nowe zrzuty — PASS
- [ ] CI na końcowym SHA + po scaleniu z main — PASS
- [ ] Telefon i tablet 13 cali — wynik testu jawnie oznaczony
- [ ] Changelog, znane ograniczenia, instalacyjne APK
- [ ] Brak niesygnalizowanej utraty danych lub transmisji cytatów

## Źródła i standardy
- Readium Toolkit: https://readium.org/kotlin-toolkit/latest/
- Canonical EPUB CFI: https://www.iso.org/standard/63571.html
- Android SAF: https://developer.android.com/training/data-storage/shared/documents-files
- OPDS 2.0: https://specs.opds.io/opds-2.0
- Android adaptive UI: https://developer.android.com/develop/ui/compose/build-adaptive-apps

**Status dokumentu: plan zapisany. Nie oznacza wdrożenia tych funkcji.**
