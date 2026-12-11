# Status projektu Librarium

**Wersja aplikacji:** `0.51.0-polish-master-reader` (`versionCode = 51`)
**Gałąź rozwojowa:** `feature/v051-polish-master-reader`

## Zrealizowano w kodzie (v0.51.0 nad v0.50.0)
- **Bugfixy pamięci, wydajności i bezpieczeństwa typów (`MainActivity`, `HeroCardDialog`, `SettingsStudio`, `ReaderScreen`, `LibraryBackup`, `ReadingNoteExport`):**
  - `MainActivity`: zamknięcie `libraryDb` w `onDestroy()` (Bugfix #1).
  - `HeroCardDialog` i `SettingsStudio`: bezpieczny recykling bitmap z `DisposableEffect` i guardem `isRecycled` bez niszczenia aktywnego `ImageBitmap` (Bugfix #2).
  - `ReaderScreen`: debounce zapisu `ReadingFocusPrefs.save` (`250 ms` + `DisposableEffect`, Bugfix #3), warstwowy `BackHandler` z zatrzymaniem TTS i resetem duckingu (Bugfix #4) oraz wydzielenie prywatnych komponentów UI w `ReaderScreen.kt` pod limit bajtkodu JVM 64 KB.
  - `LibraryBackup` i `ReadingNoteExport`: usunięcie operatorów `!!` (Bugfix #5).
- **100% spójność 16-bit Pixel-Art RPG (`ReaderSidePanel`, `PdfThumbnailNavigator`, `InAppCatalogSheet`):** przepisano panele z Material `RoundedCornerShape` / `AlertDialog` / `CircularProgressIndicator` na `PixelPanelSurface`, `PixelIcon16`, `FontFamily.Monospace`, `PixelRpgButton` i statyczny wskaźnik `HOURGLASS` dla `reducedMotion`.
- **Grimuar Słów 2.0 (SM-2 + Anki TSV + Backup v10):** `LibraryDb.reviewFlashcardGraded`, `dueFlashcards`, `dueFlashcardCount`, `VocabGrimoireDialog` z Pojedynkiem Powtórkowym i nagrodami RPG (`+2 Iskry, +5 Więzi` co 3 fiszki), eksport `VocabTsvExporter.exportTsv` (`CreateDocument("text/tab-separated-values")`), pigułka `„Grimuar · N”` w Bibliotece, przycisk w Klubie RPG i Słowniku Czytnika oraz manifest `LibraryBackup` **v10**.
- **Tryb Słuchowiska TTS 2.0 (`AmbientSoundscape`, `TtsAudiobookControls`, `ReaderScreen`):** auto-ducking `AmbientSoundscapePlayer.setDucking(speaking)` (`DUCK_ATTENUATION = 0.55f`), `TtsAudiobookMiniBar` (Play/Pauza, prędkości `0.8×–1.5×`, timer snu, odznaka `Ambient -40%`) i `SleepTimerPickerDialog` (`15/30/45/60 min` + `Koniec rozdziału`).
- **System projektowy i E2E QA (`DESIGN_SYSTEM_RULES.md`, `FullUiUxAuditTest`, `VocabGrimoireTest`, `TtsAudiobookControlsTest`, `edition51/`):** spisano reguły systemu projektowego, dodano testy E2E/UI oraz zestaw wizualny `edition51` (`LIBRARIUM • v0.51`, stopka `"Librarium 0.51 · Mistrzowski Czytnik"`).

## Rzeczywiście sprawdzone automatycznie (`11.12.2026`, lokalny build Windows)
- Gradle `gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:recordRoborazziDebug`: **BUILD SUCCESSFUL**
- Testy jednostkowe i Robolectric (`app/build/test-results/testDebugUnitTest/*.xml`): **65 plików XML, 273 testy — 273 PASS**, `0` failures, `0` errors, `0` skipped
- Android Lint (`lint-results-debug.xml`): **0 błędów, 0 ostrzeżeń** + **0 ostrzeżeń kompilatora Kotlin**
- Roborazzi (`scripts/verify_visual.py` + `edition51.sha256`): **15/15 PASS** (20 wygenerowanych plików PNG)
- APK debug (`app/build/outputs/apk/debug/app-debug.apk`): **65 861 365 B**, SHA-256 `86c67c2362ef5da3702892855c2d718bf099f15c1291bcee8b3b32aa072451ac`, `apksigner verify`: **Verifies** (v2 scheme, cert SHA-256 `891b599e78b4bb53ef0bdada4d459432081021f237d7064d69510faab463b170`)

## Niesprawdzone (`NOT TESTED`)
- Fizyczny tablet ~13″ i telefon (odsłuch `AudioTrack` dla auto-duckingu i timera snu, płynność przeciągania linijki czytania, wielowarstwowy `BackHandler`, eksport `.tsv` Anki przez SAF, Bionic Reading na realnych plikach EPUB, widżety `4×2` / `2×2`, Karta Bohatera PNG, okładki 16-bit i dźwięki SFX).
- Rzeczywiste logowanie do Z-Library, pobieranie z kluczem członkowskim Anna’s Archive, pomiary opóźnień luster w sieci na żywo i omijanie bramek Cloudflare.
- Rzeczywista synchronizacja WebDAV z serwerem, przywracanie backupu `v10` z fiszkami SRS na urządzeniu z danymi użytkownika oraz podpis release keystore.
