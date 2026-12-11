# Historia zmian Librarium

## 0.51.0-polish-master-reader — Bugfixy pamięci i UI 16-bit, Grimuar Słów 2.0 (SM-2 + Anki TSV), Słuchowisko TTS 2.0, Testy E2E i `DESIGN_SYSTEM_RULES.md` (11.12.2026)

### Najważniejsze nowości i poprawki (`versionCode = 51`)
1. **Poprawki pamięci, wydajności i bezpieczeństwa typów (`MainActivity.kt`, `HeroCardDialog.kt`, `SettingsStudio.kt`, `ReaderScreen.kt`, `LibraryBackup.kt`, `ReadingNoteExport.kt`):**
   - **Bugfix #1:** `MainActivity` przechowuje referencję `libraryDb: LibraryDb?` i bezpiecznie zamyka ją w `onDestroy()` (`libraryDb?.close(); libraryDb = null`).
   - **Bugfix #2:** bezpieczny recykling bitmap podglądu w `HeroCardDialog` (debounce `150 ms` na `Dispatchers.Default` z bezpiecznym anulowaniem i zwalnianiem porzuconych `Bitmap` w `DisposableEffect`) oraz w `SettingsStudio` (recykling bitmapy podglądu widżetu w `DisposableEffect` z guardem `isRecycled` bez wywołania `recycle()` na aktywnie rysowanym `ImageBitmap`).
   - **Bugfix #3:** debounce zapisu `ReadingFocusPrefs.save(context, focusConfig)` podczas przesuwania Linijki Czytania (`LaunchedEffect(book.id, focusConfig)` z `delay(250L)` + zapis końcowy `latestFocusConfig` w `DisposableEffect`).
   - **Bugfix #4:** poprawiony `BackHandler` w `ReaderScreen` — domyka kolejno otwarte nakładki i okna (`selectionSnippet`, `showVocabGrimoire`, `showSleepTimerDialog`, `showFlashcardQuiz`, `showDictionary`, `showDramatisDialog`, `showExpeditionPicker`, `showFocusToolsDialog`, `showFocusTimerDialog`, `showNoteEditor`, `showFootnote`, `showAppearance`, `showSearch`, `showBookmarks`, `showNotes`, `showToc`, `showPdfThumbnails`, `showPdfJump`, `showPdfCrop`, `showPdfOcr`, `showCbzJump`, `focusMode`) przed wyjściem z czytnika; przy wyjściu zatrzymuje `tts?.stop()`, ustawia `speaking = false`, resetuje `AmbientSoundscapePlayer.setDucking(false)`, zapisuje pozycję i odświeża widżety.
   - **Bugfix #5:** usunięcie wszystkich operatorów `!!` w `LibraryBackup.kt` (zastąpione bezpiecznymi `val` i `IOException`) oraz w `ReadingNoteExport.kt` (`book?.author?.takeIf { it.isNotBlank() }`).
   - **Limit bajtkodu JVM w `ReaderScreen.kt`:** wydzielono prywatne komponenty Compose (`ReaderBookViewport`, `ReaderTopBar`, `ReaderBottomBar`, `ReaderAppearanceDialog`, `ReaderNotesSidePanel`, `ReaderNoteEditorDialog`, `ReaderSearchDialog`, `ReaderTocDialog`, `ReaderBookmarksDialogs`, `ReaderPdfCropDialog`, `ReaderPdfOcrPanel`, `ReaderFocusToolsDialog`, `ReaderFocusTimerDialog`, `ReaderFootnoteDialog`, `ReaderDictionaryDialog`, `ReaderFlashcardQuizDialog`) z pojedynczymi dyspozytorami akcji, utrzymując kompilację bez ostrzeżeń.
2. **100% Spójność 16-bit Pixel-Art RPG (`ReaderSidePanel.kt`, `PdfThumbnailNavigator.kt`, `InAppCatalogSheet.kt`):**
   - Przepisano `ReaderSidePanel`, `PdfThumbnailNavigator` i `InAppCatalogSheet` na natywne komponenty 16-bit (`LocalUiSkin`, `PixelPanelSurface`, `PixelIcon16`, `FontFamily.Monospace`, `PixelRpgButton`, `PixelRpgIconButton`, `PixelSegmentedProgress`), eliminując pozostałe karty `RoundedCornerShape` / `AlertDialog` i zastępując nieskończony `CircularProgressIndicator` statycznym wskaźnikiem `PixelIcon16(HOURGLASS)` + `"..."` (zgodnym z `reducedMotion`).
3. **Grimuar Słów 2.0 — Powtórki SM-2, Eksport Anki TSV i Backup JSON v10 (`LibraryDb.kt`, `VocabGrimoireDialog.kt`, `LibraryBackup.kt`, `MainActivity.kt`, `ReadingClubPanel.kt`, `ReaderScreen.kt`):**
   - Rozbudowano `LibraryDb` (`DB_VERSION = 11`) o 4-stopniową ocenę SM-2 (`FlashcardReviewGrade`: `AGAIN`, `HARD`, `GOOD`, `EASY`), `reviewFlashcardGraded(...)`, `dueFlashcards(...)`, `dueFlashcardCount(...)`, `allFlashcardsSnapshot()` oraz aktualizację definicji przy `COLLATE NOCASE` z zachowaniem postępu SRS.
   - Nowe okno `VocabGrimoireDialog` z trybem **Pojedynku Powtórkowego** (odsłanianie definicji, 4 oceny SM-2, dźwięki `PixelSfxEngine`, nagroda `+2 Iskry, +5 Więzi` co 3 fiszki), wyszukiwaniem, dodawaniem i usuwaniem fiszek w talii oraz eksportem do **Anki TSV** (`VocabTsvExporter.exportTsv` + `CreateDocument("text/tab-separated-values")`).
   - Integracja w **Bibliotece** (pigułka **„Grimuar · N”** w pasku półki), **Klubie RPG** (przycisk **„Grimuar Słów (SRS)”**), i **Czytniku** (przycisk **„Otwórz Grimuar”** w oknie Słownika).
   - Podbicie manifestu `LibraryBackup` z `9` na **`10`** (akceptuje `1..10`) z idempotentnym eksportem i scalaniem `vocab_flashcards` po `term COLLATE NOCASE`.
4. **Tryb Słuchowiska TTS 2.0 — Timer Snu i Auto-Ducking Ambientu (`AmbientSoundscape.kt`, `TtsAudiobookControls.kt`, `ReaderScreen.kt`):**
   - Dodano bezpieczne przyciszenie tła w `AmbientSoundscapePlayer` (`setDucking(enabled)`, `isDucked()`, `DUCK_ATTENUATION = 0.55f`, aktualizacja wzmocnienia `AudioTrack` na żywo bez nadpisywania `SharedPreferences`).
   - Nowe komponenty `TtsAudiobookMiniBar` (Play/Pauza, cykliczna zmiana prędkości `0.8× / 1.0× / 1.2× / 1.5×`, pigułka `⏱ ...`, odznaka `Ambient -40%`, Stop) oraz `SleepTimerPickerDialog` (`OFF`, `15 min`, `30 min`, `45 min`, `60 min`, `Koniec rozdziału`).
   - W `ReaderScreen` spięto 1-sekundowe odliczanie timera snu oraz wyzwalanie `END_OF_CHAPTER` w `markChapterCompleted`, zatrzymanie TTS i `AmbientSoundscapePlayer.stop()`, reset duckingu oraz zapis pozycji po wygaśnięciu.
5. **Nowe testy E2E/UI, `DESIGN_SYSTEM_RULES.md` i wersjonowanie `edition51`:**
   - Utworzono dokumentację systemu projektowego [`DESIGN_SYSTEM_RULES.md`](DESIGN_SYSTEM_RULES.md) (7 sekcji pokrytych zweryfikowanymi symbolami).
   - Dodano zestawy testowe [`FullUiUxAuditTest.kt`](app/src/test/java/pl/librarium/FullUiUxAuditTest.kt) (8 testów E2E, w tym renderowanie 16-bit `ReaderSidePanel` i `PdfThumbnailNavigator`), [`VocabGrimoireTest.kt`](app/src/test/java/pl/librarium/VocabGrimoireTest.kt) (5 testów) oraz [`TtsAudiobookControlsTest.kt`](app/src/test/java/pl/librarium/reader/TtsAudiobookControlsTest.kt) (7 testów); zaktualizowano [`LibraryBackupTest.kt`](app/src/test/java/pl/librarium/data/LibraryBackupTest.kt) pod manifest `v10`.
   - Podbicie wersji do `versionCode = 51`, `versionName = "0.51.0-polish-master-reader"`, `LIBRARIUM • v0.51` (`EditorialChrome.kt`, `PixelUiSkinTest.kt`), stopka `"Librarium 0.51 · Mistrzowski Czytnik"` (`SettingsStudio.kt`), `scripts/verify_visual.py` oraz zestaw bazowy `app/src/test/snapshots/edition51/` (`edition51.sha256`).

### Zweryfikowana jakość (`11.12.2026`, lokalny build Windows)
- `gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:recordRoborazziDebug`: **BUILD SUCCESSFUL**
- Testy jednostkowe JVM / Robolectric: **65 plików XML, 273 testy — 273 PASS**, `0` failures, `0` errors, `0` skipped
- Android Lint (`lint-results-debug.xml`): **0 błędów, 0 ostrzeżeń** (`LINT issues: 0`) oraz **0 ostrzeżeń kompilatora Kotlin**
- Roborazzi (`scripts/verify_visual.py` + `edition51.sha256`): **15/15 PASS** (20 wygenerowanych plików PNG, zestaw `edition51/` zweryfikowany wizualnie)
- APK debug (`app/build/outputs/apk/debug/app-debug.apk`): **65 861 365 B**, SHA-256 `86c67c2362ef5da3702892855c2d718bf099f15c1291bcee8b3b32aa072451ac`, `apksigner verify`: **Verifies** (v2 scheme, `CN=Android Debug`, cert SHA-256 `891b599e78b4bb53ef0bdada4d459432081021f237d7064d69510faab463b170`)

### Elementy `NOT TESTED`
- Fizyczny tablet ~13″ i telefon (odsłuch `AudioTrack` przy auto-duckingu TTS + ambientu i timerze snu na żywo, przeciąganie Linijki Czytania nad WebView/PDF, `BackHandler` z wieloma nakładkami, eksport Anki `.tsv` przez SAF, Bionic Reading na realnych plikach EPUB, widżety `4×2` / `2×2`, Karta Bohatera PNG, okładki 16-bit i dźwięki SFX).
- Żywe logowanie do Z-Library, pobieranie z kluczem członkowskim Anna’s Archive, pomiary luster w sieci na żywo i bramki Cloudflare.
- Żywa synchronizacja WebDAV z serwerem, przywracanie backupu `v10` z fiszkami SRS na urządzeniu z danymi użytkownika oraz podpis release keystore.

## 0.50.0-jubilee-flagship — Widżety 4×2 i 2×2, Księga Postaci (Dramatis Personae), Tryb Skupienia (Bionic Reading + Linijka), Karta Bohatera 16-bit PNG i Backup v9 (11.12.2026)

### Najważniejsze nowości (`versionCode = 50`)
1. **Widżety Ekranu Głównego `4×2` i `2×2` (`LibrariumLargeWidgetProvider`, `LibrariumCompactWidgetProvider`, `PixelWidgetRenderer.kt`, `AndroidManifest.xml`, `SettingsStudio.kt`, `MainActivity.kt`, `ReaderScreen.kt`):**
   - Dwa pikselowe widżety ekranu głównego spójne z 4 Światami RPG (`AppUiSkin`, 4×4 Bayer dither, złote nity, brak antyaliasingu): **`4×2` („Towarzysz i Tom”)** z portretem towarzysza, tytułem bieżącej księgi, 12-segmentowym paskiem postępu, serią dni i celem dziennym oraz **`2×2` („Zwierzak + Seria Dni”)**.
   - Obsługa `EXTRA_WIDGET_BOOK_ID` w `MainActivity.onCreate` / `onNewIntent` (`android:launchMode="singleTop"`), otwierająca wskazaną książkę bezpośrednio w `ReaderScreen`.
   - Sekcja **„Widżety Ekranu Głównego (4×2 i 2×2)”** w `Ustawienia -> Wygląd` z podglądem `PixelWidgetRenderer.renderCompanionBitmap` i przyciskami przypięcia (`LibrariumWidgets.requestPinWidget`), oraz automatyczne odświeżanie `LibrariumWidgets.refreshAll(context)` przy zapisie postępu, zmianie motywu/skórki, zmianie towarzysza i ukończeniu tomu.
2. **Księga Postaci — *Dramatis Personae* (`LibraryDb.kt`, `DramatisPersonaeDialog.kt`, `ReaderScreen.kt`, `LibraryOrganizer.kt`, `MainActivity.kt`):**
   - Migracja SQLite **v10 → v11**: tabela `book_characters` + indeks `idx_book_characters_book`, model `BookCharacterEntry`, metody `charactersForBook`, `upsertCharacter`, `deleteCharacter`, `characterCountForBook`, `allCharactersSnapshot` oraz kaskadowe usuwanie przy usunięciu książki (`deleteBook`).
   - Okno `DramatisPersonaeDialog` / `DramatisPersonaePanel` / `CharacterEditorDialog` z 4 kategoriami (*Postać*, *Frakcja*, *Miejsce*, *Artefakt*), pikselowymi herbami 12×12 w 8 kolorach RPG, wyszukiwarką, filtrowaniem oraz edycją rozdziału pierwszego pojawienia.
   - Integracja w **Czytniku** (akcja **„Postacie”** + przycisk **„+ Postać”** na dolnym pasku zaznaczenia EPUB przekazujący `prefillName`) oraz w **`BookOrganizerDialog`** (akcja **„Postacie”** przy książce na półce).
3. **Tryb Skupienia: Bionic Reading EPUB i Linijka Czytania EPUB/PDF (`ReadingFocusTools.kt`, `ReadingRulerOverlay.kt`, `ReaderScreen.kt`, `SettingsStudio.kt`):**
   - Deterministyczny procesor HTML `BionicHtmlProcessor.apply` (`Wył.` / `Lekki` / `Średni` / `Mocny`) z obsługą polskich znaków diakrytycznych, pomijaniem `head`/`script`/`style`/`code`/`pre`/`svg`, komentarzy, atrybutów i encji HTML, zintegrowany w pipeline EPUB (`marker` z zachowaniem `restoreScroll`).
   - Nakładka `ReadingRulerOverlay` nad obszarem treści EPUB i PDF (przyciemnione pasy `25..75%`, przezroczysta szczelina `48..140 dp`, boczny pikselowy uchwyt pionowy nieblokujący zaznaczania tekstu ani stref dotykowych).
   - Panel `FocusToolsSheetSection` pod akcją **„Skupienie”** w czytniku, w oknie typografii EPUB oraz w `Ustawienia -> Czytanie`, z zapisem w `ReadingFocusPrefs`.
4. **Karta Bohatera 16-bit PNG `1080×1350` (`PixelHeroCardExporter.kt`, `HeroCardDialog.kt`, `ReadingClubPanel.kt`, `SettingsStudio.kt`, `MainActivity.kt`, `res/xml/file_paths.xml`):**
   - Renderowanie `1080×1350` PNG z ditherem Bayera 2×2, podwójną schodkową złotą ramką dla 4 `AppUiSkin`, przydomkiem (`HeroProfilePrefs`, limit 28 znaków), poziomem `LVL X`, rangą, portretem towarzysza z ekwipunkiem/ewolucją/aurą, 4 paskami atrybutów (`WIS/STA/FOC/ERU`), kaflami statystyk i 4 pieczęciami Bestiariusza Bossów.
   - Modal `HeroCardDialog` z podglądem 4:5, edycją przydomka, udostępnianiem `ACTION_SEND` (`image/png`) przez `FileProvider` (`shared_hero_cards/`) i zapisem `CreateDocument("image/png")`; dostępny z **Klubu RPG** (`ReadingClubPanel` / `ReadingClubScreen`) i **`Ustawienia -> Statystyki`**.
5. **Backup JSON v9, Wersjonowanie i Zestaw Bazowy `edition50`:**
   - Wersja manifestu `LibraryBackup` podbita z `8` na **`9`** (akceptuje `1..9`): eksport i scalanie `book_characters` (mapowanie `book_id` + bezpieczna deduplikacja) oraz `hero_profile` + test round-trip v9 w `LibraryBackupTest.kt`.
   - Podbicie wersji do `versionCode = 50`, `versionName = "0.50.0-jubilee-flagship"`, `LIBRARIUM • v0.50` (`EditorialChrome.kt`, `PixelUiSkinTest.kt`), stopka `"Librarium 0.50 · Jubileuszowa Edycja"` (`SettingsStudio.kt`), `scripts/verify_visual.py`, `app/src/test/snapshots/edition50/` (`edition50.sha256`) oraz deterministyczne `ReadingGame.fixedHourOfDayForTests` w testach Roborazzi (odporność na strefę UTC na CI).
6. **Prezentacja GitHub i nowa 16-bitowa ikona aplikacji (`ic_logo.xml`, `README.md`, `docs/`):**
   - Zastąpiono starą wektorową ikonę z pasków spójną 16-bitową ikoną RPG grimoire (`app/src/main/res/drawable/ic_logo.xml`) oraz wygenerowano `docs/assets/librarium-icon-512.png`, baner `docs/assets/github-banner.png` (`1280×640`) i galerię natywnych zrzutów `docs/screenshots/*.png`.
   - Przepisano główny `README.md` pod `v0.50.0-jubilee-flagship`, połączono PR #26 do `main` i opublikowano GitHub Release `v0.50.0`.

### Zweryfikowana jakość (`11.12.2026`, lokalny build Windows)
- `gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:recordRoborazziDebug`: **BUILD SUCCESSFUL**
- Testy jednostkowe JVM / Robolectric: **62 pliki XML, 252 testy — 252 PASS**, `0` failures, `0` errors, `0` skipped
- Android Lint (`lint-results-debug.xml`): **0 błędów, 0 ostrzeżeń** (`LINT issues: 0`) oraz **0 ostrzeżeń kompilatora Kotlin**
- Roborazzi (`scripts/verify_visual.py` + `edition50.sha256`): **15/15 PASS** (20 wygenerowanych plików PNG, zestaw `edition50/` zweryfikowany wizualnie)
- APK debug (`app/build/outputs/apk/debug/app-debug.apk`): **67 268 284 B**, SHA-256 `c1880382cd37b45aa472909973662060546b4dd09207f0938982efb6996daf83`, `apksigner verify`: **Verifies** (v2 scheme, `CN=Android Debug`, cert SHA-256 `891b599e78b4bb53ef0bdada4d459432081021f237d7064d69510faab463b170`)

### Elementy `NOT TESTED`
- Fizyczny tablet ~13″ i telefon (przypinanie widżetów `4×2` / `2×2` na launcherze i powrót do księgi przez `EXTRA_WIDGET_BOOK_ID`, płynność linijki czytania nad WebView/PDF, Bionic Reading na realnych plikach EPUB, Księga Postaci `+ Postać` z zaznaczenia EPUB, eksport/udostępnianie Karty Bohatera PNG `1080×1350`, ewolucja towarzysza, wyprawy, okładki 16-bit i dźwięki `AudioTrack`).
- Żywe logowanie do Z-Library, pobieranie z kluczem członkowskim Anna’s Archive, pomiary luster w sieci na żywo i bramki Cloudflare.
- Żywa synchronizacja WebDAV z serwerem, migracja SQLite `v10 -> v11` i przywracanie backupu v9 z danymi produkcyjnymi na urządzeniu oraz podpis release keystore.

## 0.49.0-evolution-expedition — Ewolucja Towarzysza 2.0, Wyprawy Czytelnicze, Okładki 16-bit SNES/GBA, Bestiariusz 4 Bossów i Zdarzenie w Sanktuarium (07.12.2026)

### Najważniejsze nowości (`versionCode = 49`)
1. **Ewolucja Towarzysza 2.0 i System Więzi (`CompanionEvolution.kt`, `PremiumMascotArt.kt`, `ReadingCompanion.kt`, `CompanionGallery.kt`, `ReadingClubPanel.kt`, `MainActivity.kt`):**
   - 3 stadia ewolucji per chowaniec oparte o punkty więzi (`bondXp`): **Stadium I** (`0 XP` — *Młody Chowaniec*), **Stadium II** (`120 XP` — *Strażnik Ksiąg*, premia `+10%` do łupów z wypraw) oraz **Stadium III** (`360 XP` — *Astralny Mistrz*).
   - Automatyczne naliczanie więzi (`CompanionEvolution.awardBondXp`) za czytane minuty (`+2 XP/min`), ukończone rozdziały (`+6 XP`), sesje Focus (`+2 XP/min`), ukończenie tomu (`+25 XP`), głaskanie (`+4 XP`), karmienie (`+6/+4 XP`), dzienny dar (`+10 XP`), wyprawy czytelnicze i zdarzenia w Sanktuarium.
   - Warstwa pixel-art 32×32 (`evolutionStageLayer` w `PremiumMascotArt.kt` i nakładka `CompanionEvolutionStageOverlay`) na portrecie towarzysza, pasek więzi `PixelSegmentedProgress` oraz przełącznik odblokowanych form `I / II / III` (`setDisplayStage`) w Bestiariuszu `CompanionGallery`.
2. **Wyprawy Czytelnicze w Czytniku (`ReadingExpedition.kt`, `ExpeditionHudBar.kt`, `ReaderScreen.kt`):**
   - 4 presety wypraw focusowych: **15 min · Zwiad**, **25 min · Wyprawa**, **45 min · Głęboki Loch** oraz **Do końca rozdziału** (`UNTIL_CHAPTER`).
   - Przycisk **„Wyprawa”** w pasku narzędzi czytnika (oraz w menu overflow) otwierający `ExpeditionPickerDialog`, zarządzanie stanem `activeExpedition` + `pendingExpeditionLoot` i 1-sekundowy ticker w `LaunchedEffect` działający wyłącznie na pierwszym planie (`paused == false`, deterministyczny dla `reducedMotion = true`).
   - Zwijana 1 tapnięciem listwa `ReaderExpeditionStrip` u dołu `ReaderScreen` (nie zasłania tekstu) z kamienną ścieżką lochu i maszerującym chowańcem; po ukończeniu czasu lub rozdziału naliczenie bonusu `+10%` dla stadium `>= 2`, zapis w `ReadingExpeditionStore`, przyznanie Iskier, Więzi i obrażeń Bossa, dźwięk `SfxTone.CHEST_OPEN` oraz modal `ExpeditionChestDialog`.
3. **16-bitowa Pixelizacja Okładek SNES/GBA (`PixelCoverFilter.kt`, `LocalCoverThumbnails.kt`, `MainActivity.kt`, `SettingsStudio.kt`):**
   - Czysto bitmapowy pipeline (`PixelCoverFilter.pixelize16Bit`): skalowanie proporcjonalne, kwantyzacja 8 poziomów RGB z ditherem Bayera 2×2, powiększenie nearest-neighbor (`isFilterBitmap = false`), 3-pasmowy grzbiet księgi i złoto-ciemne nity w narożnikach; bezstratny cache `_px16.png` obok oryginalnego `.jpg`.
   - Kompaktowy 1-tap przełącznik **`16-bit` / `Oryg.` ** w pasku półki biblioteki oraz zsynchronizowany przełącznik **„Okładki 16-bit (SNES/GBA)”** w `Ustawienia -> Wygląd`.
4. **Bestiariusz 4 Bossów & Codzienne Zdarzenie w Sanktuarium (`ReadingGame.kt`, `BossBestiaryArt.kt`, `SanctuaryDailyEvent.kt`, `ReadingClubPanel.kt`):**
   - Dodano 4. Bossa Gildii: **Lewiatan Bezsenności** (*Pożeracz Niedokończonych Rozdziałów*, `480 min`, `120✦`, `100 XP`, min. poz. `6`) oraz pełny katalog `bestiaryCatalog()` ze słabościami, lore, trofeami i licznikiem pokonań `bossDefeatCounts`.
   - W sekcji Bossów w `ReadingClubPanel` zastąpiono stare portrety nowymi sprite'ami 24×24 `BossPixelSprite` i umieszczono poniżej `BossBestiarySection`.
   - Codzienne zdarzenie `SanctuaryDailyEventCard` (3 archetypy rotowane przez `epochDay % 3`: *Wędrowny Kupiec Zwojów*, *Tajemnicza Skrzynia Run*, *Zagadka Mędrca*) w sekcji Sanktuarium z blokadą 1×/dzień, nagrodami Iskier, Więzi i obrażeń Bossów oraz dźwiękiem `SfxTone.GIFT_CHIME`.
5. **Backup JSON v8, Wersjonowanie i Podpora Wizualna `edition49`:**
   - Wersja manifestu `LibraryBackup` podbita z `7` na **`8`** (akceptuje `1..8`), z eksportem i bezpiecznym scalaniem (`max`) dla `companion_evolution`, `reading_expeditions`, `sanctuary_events` i `library_view` oraz nowymi testami round-trip v8 w `LibraryBackupTest.kt`.
   - Wersja aplikacji podbita do `versionCode = 49`, `versionName = "0.49.0-evolution-expedition"`, etykiety `LIBRARIUM • v0.49` oraz stopka `"Librarium 0.49 · Ewolucja i Wyprawa"`.
   - Zaktualizowano `scripts/verify_visual.py` oraz zestaw bazowy `app/src/test/snapshots/edition49/` (`edition49.sha256`).

### Zweryfikowana jakość (`07.12.2026`, lokalny build Windows)
- `gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:recordRoborazziDebug`: **BUILD SUCCESSFUL**
- Testy jednostkowe JVM / Robolectric: **58 zestawów XML, 228 testów — 228 PASS**, `0` failures, `0` errors, `0` skipped
- Android Lint (`lint-results-debug.xml`): **0 błędów, 0 ostrzeżeń** (`LINT issues: 0`) oraz **0 ostrzeżeń kompilatora Kotlin**
- Roborazzi (`scripts/verify_visual.py` + `edition49.sha256`): **15/15 PASS** (20 wygenerowanych plików PNG, zestaw `edition49/` przejrzany wzrokowo)
- APK debug (`app/build/outputs/apk/debug/app-debug.apk`): **65 527 809 B**, SHA-256 `55d071a434d8b13d38f1f5f7e98e6d5b227a38002d989a646b97ed6c0f9479a3`, `apksigner verify`: **Verifies** (v2 scheme, `CN=Android Debug`, cert SHA-256 `891b599e78b4bb53ef0bdada4d459432081021f237d7064d69510faab463b170`)

### Elementy `NOT TESTED`
- Fizyczny tablet ~13″ i telefon (ewolucja towarzysza I/II/III i nakładki na ekranie, wyprawy czytelnicze i `ExpeditionChestDialog` na żywo w czytniku, pixelizacja okładek 16-bit na realnych plikach EPUB/PDF/CBZ i przełącznik `16-bit`/`Oryg.`, Codzienne Zdarzenie w Sanktuarium, Bestiariusz 4 Bossów, dźwięki `AudioTrack` w `PixelSfxEngine`).
- Żywe logowanie do Z-Library, pobieranie z kluczem członkowskim Anna’s Archive, pomiary luster w sieci na żywo i bramki Cloudflare.
- Żywa synchronizacja WebDAV z serwerem, przywracanie backupu v8 z danymi produkcyjnymi na tablecie oraz podpis release keystore.

## 0.48.0-alchemy-chronicle — Pracownia Alchemii RPG, Dźwięki 8-bit Chiptune SFX, Kronika Tomów, Karty Cytatów PNG i Katalogi 3.0 (20.11.2026)

### Najważniejsze nowości (`versionCode = 48`)
1. **Pracownia Alchemii RPG & Aktywne Buffy w HUD (`ReadingAlchemy.kt`, `ReadingClubPanel.kt`, `MainActivity.kt`, `EditorialChrome.kt`):**
   - 4 eliksiry i zwoje kupowane za Iskry (`✦`): **Tarcza Serii** (`25✦`, chroni passę dni przed 1 dniem przerwy), **Eliksir 2× XP** (`30✦`, `2×` minut XP przez 60 min), **Zwój +50% Iskier** (`20✦`, `+50%✦` na 3 ukończone rozdziały/zadania) oraz **Ostrze na Bossów** (`25✦`, `2×` obrażenia Bossom Gildii przez 24h).
   - Sekcja **Pracownia Alchemii** w `Klub RPG` (`ReadingClubPanel.kt`) z natychmiastowym warzeniem eliksirów i podglądem aktywnych efektów.
   - Zintegrowano aktywne odznaki buffów w górnym pasku drużyny (`PixelRpgPartyHudBar` -> `activeBuffs`), mnożnik `xpMultiplier` oraz tarczę serii przy księgowaniu lektury w `MainActivity.kt`, premię `+50%✦` przy rozdziałach/nagrodach i `bossDamageMultiplier` przy atakach na Bossów w `ReadingClubPanel.kt`.
2. **8-bit Chiptune SFX Syntezator Audio (`PixelSfxEngine.kt`, `SettingsStudio.kt`, `ReaderScreen.kt`, `MainActivity.kt`, `ReadingClubPanel.kt`):**
   - Deterministyczny syntezator PCM (`synthesizeTone` bez zależności sprzętowych w testach JVM + nieblokujące odtwarzanie przez `AudioTrack`) z 8 tonami: `CLICK`, `PET_PURR`, `GIFT_CHIME`, `BREW_POTION`, `CHEST_OPEN`, `CHAPTER_DONE`, `BOOK_VICTORY`, `LEVEL_UP`.
   - Przełącznik **`Dźwięki interfejsu 8-bit (Chiptune SFX)`** oraz przycisk próbki dźwięku w `Ustawienia -> Czytanie`, a także dźwięki przy głaskaniu pupila, odbiorze daru, warzeniu eliksiru, otwarciu skrzyni, ukończeniu rozdziału, ukończeniu tomu i awansie poziomu.
3. **Kronika Ukończonych Tomów & Oceny Kryształów (`LibraryDb.kt`, `BookCompletionDialog.kt`, `SettingsStudio.kt`, `MainActivity.kt`, `ReaderScreen.kt`):**
   - Migracja SQLite **v9 → v10**: tabele **`book_reviews`** (`book_id`, `rating` `1..5`, `review`, `finished_at`) oraz **`catalog_wishlist`** (`id`, `title`, `author`, `notes`, `created_at`) plus `LibraryDb.findDuplicateBook(...)`.
   - Ekran celebracji **`BookCompletionDialog`** wyzwalany po oznaczeniu książki jako `Przeczytane` (z organizera tomu, akcji zbiorczych biblioteki lub przycisku `"Ukończ tom ✓"` na końcu książki w `ReaderScreen`) z wyborem `1–5` pikselowych kryształów i wpisem recenzji do **Kroniki Czytelniczej**.
   - Widok **Kronika czytelnicza** w `Ustawienia -> Statystyki` (`ReaderChroniclePanel`) z otwieraniem tomu i edycją wpisu, odznaki kryształów na półkach biblioteki (`PixelLibraryRatingBadge` i gwiazdka na grzbiecie) oraz rozbudowa **LibraryBackup v7** (eksport i scalanie `book_reviews`, `catalog_wishlist` oraz stanu `ReadingAlchemy`).
4. **Karty Cytatów PNG 1080×1350 (`PixelQuoteCardExporter.kt`, `LibraryOrganizer.kt`, `ReaderScreen.kt`, `MainActivity.kt`):**
   - Renderowanie pikselowych kart cytatów `1080×1350` PNG (`renderQuoteCardBitmap`, `exportPngBytes`) dopasowanych do wszystkich 4 Światów RPG (`AppUiSkin`) z Bayer 4×4 ditherem, portretem chowańca i metadanymi księgi.
   - Akcje **"Karta PNG"** / udostępniania w `BookOrganizerDialog`, `NotesJournalDialog` (udostępnienie natywne przez `FileProvider` lub zapis przez `ActivityResultContracts.CreateDocument("image/png")`) oraz panelu notatek wewnątrz `ReaderScreen`.
5. **Katalogi 3.0 — Duplikaty, Poszukiwane Zwoje i Historia Szukania (`DiscoverScreen` w `MainActivity.kt`, `LibraryDb.kt`):**
   - Szmaragdowa pieczęć **`✓ MASZ NA PÓŁCE`** przy wykryciu dopasowania tytułu/autora w lokalnej bibliotece.
   - Rozwijana lista życzeń **"Poszukiwane Zwoje"** (`catalog_wishlist` w SQLite v10) z dodawaniem z wyników katalogu (`+ Lista życzeń`) lub ręcznie oraz 1-tap wyszukiwaniem `"Szukaj"`.
   - Trwała lista do **8 ostatnich zapytań** (`catalog_prefs`) jako klikalne pigułki `PixelRpgChip` pod wyszukiwarką katalogów.
6. **Aktualizacja Retencji Artefaktów CI & Podpory Wizualnej:**
   - Wersja aplikacji podbita do `versionCode = 48`, `versionName = "0.48.0-alchemy-chronicle"`, etykieta `LIBRARIUM • v0.48`.
   - Ustawiono `retention-days: 3` dla uploadów artefaktów w `.github/workflows/*.yml`, aby zapobiec wyczerpaniu limitu miejsca na GitHub Actions.
   - Zaktualizowano `scripts/verify_visual.py` oraz zestaw bazowy `app/src/test/snapshots/edition48/` (`edition48.sha256`).

### Zweryfikowana jakość (`20.11.2026`, lokalny build Windows)
- `gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:recordRoborazziDebug`: **BUILD SUCCESSFUL**
- Testy jednostkowe JVM / Robolectric: **54 zestawy XML, 207 testów — 207 PASS**, `0` failures, `0` errors, `0` skipped
- Android Lint (`lint-results-debug.xml`): **0 błędów, 0 ostrzeżeń** oraz **0 ostrzeżeń kompilatora Kotlin**
- Roborazzi (`scripts/verify_visual.py` + `edition48.sha256`): **15/15 PASS** (20 wygenerowanych plików PNG)
- APK debug (`app/build/outputs/apk/debug/app-debug.apk`): **65 484 369 B**, SHA-256 `a8b81372388354e70cbacf2f0f76a4defabbd86a7be8422957861b5dec8e6c96`, `apksigner verify`: **Verifies** (v2 scheme, `CN=Android Debug`, cert SHA-256 `891b599e78b4bb53ef0bdada4d459432081021f237d7064d69510faab463b170`)

### Elementy `NOT TESTED`
- Fizyczny tablet ~13″ i telefon (dźwięki `AudioTrack` w `PixelSfxEngine`, `BookCompletionDialog` po ukończeniu tomu, zapis/udostępnianie PNG kart cytatów przez `FileProvider`/SAF, lista „Poszukiwane Zwoje” na urządzeniu, długie sesje w 4 światach RPG).
- Żywe logowanie do Z-Library, pobieranie z kluczem członkowskim Anna’s Archive, pomiary luster w sieci na żywo i bramki Cloudflare.
- Żywa synchronizacja WebDAV z serwerem, migracja SQLite `v9 -> v10` z danymi produkcyjnymi na tablecie oraz podpis release keystore.

## 0.47.0-companion-sanctuary — Wielka Scena Sanktuarium Chowańca, Mapa 6 Krain, Atrybuty Bohatera i Pieczęcie Ksiąg (17.11.2026)

### Najważniejsze funkcje i ulepszenia
- **3-krotnie Powiększona Ekspozycja Chowańca w Całej Aplikacji (`MainActivity`, `EditorialChrome`, `ReadingCompanion`, `ReadingClubPanel`, `ReaderScreen`):**
  - **Biurko Skryby (`ContinueReadingCard`):** zwiększona wysokość karty (`min 288.dp` tablet / `258.dp` telefon) z **Wielką Sceną Sanktuarium Chowańca (`126.dp` tablet, `96.dp` telefon)** tuż obok okładki otwartej księgi, ze złotą ramką dębowo-mosiężną, założonym akcesorium (`ReadingGame.equippedAccessory`) i aurą (`PixelAuraCanvas`), rekwizytami aktywności (`PixelPetActivityProps` — księga, parująca herbata, kryształ ewolucji od II stopnia), dymkiem dialogowym `PixelSpeechBubble`, etykietą ewolucji oraz klikalnym przyciskiem **`[!] Dar (+10✦)`** gdy dostępny jest codzienny prezent.
  - **Rozbudowany Pasek Towarzysza (`CompanionMiniBar`):** powiększony portret **`96.dp` (tablet) / `78.dp` (telefon)** z tytułem ewolucji, kontekstowym dymkiem dialogowym oraz szybkimi akcjami: **`Głaszcz`**, **`Zmień kapelusz`**, **`[!] Dar`** oraz **`Klub RPG`**.
  - **Strażnik Czytelni (`EditorialChrome`):** górny Pasek Drużyny RPG (`PixelRpgPartyHudBar`) powiększony do `54.dp`, a w dolnym boksie nawigacji osadzony **Strażnik Czytelni (`92.dp`)** ze złotą ramką, serduszkami nastroju, tytułem ewolucji i tabliczką `LIBRARIUM • v0.47`.
  - **Karta Towarzysza (`ReadingCompanionCard`):** powiększona do **`152.dp`** z pełnymi rekwizytami aktywności i dymkiem dialogowym.
  - **Klub RPG (`ReadingClubPanel`):** powiększone Sanktuarium `64×36` (`215.dp` skrót, `320.dp`/`240.dp` dialog, `330.dp`/`250.dp` ekran pełny) z **`~1.65×`** skalą pupila, przymierzalnią **`PetTryOnStrip`** (`Zmień kapelusz`, `Zmień aurę`, **`Zbliżenie 2×`**) oraz przyciskiem **`[!] Dar Chowańca`**.
  - **Gzyms Towarzysza Czytania (`ReaderScreen` -> `BookmarkMiniPetRibbon`):** powiększony z `34.dp` do **`76.dp`** na rzeźbionym dębowo-złotym gzymsie z pełnym ekwipunkiem, odznaką ewolucji (`I · CHOWANIEC` / `II · STRAŻNIK` / `III · MISTRZ`) i dymkiem przy ukończeniu rozdziału lub drzemce `Zzz` (z zachowaniem przełącznika `Tryb 100% Skupienia`).
- **Ewolucje I–III, Kontekstowe Dialogi i Codzienny Dar Chowańca (`ReadingGame`, `LibraryBackup`):**
  - 3 etapy ewolucji (`petEvolutionStage`/`petEvolutionTitle`: `I · Młody Chowaniec`, `II · Strażnik Ksiąg`, `III · Astralny Mistrz`), kontekstowe kwestie `petDialogueLine` reagujące na tytuł książki, porę dnia, nastrój i serię oraz codzienny **`claimDailyPetGift`** (`+10✦` i `+10 min XP` raz dziennie, zapisywane w kopii `LibraryBackup` v6).
- **Mapa 6 Krain Czytelnika & Karta 4 Atrybutów Bohatera (`ReadingGame`, `ReadingClubPanel`, `ReadingDashboard`, `SettingsStudio`):**
  - **Mapa Krainy Czytelnika (`ReadingWorldMapCard`):** 6 odblokowywanych krain (*Przystań Nowicjusza*, *Szepczący Las*, *Biblioteka Mgieł*, *Wieża Alchemika*, *Cytadela Grimuarów*, *Archiwum Astralne*) z wędrującym pupilem i skrzyniami skarbów (`[Skrzynia]` dające bonusowe Iskry ✦).
  - **Karta Atrybutów Bohatera (`HeroAttributesCard`):** 4 statystyki RPG `1..99` wyliczane z historii lektury — **Mądrość (`WIS`)**, **Wytrwałość (`STA`)**, **Skupienie (`FOC`)** i **Erudycja (`ERU`)** z premią `+X% Iskier`. Osadzone zarówno w `Klub RPG -> Zadania`, jak i w `Ustawienia -> Statystyki` (`HeroAndWorldMapDashboardSection`).
- **Pieczęcie Woskowe, Paski Postępu i Odznaki `+XP` na Kartach Książek (`MainActivity`):**
  - 16-bitowa pikselowa pieczęć woskowa (`PixelWaxSeal` `Canvas`, `18.dp`) w kolorze statusu (szkarłatna `Czytam`, królewskie złoto `Przeczytane`, szmaragdowa `W kolejce`), segmentowy pasek postępu tomu (`PixelSegmentedProgress`) oraz plakietka `XP` na widokach `BOOKSHELF_LEDGE`, `PIXEL_SPINES` i `GRIMOIRE_LIST`.
- **Integracja Zewnętrznych Materiałów Projektowych:**
  - Referencje projektowe zsynchronizowane z tablicą **Figma FigJam** (`https://www.figma.com/board/oKhbdozaxF1BtvUoxKKnP1`) i prezentacją **Canva Showcase** (`https://canva.link/y77mbxm6eusvj4f`).

### Zweryfikowano automatycznie (build lokalny Windows: Temurin JDK 17, Gradle 8.11.1, Android SDK 35)
- `gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:recordRoborazziDebug`: `BUILD SUCCESSFUL`.
- Testy jednostkowe JVM/Robolectric: **51 zestawów XML, 190 testów — 190 PASS, 0 błędów, 0 niepowodzeń, 0 pominiętych**.
- Android Lint: **0 błędów, 0 ostrzeżeń** (`lint-results-debug.xml`: 0 issues) oraz **0 ostrzeżeń kompilatora Kotlin**.
- Roborazzi (`scripts/verify_visual.py` + `edition47.sha256`): **15/15 PASS** (20 wygenerowanych plików PNG, wszystkie 15 bazowych ekranów zweryfikowane SHA-256 i przejrzane wzrokowo).
- APK (`app-debug.apk`): **66 429 219 B**, SHA-256 `d3bb27ba5d0feb1cd664b2aa12cee3d4ba95b9662bb101877ccc4e2a68dc89ae`, podpis `Android Debug` APK Signature Scheme v2 (`Verifies`, cert SHA-256 `891b599e78b4bb53ef0bdada4d459432081021f237d7064d69510faab463b170`).

### Nadal nieprzetestowane (`NOT TESTED`)
- Fizyczny tablet ~13″ i telefon (długie sesje czytania z odtwarzaniem dźwięku tła `AudioTrack`, przełączanie 4 światów RPG i 3 trybów półek, klikanie przypisów dolnych EPUB w `WebView`, Gzyms Towarzysza `76dp` w `ReaderScreen`, gesty 3×3, klawisze głośności/Bluetooth, płynność trybu `Zbliżenie 2×` i aur 32×32).
- Rzeczywiste logowanie do konta Z-Library, pobieranie z kluczem członkowskim Anna’s Archive, pomiary opóźnień luster w sieci na żywo oraz omijanie bramek anty-botowych.
- Rzeczywista synchronizacja WebDAV z serwerem, migracja danych przy aktualizacji na żywo oraz produkcyjny podpis release keystore.

## 0.46.0-true-pixel-rpg — 100% Spójny Interfejs 16-bit Pixel-Art RPG w Całej Aplikacji (16.11.2026)

### Najważniejsze funkcje i ulepszenia
- **Jednolity Świat 16-bit RPG bez bieli `#FFFFFF` i gładkich kart Material 3 (`LibrariumTheme`, `PixelUiSkin`, `EditorialChrome`):**
  - Zastąpiono wszystkie sterylne tła `#FFFFFF` / `#F3F5F9` w **4 pełnych światach RPG** (`PIXEL_GRIMOIRE`: Gildia Skrybów / Nocne Sanktuarium Maga, `COZY_PIXEL_WOOD`: Dębowa Tawerna 16-bit, `RETRO_EINK_DITHER`: Karmazynowy Grimuar, `CLASSIC_EDITORIAL`: Las Elfickich Kronik) oraz w paletach kolekcjonerskich `1..11`.
  - Wszystkie 5 slotów `Shapes` ustawiono na ostre krawędzie `0.dp`, a wszystkie 15 slotów `Typography` na `FontFamily.Monospace`.
  - Rozszerzono katalog ikon `PixelIcon16` do **35 unikalnych siatek 16×16** oraz wdrożono pikselową czcionkę bitmapową 5×7 **`PixelBitmapText`** z pełnym wsparciem polskich znaków `ĄĆĘŁŃÓŚŹŻ`.
  - Wprowadzono komplet autorskich kontrolek 16-bit: **`PixelRpgButton`** (3D fazowany ze złotymi nitami), **`PixelRpgIconButton`**, **`PixelRpgChip`** (runiczne plakietki), **`PixelRpgSlider`** (cegiełkowy pasek z przyciskami `[-]`/`[+]` i złotym kryształem), **`PixelRpgSwitch`** (dźwignia `[WŁ]`/`[WYŁ]`), **`PixelRpgSearchBar`**, **`PixelRpgTextField`** oraz tło **`PixelScreenBackdrop`** z ditheringiem Bayera 4×4 i złotymi narożnikami.
  - Dodano stały górny pasek drużyny **`PixelRpgPartyHudBar`** (portret aktywnego towarzysza, poziom/ranga, serduszka nastroju `ReadingGame.petCareState`, segmentowe paski `EXP` i `MANA`, saldo Iskier `✦` i płomień serii) oraz dębowo-mosiężną kolumnę/dok nawigacji z płonącą pochodnią (`PixelIconKind.FIRE`) i plakietką `LIBRARIUM • v0.46`.
- **Drewniany Regał Skryby, Biurko Skryby z Kałamarzem i Gildia Poszukiwaczy Zwojów (`MainActivity`, `ReadingDashboard`):**
  - **Biurko Skryby** (`ContinueReadingCard`): ciemny dębowy blat ze słojami drewna, świeca zapalająca się w dniu lektury, pikselowy kałamarz z piórem (`PixelInkwellAndQuill`), portret pupila, proceduralna okładka, segmentowy pasek postępu oraz złoty przycisk 3D `Czytaj dalej`.
  - **Drewniany Regał Skryby** (`LibraryScreen`): brak kart `Material 3`/`RoundedCornerShape`/`Icons.Rounded.*`; wyszukiwanie przez `PixelRpgSearchBar`, filtry przez `PixelRpgChip`, okładki na dębowych belkach z mosiężną tabliczką (`PixelOakShelfLedge`), pikselowy checkbox, tryby *Półki 16-bit* / *Grzbiety* / *Lista* oraz modale `PixelRpgModalDialog`.
  - **Gildia Poszukiwaczy Zwojów** (`DiscoverScreen` & `DownloadsScreen`): wyszukiwarka katalogów z diodami LED kondycji luster (`PixelMirrorHealthPlaque`), kartami wyników na `PixelPanelSurface` oraz kolejką pobrań z `PixelSegmentedProgress`.
  - **Pikselowy Dashboard** (`ReadingDashboard`): 7-dniowy wykres rytmu z ditheringiem kolumn, 365-dniowa kwadratowa heatmapa aktywności oraz roczne wyzwanie z `PixelRpgChip` i `PixelSegmentedProgress`.
- **Bestiariusz 16-bit, Tablica Gildii, Bossowie i Kuźnia Skryby (`CompanionGallery`, `ReadingClubPanel`, `ReadingLevelCelebration`, `ReadingCompanion`, `SettingsStudio`, `SourceAccountPanels`, `LibraryOrganizer`, `ReaderScreen`):**
  - **Bestiariusz 16-bit** (`CompanionGallery`): ditherowane tła Bayer 4×4, kwadratowe pikselowe gwiazdy oraz maski zamknięcia z ikoną `LOCK`.
  - **Klub RPG i Tablica Gildii** (`ReadingClubPanel`, `ReadingLevelCelebration`): zadania na drewnianej tablicy, portrety pixel-art **3 Bossów Gildii** (`PixelBossPortrait`) z segmentowymi paskami HP, Bazar Gildii oraz złoty zwój awansu poziomu.
  - **Kuźnia Skryby i Pikselowy HUD Czytnika** (`SettingsStudio`, `SourceAccountPanels`, `LibraryOrganizer`, `ReaderScreen`): otwarty Kodeks na drewnianym pulpicie w podglądzie typografii, runiczne próbniki kolorów `PixelColorRuneSwatch`, pikselowe panele kont Z-Library/Anna’s Archive, modale organizera oraz pikselowy HUD i okna dialogowe Czytnika (przy zachowaniu czystego papieru lektury).

### Zweryfikowano automatycznie (build lokalny Windows: Temurin JDK 17, Gradle 8.11.1, Android SDK 35)
- `gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:recordRoborazziDebug`: `BUILD SUCCESSFUL`.
- Testy jednostkowe JVM/Robolectric: **51 zestawów XML, 183 testy — 183 PASS, 0 błędów, 0 niepowodzeń, 0 pominiętych**.
- Android Lint: **0 błędów, 0 ostrzeżeń** (`lint-results-debug.xml`: 0 issues) oraz **0 ostrzeżeń kompilatora Kotlin**.
- Roborazzi (`scripts/verify_visual.py` + `edition46.sha256`): **15/15 PASS** (20 wygenerowanych plików PNG, wszystkie 15 bazowych ekranów zweryfikowane SHA-256 i przejrzane wzrokowo).
- APK (`app-debug.apk`): **65 084 989 B**, SHA-256 `334a9b9f8efe6fd1630356809c1eca1b28ee63a6d300b08c07104109f501375b`, podpis `Android Debug` APK Signature Scheme v2 (`Verifies`, cert SHA-256 `891b599e78b4bb53ef0bdada4d459432081021f237d7064d69510faab463b170`).

### Nadal nieprzetestowane (`NOT TESTED`)
- Fizyczny tablet ~13″ i telefon (długie sesje czytania z odtwarzaniem dźwięku tła `AudioTrack`, przełączanie wszystkich 4 światów RPG i 3 trybów półek, klikanie przypisów dolnych EPUB w `WebView`, gesty 3×3, klawisze głośności/Bluetooth, płynność animacji reliktów 64×36 i aur 32×32).
- Rzeczywiste logowanie do konta Z-Library, pobieranie z kluczem członkowskim Anna’s Archive, pomiary opóźnień luster w sieci na żywo oraz omijanie bramek anty-botowych.
- Rzeczywista synchronizacja WebDAV z serwerem oraz aktualizacja istniejącej instalacji przy użyciu produkcyjnego keystore.

## 0.45.0-pixel-grimoire — Silnik skórek 16-bit, Półki Grimuaru, Bazar Skryby i Czytnik Pro (16.11.2026)

### Najważniejsze funkcje i ulepszenia
- **Silnik Skórek Pixel-Art UI i Nawigacja 16×16 (`PixelUiSkin`, `LibrariumTheme`, `EditorialChrome`, `SettingsStudio`):**
  - 4 wybieralne skórki interfejsu (`AppUiSkin`, trwałe w `UiSkinStore`): **Pixel Grimoire 16-bit** (`PIXEL_GRIMOIRE`, domyślna), **Drewniana Biblioteczka** (`COZY_PIXEL_WOOD` — dębowe gzymsy i mosiężne okucia), **Retro Dither E-Ink** (`RETRO_EINK_DITHER` — wysoki kontrast i tekstura Bayer 4×4) oraz **Klasyczny Wydawniczy** (`CLASSIC_EDITORIAL` — gładkie karty Material 3).
  - Ręcznie pikselowany zestaw **16 ikon `PixelIcon16`** (16×16 `Canvas`), ramki 9-slice `PixelPanelSurface` z twardym cieniem 2 dp, segmentowe paski postępu `PixelSegmentedProgress`, wzorek dither `PixelDitherBackdrop` oraz 6 proceduralnych okładek `ProceduralPixelBookCover` z szytym grzbietem i herbem 16×16.
  - Przełącznik **„Skórka interfejsu (UI Skin)”** w `Ustawienia -> Wygląd`.
- **Biurko Skryby, 3 Tryby Półek i Ramki w Całej Aplikacji (`MainActivity`, `ReadingDashboard`):**
  - Nowe **Biurko Skryby** (`ContinueReadingCard`): dębowy blat z mosiężną tabliczką, płonąca lub zgaszona świeca 16×16 (`todaySeconds > 0`), miniatura aktywnego pupila przy okładce oraz segmentowy pasek postępu.
  - 3 tryby widoku księgozbioru (`ShelfDisplayMode` zapisywane w `library_view["shelfMode"]`): **Półki 16-bit** (`BOOKSHELF_LEDGE` z zakładką wystającą u góry i dębową półką pod kartą), **Grzbiety** (`PIXEL_SPINES` — stojące grzbiety `38–62 dp` ze złotymi paskami, pionowym tytułem, tagiem tomu `#1`, formatem i opcją długiego przytrzymania/kropki) oraz **Lista** (`GRIMOIRE_LIST`).
  - Ramki `PixelPanelSurface` i segmenty postępu zastosowane także w `CompanionMiniBar`, `DiscoverScreen`, `CatalogBookDetailsDialog`, `DownloadsScreen`, `ReadingRhythmPanel`, `RecentBooksShelf`, `YearlyReadingHeatmap` (kwadratowe komórki 365 dni) i `AnnualReadingChallengeCard`.
- **Czytnik Pro — Przypisy EPUB, Leksykon Offline 160 haseł, Ramki Strony i Mini-Pupil (`EpubFootnoteExtractor`, `BuiltinOfflineLexicon`, `LibraryDb`, `ReaderScreen`):**
  - **Przypisy dolne Popup (`EpubFootnoteExtractor`):** parsowanie `epub:type="footnote"`, `role="doc-footnote"`, `<aside>`, `fn*` oraz odnośników `#id`, pigułka `Przypisy (N)` w dolnym pasku czytnika i podgląd w oknie dialogowym bez utraty pozycji strony.
  - **Wbudowany Leksykon Offline (`BuiltinOfflineLexicon`):** 160 haseł literackich, księgarskich, archaicznych i RPG (PL/EN) z normalizacją polskich znaków diakrytycznych i form fleksyjnych (`lookupDictionaryWithBuiltin` sprawdza najpierw własny słownik SQLite z TSV, potem wbudowany leksykon).
  - **Obramowanie strony (`pageFrameMode`: 0 Czysta / 1 Ornamenty Grimuaru / 2 Retro E-Ink)**, **Mini-Pupil na zakładce** (`bookmarkCompanion` z `Zzz` po >45 s bezczynności i iskierkami `✦ ✦` po ukończeniu rozdziału + szybki przełącznik *Tryb 100% Skupienia*) oraz sterowanie dźwiękami tła w czytniku i w `Ustawienia -> Czytanie`.
- **Klub RPG 2.5 — Bazar Reliktów 64×36, Aury 32×32, Tablica Zleceń Gildii, Ambient PCM i Backup v6 (`ReadingGame`, `PremiumMascotArt`, `ReadingClubPanel`, `AmbientSoundscape`, `LibraryBackup`):**
  - 6 kolekcjonerskich reliktów pokoiku w scenie 64×36 (`alchemist_globe`, `astronomer_telescope`, `bonsai_tree`, `pendulum_clock`, `scroll_rack`, `mystic_cauldron`) i 5 aur pupila 32×32 (`PetAura`: Brak, Gwiezdny Pył, Złote Iskry, Krąg Runiczny, Jesienne Liście).
  - **Drewniana Tablica Zleceń Gildii** oraz **3 Bossowie Gildii** (*Golem Rozproszenia*, *Smok Prokrastynacji*, *Arcymag Zapomnienia*), którym każda sesja czytania (`onReadingLogged` i Focus Pomodoro) zadaje obrażenia równe minutom lektury (`recordBossReadingProgress`).
  - Syntezator **Ambient Soundscape PCM 16-bit mono** (`AmbientSoundPreset`: Cisza, Trzaskający kominek, Deszcz o szybę, Nocny wiatr, Zegar wahadłowy + regulacja głośności) z automatycznym zatrzymaniem w `ON_STOP` / `onDispose`.
  - Format kopii zapasowej **`LibraryBackup` v6** z zachowaniem kompatybilności importu `v1–v6`, scalaniem reliktów, aur, postępu bossów i przywracaniem `uiSkin`.

### Zweryfikowano automatycznie (build lokalny Windows: Temurin JDK 17, Gradle 8.11.1, Android SDK 35)
- `gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:recordRoborazziDebug`: `BUILD SUCCESSFUL`.
- Testy jednostkowe JVM/Robolectric: **51 zestawów XML, 180 testów — 180 PASS, 0 błędów, 0 niepowodzeń, 0 pominiętych**.
- Android Lint: `Lint Report: No errors or warnings` (**0 błędów, 0 ostrzeżeń**) oraz **0 ostrzeżeń kompilatora Kotlin**.
- Roborazzi (`scripts/verify_visual.py` + `edition45.sha256`): **15/15 PASS** (20 wygenerowanych plików PNG, wszystkie 15 bazowych ekranów zweryfikowane SHA-256 i przejrzane wzrokowo).
- APK (`app-debug.apk`): **65 133 851 B**, SHA-256 `994076bd88069f2f56297a91aaa597fc595fce4db428d558ad7e86a712d04430`, podpis `Android Debug` APK Signature Scheme v2 (`Verifies`, cert SHA-256 `891b599e78b4bb53ef0bdada4d459432081021f237d7064d69510faab463b170`).

### Nadal nieprzetestowane (`NOT TESTED`)
- Fizyczny tablet ~13″ i telefon (długie sesje czytania z aktywnym dźwiękiem tła `AudioTrack`, przełączanie wszystkich 4 skórek UI i 3 trybów półek, klikanie przypisów dolnych EPUB w `WebView`, gesty 3×3, klawisze głośności/Bluetooth, płynność animacji reliktów 64×36 i aur 32×32).
- Rzeczywiste logowanie do konta Z-Library, pobieranie z kluczem członkowskim Anna’s Archive, pomiary opóźnień luster w sieci na żywo oraz omijanie bramek anty-botowych.
- Rzeczywista synchronizacja WebDAV z serwerem oraz aktualizacja istniejącej instalacji przy użyciu produkcyjnego keystore.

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
