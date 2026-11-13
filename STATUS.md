# Stan aktualny — Librarium v0.42.0-companion-motion (13.11.2026)

**Wersja aplikacji:** `versionCode = 42`, `versionName = "0.42.0-companion-motion"`, `applicationId = "pl.librarium.reader"`.

**Zrealizowano w kodzie:**
- Czytnik EPUB (WebView z cyklem życia `ON_START`/`ON_STOP`/`onRelease`, gestami skalowanymi do `density`, paginacją dwukolumnową) oraz PDF (`PdfRenderer` z `PdfRenderBudget`, rozkładówkami `PdfSpread`, recyklingiem bitmap, zoomem `1f <-> 2f`, gestami krawędziowymi i obsługą klawiatury sprzętowej).
- Biblioteka, wykrywanie duplikatów SHA-256, tagi, serie, słownik, notatki, highlighty, OCR stron PDF, TTS i WorkManager dla pobrań.
- System nagród, Sparks, zadań, klubu czytelnika, 8 gatunków pupili (animowane WebView + statyczne ewolucje SVG offline w cache LRU 32) i odblokowywane palety `0..11`.
- Przenośna kopia zapasowa ZIP i szyfrowana kopia `.lbr` obejmujące także `reading_rewards`, preferencje gry i `uiPalette` z idempotentnym scalaniem bez duplikacji Sparks.

**Rzeczywiście sprawdzone automatycznie:**
- `assembleDebug`: **PASS** (APK debug: 64 202 337 B, v2 signature verified).
- `testDebugUnitTest`: **PASS** — 43 zestawy XML, 114 testów, 0 failures, 0 errors, 0 skipped.
- `lintDebug`: **PASS** — `No issues found.` (0 errors, 0 warnings), 0 Kotlin compiler warnings.
- `recordRoborazziDebug` + `scripts/verify_visual.py`: **PASS** — 20 PNG wygenerowanych, 15/15 baz przetestowanych.
- Publiczne katalogi online (HTTPS): Project Gutenberg **PASS**, Wolne Lektury **PASS**, Open Library **PASS**; OPDS 1.2/2.0 i walidatory Z-Library/Anna w testach jednostkowych **PASS**.

**Niesprawdzone (`NOT TESTED`):**
- Test na fizycznym tablecie ~13″ ani na telefonie (gesty, animacje SVG/FPS, długie sesje 60 min).
- Logowanie i pobieranie Z-Library EAPI z kontem oraz pobieranie z kluczem członkowskim Anna's Archive.
- Live WebDAV oraz migracja danych użytkownika na realnym urządzeniu z wcześniejszej wersji podpisanej innym kluczem.
