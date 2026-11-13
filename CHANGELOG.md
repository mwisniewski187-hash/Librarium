# Historia zmian Librarium

## 0.44.0-pixel-rpg — Personalizacja czytnika, Pomodoro, akcesoria 32×32 i katalogi 2.0 (13.11.2026)

### Najważniejsze funkcje i ulepszenia
- **Towarzysze Pixel-Art 32×32, akcesoria i wyzwania RPG (`PremiumCompanionPortrait`, `CompanionGallery`, `ReadingClubPanel`, `ReadingGame`, `MainActivity`):**
  - 6 odblokowywanych akcesoriów 32×32 dla towarzysza (`PetAccessory`), przekazywanych przez `accessoryId` (`ReadingGame.equippedAccessory(context)`) zarówno do renderera bitmapowego `PremiumMascotArt.svgForPet(pet, accessoryId)` (cache LRU 48 wariantów), jak i do animowanego WebView (`#gear=` + `window.setGear`) w bibliotece, galerii oraz pokoiku 64×36 (`ReadingHabitatPreview`).
  - Pełne podłączenie zdarzeń RPG w czytniku (`ReaderScreen` -> `MainActivity`): tryb skupienia Pomodoro (`onFocusSessionCompleted` -> `ReadingGame.completeFocusSession`), powtórki fiszek (`onFlashcardQuizReward`), śledzenie godzin lektury (`ReadingGame.recordReadingHour`) i sekretne osiągnięcia (`ReadingGame.checkAndUnlockSecret`) wraz z automatycznie wygaszanym banerem `liveRpgBanner` i celebracją awansu.
- **Statystyki roczne i wyzwanie czytelnicze (`ReadingDashboard`, `LibraryDb`, `SettingsStudio`):**
  - `YearlyReadingHeatmap` (siatka 53×7 za ostatnie 365 dni z `LibraryDb.yearlyReadingLogs(365)`) oraz `AnnualReadingChallengeCard` (cel roczny 12 / 24 / 36 / 52 książek w `reading_goals` vs `LibraryDb.booksFinishedThisYear()`), wraz ze statystykami sesji Focus i licznikiem fiszek (`LibraryDb.flashcardCount()`) w zakładce `Ustawienia -> Statystyki`.
- **Studio czytnika, własne czcionki i strefy dotyku (`SettingsStudio`, `ReaderScreen`):**
  - `StudioTab.READER` (`Czytanie`): 4 jednoklikowe presety typografii (*Wydanie Książkowe*, *Kontrastowy E-Ink*, *Wieczorny Relaks*, *Duży Druk*) oraz import własnych fontów `.ttf`/`.otf` (`OpenDocument` -> `filesDir/fonts/` przez `CustomFontLoader.fontsDirectory` i `customFontPath`).
  - `StudioTab.CONTROL` (`Sterowanie`): wizualny konfigurator stref dotyku 3×3 (`ReaderTapZones`), przełącznik zmiany stron klawiszami głośności / pilotem Bluetooth (`volumeKeysTurnPages`) oraz suwak ciepłego filtra bursztynowego (`amberTint` 0–60%).
- **Biblioteka z seriami i Katalogi 2.0 (`MainActivity`, `UnifiedBookSearch`, `AnnaArchiveClient`):**
  - Badge serii (`book.series` + `#seriesIndex`) na kafelkach i liście biblioteki oraz filtry półek `Seria: ...`.
  - W zakładce `Katalogi`: filtry języka (`Wszystkie`, `Polski`, `English`) i formatu (`Wszystkie`, `EPUB`, `MOBI/AZW3`, `PDF`, `CBZ`) przez `UnifiedBookSearch.filterResults(...)`, sonda kondycji luster (`checkMirrorsHealth()`) oraz okno `CatalogBookDetailsDialog` z opisem, rozmiarem, opóźnieniem lustra i przyciskami `Pobierz` / `WebView`.

### Zweryfikowano automatycznie (build lokalny Windows: JDK 17, Gradle 8.11.1, Android SDK 35)
- `gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:recordRoborazziDebug`: `BUILD SUCCESSFUL`.
- Testy jednostkowe JVM/Robolectric: **47 zestawów XML, 155 testów — 155 PASS, 0 błędów, 0 niepowodzeń, 0 pominiętych**.
- Android Lint: `No issues found.` (**0 błędów, 0 ostrzeżeń**) oraz **0 ostrzeżeń kompilatora Kotlin**.
- Roborazzi (`scripts/verify_visual.py` + `edition44.sha256`): **15/15 PASS** (20 wygenerowanych plików PNG, w tym przegląd wzrokowy zaktualizowanych ekranów `reader_studio_*`, `editorial_library_*`, `library_*` i `reading_club_*`).
- APK (`app-debug.apk`): **65 173 699 B**, SHA-256 `aa72cd4ad80c7ce61df82d1bcebbaddff1e3b5400593b21e9587190047a94cf8`, podpis `Android Debug` APK Signature Scheme v2 (`Verifies`, cert SHA-256 `891b599e78b4bb53ef0bdada4d459432081021f237d7064d69510faab463b170`).

### Nadal nieprzetestowane (`NOT TESTED`)
- Fizyczny tablet ~13″ i telefon (długie sesje czytania wszystkich formatów, import własnej czcionki `.ttf`/`.otf` z pamięci urządzenia, gesty dotykowe 3×3, klawisze głośności/Bluetooth, filtr bursztynowy, animacje akcesoriów 32×32).
- Rzeczywiste logowanie do konta Z-Library, pobieranie z kluczem członkowskim Anna’s Archive, badanie opóźnień luster w sieci na żywo oraz omijanie bramek anty-botowych.
- Rzeczywista synchronizacja WebDAV z serwerem oraz aktualizacja istniejącej instalacji przy użyciu produkcyjnego keystore.

## 0.43.0-pixel-rpg — Pixel-Art RPG, czytnik wieloformatowy i wyszukiwarka katalogów (13.11.2026)

### Najważniejsze funkcje i ulepszenia
- **Czytnik wieloformatowy (`MultiFormatConverter`, `CbzArchive`, `BookImporter`, `ReaderScreen`, `BookDownloadWorker`):**
  - Natywny import i otwieranie formatów **EPUB, PDF, FB2, FB2.ZIP, MOBI, AZW, AZW3, TXT, MD, HTML/HTM oraz CBZ** (komiksy/archiwa obrazkowe w `CbzArchive` z obsługą stron jak w czytniku graficznym).
  - Filtry biblioteki (`LibraryShelf`, `LibraryScreen`) rozszerzone o `CBZ`, `FB2`, `MOBI/AZW` i `TXT/HTML`; selektor plików (`IMPORT_MIME_TYPES`) akceptujący wszystkie obsługiwane typy MIME.
- **Wyszukiwarka Anna’s Archive & Z-Library w aplikacji (`AnnaArchiveClient`, `CatalogCredentialsStore`, `InAppCatalogSheet`, `UnifiedBookSearch`, `ShadowCatalogClient`):**
  - Bezpośrednie wyszukiwanie w **Anna’s Archive** zarówno w zakładce dedykowanej, jak i w zbiorczym `UnifiedBookSearch` (`Wszystkie`), z wyborem luster (`CatalogCredentialsStore.DEFAULT_ANNA_MIRRORS`), trwałym kluczem członkowskim oraz automatycznym rozwiązywaniem pobrań (`DirectUrl` lub płynne otwarcie `InAppCatalogSheet` przy weryfikacji/liczniku w przeglądarce).
  - Trwałe przechowywanie domeny i sesji **Z-Library** (`remix_userid` / `remix_userkey` / `cookieHeader`) w `CatalogCredentialsStore`, szybkie wykrywanie działającego lustra (`findWorkingZLibraryHost`) oraz wbudowana przeglądarka `InAppCatalogSheet` z automatycznym przechwytywaniem ciasteczek sesji i auto-importem pobranych plików do `LibraryDb`.
- **Retro-RPG, pikselowi towarzysze 32×32 i 5-zakładkowa nawigacja (`PremiumMascotArt`, `ReadingClubPanel`, `ReadingRewards`, `ReadingGame`, `EditorialChrome`, `MainActivity`, `SettingsStudio`):**
  - 8 unikalnych, przytulnych pikselowych towarzyszy w siatce 32×32 (`PremiumMascotArt`) oraz wielowarstwowy pikselowy pokoik-biblioteczka z dekoracjami, karmieniem, głaskaniem, zadaniami i osiągnięciami w dedykowanej zakładce **Klub RPG** (`Tab.COMPANION` -> `ReadingClubScreen`).
  - Pełne naliczanie XP i Iskier (`Sparks`): sesje czytania (`ReadingRewards.totalEffectiveSeconds`), ukończenie rozdziału (`onChapterCompleted` -> `ReadingGame.recordChapterCompleted`), ukończenie książki, bonus serii dni (`claimStreakXp`), baner postępu na żywo w czytniku (`liveRpgBanner`) oraz celebracja awansu (`ReadingLevelCelebration`).
  - Odblokowywanie motywów UI `0..11` oraz towarzyszy również za **Iskry (Sparks)** w `Klub RPG` i `Ustawienia -> Wygląd` (`ReadingRewards.isThemeUnlocked(context, id, level)`).
  - Czysta, spójna polska nawigacja 5-zakładkowa (`Biblioteka`, `Klub RPG`, `Katalogi`, `Pobrania`, `Ustawienia`) z kompaktowym paskiem `CompanionMiniBar` w bibliotece zamiast zdublowanych kart.

### Zweryfikowano automatycznie (build lokalny Windows: JDK 17, Gradle 8.11.1, Android SDK 35)
- `gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:recordRoborazziDebug`: `BUILD SUCCESSFUL`.
- Testy jednostkowe JVM/Robolectric: **45 zestawów XML, 138 testów — 138 PASS, 0 błędów, 0 niepowodzeń, 0 pominiętych**.
- Android Lint: `No issues found.` (**0 błędów, 0 ostrzeżeń**) oraz **0 ostrzeżeń kompilatora Kotlin**.
- Roborazzi (`scripts/verify_visual.py` + `edition43.sha256`): **15/15 PASS** (20 wygenerowanych plików PNG, w tym przegląd wzrokowy zrzutów tablet/telefon; tolerancja delta ≤ 10/255 przeciwko `snapshots/edition43/` na wypadek drobnych różnic rasteryzacji FreeType na CI).
- APK (`app-debug.apk`): **64 478 149 B**, SHA-256 `4de0b3833486b59dcb6f08aaca0a40e05282a7bceb8fbdd50259f8113b302d03`, podpis `Android Debug` APK Signature Scheme v2 (`Verifies`, cert SHA-256 `891b599e78b4bb53ef0bdada4d459432081021f237d7064d69510faab463b170`).
- Parser katalogów i formatów w testach offline (`AnnaArchiveClientTest`, `ShadowCatalogClientTest`, `MultiFormatConverterTest`, `LibraryBackupTest`): `PASS`.

### Nadal nieprzetestowane (`NOT TESTED`)
- Fizyczny tablet ~13″ i telefon (długie sesje czytania wszystkich formatów, płynność pikselowych animacji na sprzęcie, gesty na ekranie dotykowym).
- Rzeczywiste logowanie do konta Z-Library, pobieranie z kluczem członkowskim Anna’s Archive oraz omijanie wyzwań anty-botowych w sieci na żywo.
- Rzeczywista synchronizacja WebDAV z serwerem oraz aktualizacja istniejącej instalacji produkcyjnej/CI przy użyciu produkcyjnego keystore.

## 0.42.0-companion-motion — stabilizacja, backup nagród, motywy 8–11 i czytnik (13.11.2026)

### Najważniejsze poprawki i funkcje
- **Pełny backup nagród, Sparks, pokoju i palety UI:** `ReadingRewards.mergeBackupRewards` oraz `ReadingGame.mergeBackupPreferences` obsługują eksport/import `reading_rewards` i kopert JSON `{"kind":..., "value":...}` z idempotentnym scalaniem (brak duplikowania Sparks i brak regresu `lifetime_credited_seconds`, unia odblokowanych dekoracji, zachowanie `achievement_*` i maksymalnego `quest_claim_*`). `LibraryBackup` waliduje i przywraca `uiPalette` po scaleniu nagród, a `MainActivity.refresh()` odświeża stan nagród, słownika i wybranego motywu.
- **Pupile, ewolucje offline i cykl życia WebView:** `PremiumMascotArt.svgForPet` wstrzykuje ozdoby ewolucji (`evolution % 7`) dla AndroidSVG, `PremiumCompanionPortrait` rozszerza cache LRU do 32 wariantów (`speciesKey * 16 + evoKey`, 288×288), ukrywa podgląd statyczny po `onPageFinished` (brak podwójnego renderu), pauzuje/wznawia WebView z cyklem życia (`ON_RESUME`/`ON_PAUSE`) i zwalnia je w `onRelease` (`destroy()`).
- **Odblokowywane motywy UI 8–11:** usunięto obcinanie `palette.coerceIn(0, 7)` w `LibrariumTheme.kt` (`0..11`) oraz dodano mapowanie palet `8..11` w `EditorialChrome.kt` i `ContinueReadingCard` (`MainActivity.kt`).
- **Czytnik EPUB/PDF (`ReaderScreen.kt`):** cykl życia `WebView` (`onResume`/`onPause`/`onRelease`), skalowanie progów gestów EPUB o `density` i `performClick()`, obsługa dwukrotnego stuknięcia zoom (`1f <-> 2f`), stuknięć krawędzi i przesunięć w PDF z rozkładówkami `PdfSpread`, budżetowanie bitmap `PdfRenderBudget.dimensions` + recykling `DisposableEffect` oraz nawigacja klawiaturą sprzętową (`DPAD_LEFT`/`DPAD_RIGHT`/`PAGE_UP`/`PAGE_DOWN`).
- **Higiena kodu, Android Lint i Kotlin:** konfiguracja `compilerOptions { jvmTarget = JVM_17 }`, jawne `backup_rules.xml` i `data_extraction_rules.xml`, migracje KTX (`edit {}`, `sql.transaction {}`, `.toUri()`, `createBitmap`), `Icons.AutoMirrored.Rounded.*` i `mutableIntStateOf`.

### Zweryfikowano automatycznie (build lokalny Windows: JDK 17, Gradle 8.11.1, Android SDK 35)
- `gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:recordRoborazziDebug`: `BUILD SUCCESSFUL` (54 zadania).
- Testy jednostkowe JVM/Robolectric: **43 zestawy XML, 114 testów — 114 PASS, 0 błędów, 0 niepowodzeń, 0 pominiętych**.
- Android Lint: `No issues found.` (**0 błędów, 0 ostrzeżeń** — redukcja ze 103 ostrzeżeń w 0.41) oraz **0 ostrzeżeń kompilatora Kotlin**.
- Roborazzi (`scripts/verify_visual.py`): **15/15 PASS** (20 wygenerowanych plików PNG).
- Katalogi publiczne (sprawdzone na żywo po HTTPS): Project Gutenberg (`PASS`), Wolne Lektury (`PASS`), Open Library (`PASS`); parser OPDS 1.2/2.0 oraz parsery Z-Library/Anna w testach jednostkowych (`PASS`).

### Nadal nieprzetestowane (`NOT TESTED`)
- Fizyczny tablet ok. 13″ i telefon (długie sesje czytania, wydajność WebView na sprzęcie, gesty na ekranie dotykowym).
- Logowanie i pobieranie wymagające konta Z-Library EAPI oraz klucza członkowskiego Anna's Archive.
- Rzeczywista synchronizacja WebDAV z serwerem i migracja z wcześniejszej instalacji użytkownika z innym certyfikatem podpisu.

## 0.41.0-companion-motion — (10.11.2026)
- Rozbudowane ilustracje i animacje 8 gatunków pupili, WebView + AndroidSVG + LRU, nagrody i klub czytelnika z 0.40.

## 0.40.0 — Tablet Edition / reliability (24.10.2026)

### Nowe funkcje w kodzie natywnym
- Długotrwała kolejka pobierania przez AndroidX WorkManager 2.12.0 (połączenie internetowe, postęp, status, anulowanie i automatyczny import po sukcesie) zamiast coroutine powiązanego z ekranem.
- Biblioteka usuwa zduplikowane importy przy użyciu SHA-256 i unikatowego indeksu SQLite; migracja schematu do wersji 3.
- Zakładki potrafią przechowywać frakcję rozdziału; powrót do czytania i otwarcie po obrocie/zmianie fontu przeliczają przybliżoną pozycję do nowego numeru strony.
- Wyszukiwanie offline tekstu w całym EPUB, podgląd fragmentu i przejście do rozdziału.
- Statystyka sumy sesji czytania (sekundy, wyświetlane godziny/minuty).
- PDF w układzie dwustronicowym na szerokich ekranach, opcja przejścia do numeru strony przez suwak.
- Sortowanie biblioteki po dacie, tytule, autorze i czasie ostatniego czytania.
- Cache 24 MB bitmap okładek ograniczający dekodowanie PDF i EPUB na przewijanej półce.
- Limit odpowiedzi katalogu przed odczytaniem pełnej treści; HTTPS i walidacja domen przy pobieraniu/przekierowaniach.
- Podniesiona wersja Kotlin do 2.2.21 zgodna z AGP 8.9 i Gradle 8.11.1; dodano testy JVM i lint w CI.

### Zweryfikowano w środowisku
- `bash scripts/verify-core.sh` PASS (EPUB, wyszukiwanie, CSS stron, lokalizator reflow, TTS, bezpieczne URL).
- Sprawdzono poprawność podstawowego XML w AndroidManifest i zasobach.
- Uwaga: to testy modułów JVM i plików źródłowych, **nie kompilacja aplikacji Android**.

### Nadal nieweryfikowane
- Rzeczywisty APK / build Gradle, testy Compose, Android WebView, WorkManager i działanie na tablecie 13″.
- Aktualne działanie API Z-Library oraz pobieranie z katalogów.

## 0.3.0 — Tablet Reader
- Pierwszy mechanizm natywnej paginacji EPUB WebView, dwie kolumny, gesty, przyciski i spis treści.
- Książka testowa w assets, TTS porcjowane, tabletowa półka.

## 0.2 — Tablet Preview
- Interaktywny podgląd HTML dla dużego tabletu; nie był aplikacją natywną.

## 0.1 — MVP
- Parser EPUB, import offline, PDF, biblioteka i pierwsza integracja katalogów.
