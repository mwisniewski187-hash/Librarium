# Stan aktualny — Librarium v0.43.0-pixel-rpg (13.11.2026)

**Wersja aplikacji:** `versionCode = 43`, `versionName = "0.43.0-pixel-rpg"`, `applicationId = "pl.librarium.reader"`.

**Zrealizowano w kodzie:**
- Czytnik wieloformatowy: **EPUB** (WebView z cyklem życia `ON_START`/`ON_STOP`/`onRelease`, paginacją dwukolumnową), **PDF** (`PdfRenderer` z `PdfRenderBudget`, rozkładówkami `PdfSpread`, recyklingiem bitmap, zoomem `1f <-> 2f`), **CBZ** (`CbzArchive`) oraz **FB2, FB2.ZIP, MOBI, AZW, AZW3, TXT, MD, HTML/HTM** (`MultiFormatConverter`).
- Katalogi online: zbiorcze i dedykowane wyszukiwanie w **Project Gutenberg, Wolne Lektury, Open Library, OPDS, Z-Library i Anna’s Archive** (`AnnaArchiveClient`, `ShadowCatalogClient`, `UnifiedBookSearch`), trwałe dane logowania i lustra w `CatalogCredentialsStore` oraz wbudowany WebView `InAppCatalogSheet` z automatycznym przechwytywaniem sesji i auto-importem pobranych książek.
- System Retro-RPG i 5-zakładkowa nawigacja: **Biblioteka** (z kompaktowym `CompanionMiniBar`), **Klub RPG** (`ReadingClubScreen` z pikselowymi towarzyszami 32×32 w `PremiumMascotArt`, wielowarstwowym pokoikiem, zadaniami, osiągnięciami i sklepem Sparks na motywy `0..11` oraz pupile), **Katalogi**, **Pobrania**, **Ustawienia**.
- Pełne naliczanie XP (`ReadingRewards.totalEffectiveSeconds`), ukończonych rozdziałów/książek, baner na żywo w czytniku (`liveRpgBanner`), celebracja awansu oraz przenośne kopie zapasowe ZIP i szyfrowane `.lbr` (z zachowaniem `reading_rewards`, preferencji gry i palety UI).

**Rzeczywiście sprawdzone automatycznie:**
- `assembleDebug`: **PASS** (APK debug: 64 478 149 B, SHA-256 `4de0b3833486b59dcb6f08aaca0a40e05282a7bceb8fbdd50259f8113b302d03`, podpis v2 `Verifies`).
- `testDebugUnitTest`: **PASS** — 45 zestawów XML, 138 testów, 0 failures, 0 errors, 0 skipped.
- `lintDebug`: **PASS** — `No issues found.` (0 errors, 0 warnings), 0 ostrzeżeń kompilatora Kotlin.
- `recordRoborazziDebug` + `scripts/verify_visual.py`: **PASS** — 20 PNG wygenerowanych, **15/15** baz w `edition43.sha256` zaliczonych.
- Parser formatów, kopii zapasowych, OPDS, Z-Library i Anna’s Archive sprawdzony w testach jednostkowych offline (`PASS`).

**Niesprawdzone (`NOT TESTED`):**
- Test na fizycznym tablecie ~13″ ani na telefonie (gesty, animacje pikselowe, długie sesje, zużycie baterii).
- Żywe logowanie i pobieranie z kontem Z-Library EAPI/WebView oraz z kluczem członkowskim Anna’s Archive.
- Live WebDAV oraz instalacja/aktualizacja z produkcyjnym certyfikatem podpisu (release keystore).
