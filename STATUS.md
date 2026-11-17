# Stan aktualny — Librarium v0.47.0-companion-sanctuary (17.11.2026)

**Wersja aplikacji:** `versionCode = 47`, `versionName = "0.47.0-companion-sanctuary"`, `applicationId = "pl.librarium.reader"`.

**Zrealizowano w kodzie (v0.47.0 nad v0.46.0):**
- **Wielka Ekspozycja Chowańca (3× większe portrety w całej aplikacji):**
  - Biurko Skryby (`ContinueReadingCard`, `min 288.dp / 258.dp`): Scena Sanktuarium `126.dp` (tablet) / `96.dp` (telefon) obok okładki z założonym kapeluszem/aurą, `PixelPetActivityProps`, kontekstowym `PixelSpeechBubble` i klikalnym `[!] Dar (+10✦)`.
  - Pasek Towarzysza (`CompanionMiniBar`): `96.dp` / `78.dp` z tytułem ewolucji, dymkiem dialogowym i szybkimi akcjami (`Głaszcz`, `Zmień kapelusz`, `[!] Dar`, `Klub RPG`).
  - Boczna kolumna (`EditorialChrome`): Pasek Drużyny `54.dp` oraz **Strażnik Czytelni (`92.dp`)** z etykietą `LIBRARIUM • v0.47`; Karta Towarzysza (`ReadingCompanionCard`) `152.dp`; Sanktuarium `64×36` w `ReadingClubPanel` z przełącznikiem **`Zbliżenie 2×`** i przymierzalnią `PetTryOnStrip`; **Gzyms Towarzysza Czytania (`76.dp`)** w `ReaderScreen.kt`.
- **Ewolucje I–III, Dialogi, Dar Chowańca, Mapa 6 Krain i Atrybuty Bohatera (`ReadingGame`, `ReadingClubPanel`, `ReadingDashboard`, `SettingsStudio`, `LibraryBackup`):**
  - 3 stopnie ewolucji (`I · Młody Chowaniec`, `II · Strażnik Ksiąg`, `III · Astralny Mistrz`), dynamiczne kwestie dialogowe, codzienny dar `+10✦` & `+10 min XP` (zapisywany w `LibraryBackup` v6), **Mapa Świata Czytelnika (6 krain + skrzynie skarbów)** oraz **4 Atrybuty Bohatera (`WIS / STA / FOC / ERU` + `% Iskier`)** w `Klub RPG` i `Ustawienia -> Statystyki`.
- **Pieczęcie Woskowe i Postęp Tomów (`MainActivity`):**
  - Pikselowe pieczęcie woskowe `PixelWaxSeal` (`18.dp` według statusu lektury), segmentowe paski postępu `PixelSegmentedProgress` oraz plakietki `+XP` we wszystkich 3 trybach wyświetlania księgozbioru.
- **Materiały projektowe:** zsynchronizowano koncepcję z **Figma FigJam** (`https://www.figma.com/board/oKhbdozaxF1BtvUoxKKnP1`) i **Canva Showcase** (`https://canva.link/y77mbxm6eusvj4f`).

**Rzeczywiście sprawdzone automatycznie:**
- `assembleDebug`: **PASS** (APK debug: **66 429 219 B**, SHA-256 `d3bb27ba5d0feb1cd664b2aa12cee3d4ba95b9662bb101877ccc4e2a68dc89ae`, podpis `Android Debug` v2 `Verifies`, cert `891b599e78b4bb53ef0bdada4d459432081021f237d7064d69510faab463b170`).
- `testDebugUnitTest`: **PASS** — **51 zestawów XML, 190 testów, 0 failures, 0 errors, 0 skipped**.
- `lintDebug`: **PASS** — `0` błędów, `0` ostrzeżeń (`lint-results-debug.xml`: 0 issues) oraz **0 ostrzeżeń kompilatora Kotlin**.
- `recordRoborazziDebug` + `scripts/verify_visual.py`: **PASS** — 20 PNG wygenerowanych, **15/15** baz w `edition47.sha256` zaliczonych oraz przejrzanych wzrokowo.

**Niesprawdzone (`NOT TESTED`):**
- Test na fizycznym tablecie ~13″ ani na telefonie (odtwarzanie `AudioTrack` pejzaży dźwiękowych, przełączanie 4 światów RPG i 3 trybów półek, przypisy dolne EPUB w `WebView`, Gzyms Towarzysza `76dp` w `ReaderScreen`, gesty 3×3, klawisze głośności/Bluetooth, import `.ttf`/`.otf`, tryb `Zbliżenie 2×` i animacje reliktów/aur).
- Żywe logowanie i pobieranie z kontem Z-Library EAPI/WebView, pobieranie z kluczem członkowskim Anna’s Archive oraz żywa sonda luster.
- Live WebDAV oraz instalacja/aktualizacja z produkcyjnym certyfikatem podpisu (release keystore).
