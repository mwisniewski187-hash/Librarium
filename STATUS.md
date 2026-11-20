# Status projektu Librarium

**Wersja aplikacji:** `0.48.0-alchemy-chronicle` (`versionCode = 48`)
**Gałąź rozwojowa:** `feature/companion-stability-backup-v042`

## Zrealizowano w kodzie (v0.48.0 nad v0.47.0)
- **Pracownia Alchemii RPG i aktywne buffy (`ReadingAlchemy`, `ReadingClubPanel`, `EditorialChrome`, `MainActivity`):** 4 eliksiry i zwoje (`Tarcza Serii`, `Eliksir 2× XP`, `Zwój +50% Iskier`, `Ostrze na Bossów`), warzenie za Iskry, aktywne odznaki w `PixelRpgPartyHudBar`, mnożniki XP/Iskier/obrażeń Bossów oraz scalanie w `LibraryBackup` v7.
- **8-bit Chiptune SFX (`PixelSfxEngine`, `SettingsStudio`, `ReaderScreen`, `MainActivity`, `ReadingClubPanel`):** syntezator PCM (`CLICK`, `PET_PURR`, `GIFT_CHIME`, `BREW_POTION`, `CHEST_OPEN`, `CHAPTER_DONE`, `BOOK_VICTORY`, `LEVEL_UP`), przełącznik i próbka audio w `Ustawienia -> Czytanie`.
- **Kronika Ukończonych Tomów i Baza v10 (`LibraryDb` v10, `BookCompletionDialog`, `SettingsStudio`, `ReaderScreen`, `MainActivity`):** tabele SQLite `book_reviews` i `catalog_wishlist`, celebracja po ukończeniu tomu z oceną `1–5` kryształów, `ReaderChroniclePanel` w `Ustawienia -> Statystyki`, odznaki ocen na półkach oraz `LibraryBackup` v7.
- **Karty Cytatów PNG (`PixelQuoteCardExporter`, `LibraryOrganizer`, `ReaderScreen`, `MainActivity`):** generator kart `1080×1350` PNG dopasowanych do 4 światów `AppUiSkin` z akcją `"Karta PNG"` (udostępnianie natywne przez `FileProvider` i zapis `CreateDocument("image/png")`).
- **Katalogi 3.0 (`DiscoverScreen`, `LibraryDb`):** wykrywanie duplikatów (`✓ MASZ NA PÓŁCE`), lista życzeń **„Poszukiwane Zwoje”** z wyszukiwaniem 1-tap oraz zapis do **8 ostatnich wyszukiwań** (`catalog_prefs`).
- **CI i weryfikacja wizualna (`.github/workflows/*.yml`, `scripts/verify_visual.py`, `edition48/`):** ustawiono `retention-days: 3` we wszystkich uploadach artefaktów workflow oraz dodano zestaw bazowy `edition48`.

## Rzeczywiście sprawdzone automatycznie (`20.11.2026`, lokalny build Windows)
- Gradle `gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:recordRoborazziDebug`: **BUILD SUCCESSFUL**
- Testy jednostkowe i Robolectric (`app/build/test-results/testDebugUnitTest/*.xml`): **54 zestawy XML, 207 testów — 207 PASS**, `0` failures, `0` errors, `0` skipped
- Android Lint (`lint-results-debug.xml`): **0 błędów, 0 ostrzeżeń** + **0 ostrzeżeń kompilatora Kotlin**
- Roborazzi (`scripts/verify_visual.py` + `edition48.sha256`): **15/15 PASS** (20 wygenerowanych plików PNG)
- APK debug (`app/build/outputs/apk/debug/app-debug.apk`): **65 484 369 B**, SHA-256 `a8b81372388354e70cbacf2f0f76a4defabbd86a7be8422957861b5dec8e6c96`, `apksigner verify`: **Verifies** (v2 scheme, cert SHA-256 `891b599e78b4bb53ef0bdada4d459432081021f237d7064d69510faab463b170`)

## Niesprawdzone (`NOT TESTED`)
- Fizyczny tablet ~13″ i telefon (dźwięki `AudioTrack` w `PixelSfxEngine`, otwarcie `BookCompletionDialog` i zapis/udostępnianie kart cytatów PNG przez `FileProvider`/SAF, działanie listy życzeń w Katalogach 3.0 na urządzeniu, długie sesje lektury w 4 światach RPG).
- Rzeczywiste logowanie do Z-Library, pobieranie z kluczem członkowskim Anna’s Archive, pomiary opóźnień luster w sieci na żywo i omijanie bramek Cloudflare.
- Rzeczywista synchronizacja WebDAV z serwerem, migracja SQLite `v9 -> v10` z istniejącą bazą użytkownika oraz podpis release keystore.
