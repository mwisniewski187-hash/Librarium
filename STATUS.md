# Stan aktualny — Librarium v0.44.0-pixel-rpg (13.11.2026)

**Wersja aplikacji:** `versionCode = 44`, `versionName = "0.44.0-pixel-rpg"`, `applicationId = "pl.librarium.reader"`.

**Zrealizowano w kodzie (v0.44.0 nad v0.43.0):**
- **Akcesoria 32×32 i integracja RPG (`PremiumCompanionPortrait`, `CompanionGallery`, `ReadingClubPanel`, `MainActivity`, `ReaderScreen`):** obsługa 6 akcesoriów pupila (`PetAccessory`, `#gear=` i `PremiumMascotArt.svgForPet(pet, accessoryId)`), podłączenie sesji skupienia Pomodoro (`onFocusSessionCompleted` -> `ReadingGame.completeFocusSession`), quizów fiszek (`onFlashcardQuizReward`), godzin czytania (`ReadingGame.recordReadingHour`) i sekretnych osiągnięć (`ReadingGame.checkAndUnlockSecret`), z automatycznym wygaszaniem lokalnego banera RPG po 4,5 s.
- **Statystyki roczne i wyzwanie (`ReadingDashboard`, `SettingsStudio`, `LibraryDb`):** `YearlyReadingHeatmap` (365 dni z `yearlyReadingLogs(365)`), `AnnualReadingChallengeCard` (cel roczny 12/24/36/52 książek vs `booksFinishedThisYear()`), podsumowanie sesji Pomodoro i licznik fiszek (`flashcardCount()`).
- **Personalizacja czytnika i sterowanie (`SettingsStudio`):** 4 presety typografii (*Wydanie Książkowe*, *Kontrastowy E-Ink*, *Wieczorny Relaks*, *Duży Druk*), import własnych czcionek `.ttf`/`.otf` do `filesDir/fonts/` (`customFontPath`), konfigurator stref dotyku 3×3 (`ReaderTapZones`), zmiana stron klawiszami głośności (`volumeKeysTurnPages`) oraz filtr bursztynowy (`amberTint` 0–60%).
- **Biblioteka i Katalogi 2.0 (`MainActivity`, `UnifiedBookSearch`):** badge i filtry serii na półkach (`Seria: ...`), filtry języka i formatu w `Katalogi` (`UnifiedBookSearch.filterResults`), test zdrowia luster (`checkMirrorsHealth()`) oraz okno szczegółów `CatalogBookDetailsDialog`.

**Rzeczywiście sprawdzone automatycznie:**
- `assembleDebug`: **PASS** (APK debug: **65 173 699 B**, SHA-256 `aa72cd4ad80c7ce61df82d1bcebbaddff1e3b5400593b21e9587190047a94cf8`, podpis v2 `Verifies`, cert `891b599e78b4bb53ef0bdada4d459432081021f237d7064d69510faab463b170`).
- `testDebugUnitTest`: **PASS** — **47 zestawów XML, 155 testów, 0 failures, 0 errors, 0 skipped**.
- `lintDebug`: **PASS** — `No issues found.` (0 errors, 0 warnings), **0 ostrzeżeń kompilatora Kotlin**.
- `recordRoborazziDebug` + `scripts/verify_visual.py`: **PASS** — 20 PNG wygenerowanych, **15/15** baz w `edition44.sha256` zaliczonych.

**Niesprawdzone (`NOT TESTED`):**
- Test na fizycznym tablecie ~13″ ani na telefonie (gesty 3×3, klawisze głośności/Bluetooth, import `.ttf`/`.otf`, filtr bursztynowy, animacje akcesoriów, długie sesje).
- Żywe logowanie i pobieranie z kontem Z-Library EAPI/WebView, pobieranie z kluczem członkowskim Anna’s Archive oraz żywa sonda luster.
- Live WebDAV oraz instalacja/aktualizacja z produkcyjnym certyfikatem podpisu (release keystore).
