# Stan aktualny — Librarium v0.45.0-pixel-grimoire (16.11.2026)

**Wersja aplikacji:** `versionCode = 45`, `versionName = "0.45.0-pixel-grimoire"`, `applicationId = "pl.librarium.reader"`.

**Zrealizowano w kodzie (v0.45.0 nad v0.44.0):**
- **Silnik skórek UI i pikselowa oprawa aplikacji (`PixelUiSkin`, `LibrariumTheme`, `EditorialChrome`, `MainActivity`, `ReadingDashboard`, `SettingsStudio`):** 4 skórki interfejsu (`PIXEL_GRIMOIRE` domyślna, `COZY_PIXEL_WOOD`, `RETRO_EINK_DITHER`, `CLASSIC_EDITORIAL`) w `UiSkinStore` i `LocalUiSkin`, 16 ikon 16×16 (`PixelIcon16`), ramki 9-slice `PixelPanelSurface`, segmentowe paski `PixelSegmentedProgress`, 6 proceduralnych okładek `ProceduralPixelBookCover`, **Biurko Skryby** (`ContinueReadingCard` z płonącą/zgaszoną świecą, pupilem i paskiem postępu) oraz 3 tryby półki (`ShelfDisplayMode`: *Półki 16-bit*, *Grzbiety*, *Lista*).
- **Czytnik Pro (`EpubFootnoteExtractor`, `BuiltinOfflineLexicon`, `LibraryDb`, `ReaderScreen`):** podgląd przypisów dolnych EPUB w oknie popup bez utraty pozycji, wbudowany leksykon offline (160 haseł PL/EN z normalizacją polskich znaków i fleksji jako fallback dla słownika SQLite), obramowanie strony (`pageFrameMode` 0–2), mini-pupil na zakładce (`bookmarkCompanion` + tryb *100% Skupienia*) oraz dźwięki tła `AmbientSoundscapePlayer` konfigurowalne zarówno w czytniku, jak i w `Ustawienia -> Czytanie`.
- **Klub RPG 2.5 i Backup v6 (`ReadingGame`, `PremiumMascotArt`, `ReadingClubPanel`, `AmbientSoundscape`, `LibraryBackup`):** 6 reliktów 64×36 w pokoiku, 5 aur 32×32 wokół towarzysza (`PetAura`), **Drewniana Tablica Zleceń Gildii** + 3 Bossowie Gildii otrzymujący obrażenia z każdej sesji czytania (`recordBossReadingProgress`), syntezator PCM 16-bit mono (4 presety tła + głośność) oraz archiwum `LibraryBackup` v6 (kompatybilne wstecznie z `v1–v6`, scalające relikty, aury, bossów i `uiSkin`).

**Rzeczywiście sprawdzone automatycznie:**
- `assembleDebug`: **PASS** (APK debug: **65 133 851 B**, SHA-256 `994076bd88069f2f56297a91aaa597fc595fce4db428d558ad7e86a712d04430`, podpis `Android Debug` v2 `Verifies`, cert `891b599e78b4bb53ef0bdada4d459432081021f237d7064d69510faab463b170`).
- `testDebugUnitTest`: **PASS** — **51 zestawów XML, 180 testów, 0 failures, 0 errors, 0 skipped**.
- `lintDebug`: **PASS** — `Lint Report: No errors or warnings` (0 errors, 0 warnings), **0 ostrzeżeń kompilatora Kotlin**.
- `recordRoborazziDebug` + `scripts/verify_visual.py`: **PASS** — 20 PNG wygenerowanych, **15/15** baz w `edition45.sha256` zaliczonych oraz zweryfikowanych wzrokowo.

**Niesprawdzone (`NOT TESTED`):**
- Test na fizycznym tablecie ~13″ ani na telefonie (odtwarzanie `AudioTrack` pejzaży dźwiękowych, przełączanie 4 skórek UI i 3 trybów półek, przypisy dolne EPUB w `WebView`, gesty 3×3, klawisze głośności/Bluetooth, import `.ttf`/`.otf`, animacje reliktów i aur).
- Żywe logowanie i pobieranie z kontem Z-Library EAPI/WebView, pobieranie z kluczem członkowskim Anna’s Archive oraz żywa sonda luster.
- Live WebDAV oraz instalacja/aktualizacja z produkcyjnym certyfikatem podpisu (release keystore).
