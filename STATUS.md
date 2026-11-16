# Stan aktualny — Librarium v0.46.0-true-pixel-rpg (16.11.2026)

**Wersja aplikacji:** `versionCode = 46`, `versionName = "0.46.0-true-pixel-rpg"`, `applicationId = "pl.librarium.reader"`.

**Zrealizowano w kodzie (v0.46.0 nad v0.45.0):**
- **Jednolity System 16-bit Pixel-Art RPG (`LibrariumTheme`, `PixelUiSkin`, `EditorialChrome`):** 4 światy RPG bez bieli `#FFFFFF` i `#F3F5F9` (`Gildia Skrybów 16-bit`, `Dębowa Tawerna 16-bit`, `Karmazynowy Grimuar`, `Las Elfickich Kronik`), ostre kształty `0.dp` i monospace w całym `MaterialTheme`, 35 ikon 16×16 (`PixelIcon16`), czcionka bitmapowa 5×7 `PixelBitmapText` z polskimi znakami `ĄĆĘŁŃÓŚŹŻ`, autorskie kontrolki `PixelRpgButton`, `PixelRpgIconButton`, `PixelRpgChip`, `PixelRpgSlider` (cegiełkowy z `[-]`/`[+]`), `PixelRpgSwitch` (dźwignia `[WŁ]`/`[WYŁ]`), `PixelRpgSearchBar`, `PixelRpgTextField`, `PixelScreenBackdrop` (Bayer 4×4 + złote narożniki), stały górny **`PixelRpgPartyHudBar`** oraz drewniana kolumna/dok nawigacji z pochodniami (`FIRE`).
- **Biurko Skryby, Regał Skryby i Gildia Poszukiwaczy Zwojów (`MainActivity`, `ReadingDashboard`):** całkowita eliminacja `RoundedCornerShape`, `FilterChip`, `Button`, `OutlinedTextField`, `LinearProgressIndicator`, `Surface`, `AlertDialog` i `Icons.Rounded.*`; Biurko Skryby ze świecą, pikselowym kałamarzem z piórem (`PixelInkwellAndQuill`), portretem pupila i złotym przyciskiem 3D `Czytaj dalej`; pikselowe wykresy rytmu, kwadratowa heatmapa 365 dni i wyzwanie roczne.
- **Bestiariusz 16-bit, Klub Gildii, Kuźnia Skryby i Pikselowy HUD Czytnika (`CompanionGallery`, `ReadingClubPanel`, `ReadingLevelCelebration`, `ReadingCompanion`, `SettingsStudio`, `SourceAccountPanels`, `LibraryOrganizer`, `ReaderScreen`):** ditherowane karty pupili z `LOCK`, portrety `PixelBossPortrait` 3 Bossów Gildii z paskami HP, złoty zwój awansu, otwarty Kodeks na drewnianym pulpicie w Kuźni Skryby oraz pikselowy HUD i dialogi Czytnika przy zachowaniu czytelnego papieru lektury.

**Rzeczywiście sprawdzone automatycznie:**
- `assembleDebug`: **PASS** (APK debug: **65 084 989 B**, SHA-256 `334a9b9f8efe6fd1630356809c1eca1b28ee63a6d300b08c07104109f501375b`, podpis `Android Debug` v2 `Verifies`, cert `891b599e78b4bb53ef0bdada4d459432081021f237d7064d69510faab463b170`).
- `testDebugUnitTest`: **PASS** — **51 zestawów XML, 183 testy, 0 failures, 0 errors, 0 skipped**.
- `lintDebug`: **PASS** — `0` błędów, `0` ostrzeżeń (`lint-results-debug.xml`: 0 issues) oraz **0 ostrzeżeń kompilatora Kotlin**.
- `recordRoborazziDebug` + `scripts/verify_visual.py`: **PASS** — 20 PNG wygenerowanych, **15/15** baz w `edition46.sha256` zaliczonych oraz przejrzanych wzrokowo.

**Niesprawdzone (`NOT TESTED`):**
- Test na fizycznym tablecie ~13″ ani na telefonie (odtwarzanie `AudioTrack` pejzaży dźwiękowych, przełączanie 4 światów RPG i 3 trybów półek, przypisy dolne EPUB w `WebView`, gesty 3×3, klawisze głośności/Bluetooth, import `.ttf`/`.otf`, animacje reliktów i aur).
- Żywe logowanie i pobieranie z kontem Z-Library EAPI/WebView, pobieranie z kluczem członkowskim Anna’s Archive oraz żywa sonda luster.
- Live WebDAV oraz instalacja/aktualizacja z produkcyjnym certyfikatem podpisu (release keystore).
