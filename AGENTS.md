# AGENTS.md — Ściąga architektoniczna i workflow dla Codex (Librarium)

Ten plik jest automatycznym punktem wejścia dla agentów kodu (OpenAI Codex) pracujących w repozytorium **Librarium**.

---

## 1. Stan projektu i gałęzie Git
- **Aplikacja:** `Librarium` (`applicationId = "pl.librarium.reader"`), Android / Jetpack Compose (Material 3 + własny spójny styl **16-bit Pixel-Art RPG**).
- **Bieżąca wersja:** `0.51.0-polish-master-reader` (`versionCode = 51`).
- **Repozytorium GitHub:** `https://github.com/mwisniewski187-hash/Librarium`
- **Aktywna gałąź robocza:** `feature/v051-polish-master-reader`
- **Poprzedni zmergowany PR:** PR #26 (`v0.50.0-jubilee-flagship`) — bieżący rozwój prowadzony w nowym PR z gałęzi `feature/v051-polish-master-reader` do `main`.
- **Twarde zasady bezpieczeństwa Git i sekretów:**
  1. **NIGDY nie pushuj, nie force-pushuj ani nie nadpisuj gałęzi `main`** bez wyraźnej instrukcji użytkownika. Pracuj na gałęzi `feature/*`.
  2. **NIGDY nie zapisuj ani nie commituj** haseł, tokenów, ciasteczek sesji, kluczy keystore ani danych prywatnych użytkownika.
  3. Zachowuj końce linii **`LF` (`\n`)** przy `core.autocrlf = false`.

---

## 2. Lokalny toolchain (Windows PowerShell 5.1)
Jeśli pracujesz lokalnie na Windows:
- `JAVA_HOME`: `C:\Users\biuro\.android-toolchain\jdk17`
- `GRADLE`: `C:\Users\biuro\.android-toolchain\gradle-8.11.1\bin`
- `ANDROID_HOME` / `ANDROID_SDK_ROOT`: `C:\Users\biuro\.android-toolchain\android-sdk`
- `git`: `C:\Users\biuro\.android-toolchain\git\cmd`
- `gh`: `C:\Users\biuro\.android-toolchain\gh\bin`
- **Uwaga na PowerShell 5.1:** nie używaj `&&` ani `||` — używaj średników `;` lub osobnych linii oraz sprawdzaj `$LASTEXITCODE`. Na Linuksie (np. w Codex Cloud / GitHub Actions) używaj standardowego `bash`.

---

## 3. Obowiązkowa bramka weryfikacji przed każdym commitem
Po zmianach uruchom pełną weryfikację i nie raportuj sukcesu bez dokładnych liczb:
1. Build, testy jednostkowe, lint i zrzuty Roborazzi:
   ```powershell
   gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:recordRoborazziDebug
   ```
2. Bramka regresji wizualnej (15 natywnych zrzutów Compose w `app/src/test/snapshots/edition51/`):
   ```powershell
   python scripts/verify_visual.py
   ```
3. Weryfikacja podpisanego debug APK:
   ```powershell
   apksigner verify --verbose --print-certs app\build\outputs\apk\debug\app-debug.apk
   ```
4. **Wymagane progi:**
   - **0 błędów i 0 ostrzeżeń** kompilatora Kotlin oraz Android Lint (`app/build/reports/lint-results-debug.xml`).
   - **100% PASS** testów jednostkowych i Robolectric (`app/build/test-results/testDebugUnitTest/TEST-*.xml`, w `v0.51.0`: `65` plików XML / `273` testy PASS, `0` failures/errors/skipped).
   - `python scripts/verify_visual.py`: **15/15 PASS**.

Po weryfikacji zaktualizuj **`CHANGELOG.md`** i **`STATUS.md`** po polsku, wypchnij commit na gałąź `feature/*` i utwórz/zaktualizuj opis PR (`gh pr create` / `gh pr edit`). Zawsze wyraźnie oddzielaj testy automatyczne od sekcji **`NOT TESTED`** (fizyczny tablet 13″, żywe konta Z-Library/Anna's Archive, serwer WebDAV, produkcyjny release keystore).

---

## 4. Mapa architektury (`app/src/main/java/pl/librarium/`)

### Główne ekrany, nawigacja i styl 16-bit Pixel-Art RPG
- `MainActivity.kt` — punkt wejścia (`singleTop`, `EXTRA_WIDGET_BOOK_ID`, zamykanie `libraryDb` w `onDestroy`), główna nawigacja (Biblioteka, Klub RPG, Katalogi, Pobrania, Ustawienia), półka z książkami (pigułka `„Grimuar · N”`), obsługa eksportu kart cytatów PNG, Karty Bohatera PNG (`HeroCardDialog`), Grimuaru Słów 2.0 (`VocabGrimoireDialog` + eksport Anki TSV), Księgi Postaci (`DramatisPersonaeDialog`) oraz Katalogów 3.0.
- `EditorialChrome.kt` — górny pasek HUD RPG (`PixelRpgPartyHudBar`, aktywne buffy alchemiczne), lewy pasek boczny z towarzyszem oraz etykieta wersji **`LIBRARIUM • v0.51`**.
- `PixelUiSkin.kt` — pełny silnik pikselowych ramek `PixelPanelSurface`, cieni, siatki tła i 4 światów `AppUiSkin` (`LocalUiSkin`).
- `LibrariumTheme.kt` — definicje typografii i kolorystyki bazowej spiętej z `AppUiSkin`.
- `SettingsStudio.kt` — studio ustawień z zakładkami **Wygląd** (m.in. sekcja „Widżety Ekranu Głównego (4×2 i 2×2)” z bezpiecznym recyklingiem bitmapy podglądu w `DisposableEffect`), **Czytanie** (`FocusToolsSheetSection`), **Statystyki** (`ReaderChroniclePanel`, przycisk „Karta Bohatera PNG”), przełącznik SFX i przełącznik „Okładki 16-bit” oraz stopka wersji **`Librarium 0.51 · Mistrzowski Czytnik`**.
- `VocabGrimoireDialog.kt` — Grimuar Słów 2.0 (Pojedynek Powtórkowy SM-2, zarządzanie talią, nagrody RPG i `VocabTsvExporter` dla Anki TSV).
- `DESIGN_SYSTEM_RULES.md` — pełna specyfikacja 16-bitowego systemu projektowego Librarium.

### Półka, organizacja i okładki 16-bit (`v0.49–v0.50`)
- `LibraryShelf.kt` — komponenty półki, kart książek i grupowania.
- `LibraryOrganizer.kt` — notatnik, cytaty, tagi, oceny 1–5 kryształów, akcja `"Postacie"` oraz akcja generowania karty cytatu `"Karta PNG"`.
- `DramatisPersonaeDialog.kt` — Księga Postaci (*Dramatis Personae*) per książka z 4 kategoriami, 12×12 herbami w 8 kolorach RPG, wyszukiwarką i edytorem wpisów.
- `data/LocalCoverThumbnails.kt` — lokalny cache miniatur EPUB/PDF/CBZ + przełącznik `PREF_PIXEL_COVERS` (`isPixelCoversEnabled`, `setPixelCoversEnabled`) oraz oddzielne pliki `.jpg` vs bezstratne `_px16.png`.
- `data/PixelCoverFilter.kt` — deterministyczny filtr `pixelize16Bit` (siatka `~48 px`, dithering 2×2 Bayera, kwantyzacja SNES/GBA, nearest-neighbor, 3-pasmowy grzbiet księgi i nity).

### Czytnik, audio i Wyprawy Czytelnicze (`reader/`)
- `ReaderScreen.kt` — silnik czytnika EPUB/PDF/CBZ/FB2/MOBI/TXT (z wydzielonymi prywatnymi komponentami `ReaderBookViewport`, `ReaderTopBar`, `ReaderBottomBar`, `ReaderAppearanceDialog` i dialogami pomocniczymi pod limit JVM 64 KB), debounce `ReadingFocusPrefs.save`, wielowarstwowy `BackHandler`, mini-odtwarzacz `TtsAudiobookMiniBar` + `SleepTimerPickerDialog`, przycisk `„Otwórz Grimuar”` w Słowniku, kotwice lektury, TTS, akcje `"Karta PNG"`, `"Wyprawa"`, `"Skupienie"` (`FocusToolsSheetSection`), `"Postacie"` (`DramatisPersonaeDialog`), `"+ Postać"` z zaznaczenia EPUB, nakładka `ReadingRulerOverlay` oraz triggery SFX i więzi.
- `TtsAudiobookControls.kt` & `AmbientSoundscape.kt` — Tryb Słuchowiska TTS 2.0 (`TtsAudiobookMiniBar`, `SleepTimerPickerDialog`, `SleepTimerPreset`, `ActiveSleepTimer`, auto-ducking `AmbientSoundscapePlayer.setDucking`).
- `ReaderSidePanel.kt` & `PdfThumbnailNavigator.kt` — w 100% spójne panele 16-bit Pixel-Art RPG (`PixelPanelSurface`, `FontFamily.Monospace`, `PixelIcon16`).
- `ReadingFocusTools.kt` & `ReadingRulerOverlay.kt` — Bionic Reading w EPUB (`BionicHtmlProcessor`, `Wył.`/`Lekki`/`Średni`/`Mocny`) oraz pikselowa linijka czytania dla EPUB/PDF (`ReadingFocusPrefs`).
- `ReadingExpedition.kt` & `ExpeditionHudBar.kt` — presety wypraw (`15 min · Zwiad`, `25 min · Wyprawa`, `45 min · Głęboki Loch`, `Do końca rozdziału`), zwijana listwa trasy na dole czytnika i dialog „SKRZYNIA WYPRAWY!”.
- `PixelSfxEngine.kt` — syntezator 8-bit chiptune PCM (`CLICK`, `PET_PURR`, `GIFT_CHIME`, `BREW_POTION`, `CHEST_OPEN`, `CHAPTER_DONE`, `BOOK_VICTORY`, `LEVEL_UP`).
- `AmbientSoundscape.kt` — generator tła dźwiękowego w lekturze.
- Parser/konwertery formatów: `EpubArchive.kt`, `EpubAnchors.kt`, `EpubFootnoteExtractor.kt`, `CbzArchive.kt`, `PdfSpread.kt`, `PdfPageJump.kt`, `PdfRenderBudget.kt`, `PdfTextTools.kt`, `PdfThumbnailNavigator.kt`, `MultiFormatConverter.kt`, `PageLayout.kt`, `PageTurnScript.kt`, `SpeechChunks.kt`, `ForegroundReadingSession.kt`.

### RPG, Towarzysz 2.0, Alchemia, Bestiariusz i Kronika
- `ReadingRewards.kt` — `ReaderLevel`, `RewardTheme`, `ReaderPet`, progi minut XP.
- `ReadingGame.kt` — główne statystyki gry, dzienne zadania, Iskry, atrybuty bohatera, mapa 6 regionów, `bosses` (4 bossowie, w tym `insomnia_leviathan`), `bestiaryCatalog()`, `bossDefeatCounts()`, `awardBonusSparks()`.
- `CompanionEvolution.kt` — 3 stadia ewolucji per zwierzak (`I · Młody Uczeń`, `II · Strażnik Pergaminu` od `120 XP` z bonusem `+10%` więzi za wyprawy, `III · Arcymistrz Biblioteki` od `360 XP`), przełączanie odblokowanych form i snapshot backupu.
- `PremiumMascotArt.kt` & `PremiumCompanionPortrait.kt` — siatki pixel-art 32×32 towarzyszy, ekwipunku i warstwa `evolutionStageLayer(stage)`.
- `ReadingCompanion.kt` & `CompanionGallery.kt` — komponenty `CompanionPortrait`, `ReadingCompanionCard`, `CompanionEvolutionStageOverlay` i Atlas Towarzyszy z przełącznikami `I / II / III`.
- `ReadingClubPanel.kt` — Sanktuarium, Pokoik Towarzysza, Pracownia Alchemii (`AlchemyLabSection`), Gildia Bossów i Bestiariusz (`BossBestiarySection`).
- `ReadingAlchemy.kt` — 4 eliksiry za Iskry (`STREAK_SHIELD`, `XP_DOUBLE`, `SPARKS_BOOST`, `BOSS_BLADE`).
- `SanctuaryDailyEvent.kt` & `BossBestiaryArt.kt` — dzienne zdarzenie RPG w Sanktuarium (3 archetypy rotowane po `epochDay % 3`), 24×24 sprite'y 4 bossów (`BossPixelSprite`), sekcja bestiariusza i karta zdarzenia (`SanctuaryDailyEventCard`).
- `BookCompletionDialog.kt` — dialog ukończenia tomu z oceną 1–5 kryształów oraz oś `ReaderChroniclePanel`.
- `ReadingDashboard.kt` & `ReadingLevelCelebration.kt` — podsumowania i celebracja awansu poziomu.

- `HeroCardDialog.kt` & `data/PixelHeroCardExporter.kt` — Karta Bohatera 16-bit PNG (`1080×1350`) z edycją przydomka (`HeroProfilePrefs`) oraz udostępnianiem/zapisem PNG.
- `widget/LibrariumWidgetProviders.kt` & `widget/PixelWidgetRenderer.kt` — pikselowe widżety ekranu głównego `4×2` (`LibrariumLargeWidgetProvider`) i `2×2` (`LibrariumCompactWidgetProvider`) z odświeżaniem `LibrariumWidgets.refreshAll` i przypinaniem `requestPinWidget`.

### Baza SQLite, Backup JSON i Eksport (`data/`)
- `data/LibraryDb.kt` — **SQLite wersja 11** (tabele m.in. `books`, `bookmarks`, `highlights`, `reading_notes`, `book_reviews`, `catalog_wishlist`, `book_characters`, `vocab_flashcards`; `FlashcardReviewGrade` SM-2, `reviewFlashcardGraded`, `dueFlashcards`, `dueFlashcardCount`, `allFlashcardsSnapshot`, `findDuplicateBook`, `allCharactersSnapshot`). Zachowuj kompatybilność migracji i testuj ją w `LibraryDbMigrationTest.kt`!
- `data/LibraryBackup.kt` — **manifest JSON wersja 10** (akceptuje `1..10` przy przywracaniu; obejmuje prefy aplikacji + `reading_alchemy`, `companion_evolution`, `reading_expeditions`, `sanctuary_events`, `hero_profile` oraz tabele DB w tym `book_characters` i `vocab_flashcards`, bez `!!`).
- `data/EncryptedBackup.kt`, `data/WebDavBackup.kt`, `data/WebDavAutoSync.kt` — szyfrowane archiwa i synchronizacja WebDAV.
- `data/PixelQuoteCardExporter.kt` — eksport kart cytatów `1080×1350` PNG dopasowanych do `AppUiSkin`, udostępnianie przez `FileProvider` (`res/xml/file_paths.xml`).
- `data/BuiltinOfflineLexicon.kt` — wbudowany dwujęzyczny słownik offline PL/EN (baza pod przyszły Grimuar Słów/SRS).

### Katalogi sieciowe (`network/`)
- `InAppCatalogSheet.kt` (z `UnifiedBookSearch.kt`, `OpdsCatalog.kt`, `AnnaArchiveClient.kt`, `ShadowCatalogClient.kt`, `BookDownloadWorker.kt`, `CatalogCredentialsStore.kt`, `RemoteCatalog.kt`, `SafeSourceUrl.kt`, `SourceAccountPanels.kt`) — w 100% spójne 16-bit okno katalogów online (`PixelPanelSurface`, `PixelRpgButton`, `PixelSegmentedProgress`).

---

## 5. Kluczowe zasady projektowe i typowe pułapki
1. **Spójność wizualna 16-bit Pixel-Art RPG:** nie wprowadzaj generycznych zaokrąglonych kart Material 3 — używaj `LocalUiSkin`, `PixelPanelSurface`, prostych pikseli i wyraźnego kontrastu. Eksponuj towarzysza.
2. **Determinizm zrzutów Roborazzi (`reducedMotion = true`):**
   - Każda nowa animacja (`rememberInfiniteTransition`, pulsy, błyski) musi być wyłączona przy `reducedMotion = true`, aby Windows i Linux CI renderowały identyczne SHA-256.
   - Przy celowej zmianie wyglądu ekranów testowych zregeneruj `app/src/test/snapshots/editionXX/`, zaktualizuj `editionXX.sha256` oraz `PINNED` w `scripts/verify_visual.py`.
3. **Android Lint (`0 errors, 0 warnings`):**
   - W każdym `@Composable` parametr `modifier: Modifier = Modifier` umieszczaj jako **pierwszy parametr opcjonalny** (zaraz po wymaganych) — reguła `ModifierParameter`.
   - Dla operacji na `Bitmap` używaj `androidx.core.graphics.createBitmap(...)` oraz `bitmap[x, y] = color` (`androidx.core.graphics.set`) — reguła `UseKtx`.
4. **Miejsca podbicia wersji:** przy przejściu np. na `v0.50.0` zaktualizuj jednocześnie: `app/build.gradle.kts` (`versionCode`, `versionName`), `EditorialChrome.kt` (`"LIBRARIUM • v0.xx"`), `SettingsStudio.kt` (stopka wersji) oraz `PixelUiSkinTest.kt` (asercja napisu w pasku bocznym).
5. **Windows Robolectric + `FileProvider`:** w `PixelQuoteCardExporter.shareUriForFile` jest specjalna ścieżka awaryjna dla środowiska Robolectric na Windows (ponieważ AndroidX `FileProvider` zakłada separator `/`) — nie usuwaj jej.
6. **GitHub Actions CI:** wszystkie workflow w `.github/workflows/*.yml` mają `retention-days: 3`, aby nie przepełniać limitu przestrzeni artefaktów.

---

## 6. Planowana mapa drogowa (`v0.52+`)
- **`v0.52` — Odtwarzacz w tle (`MediaSession`) i rozszerzona analityka czytania:** Usługa pierwszoplanowa `MediaSession` dla słuchowiska TTS po wygaszeniu ekranu oraz rozbudowane statystyki powtórek z Grimuaru Słów.
