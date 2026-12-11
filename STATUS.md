# Status projektu Librarium

**Wersja aplikacji:** `0.50.0-jubilee-flagship` (`versionCode = 50`)
**Gałąź rozwojowa:** `feature/companion-stability-backup-v042`

## Zrealizowano w kodzie (v0.50.0 nad v0.49.0)
- **Widżety Ekranu Głównego `4×2` i `2×2` (`LibrariumWidgetProviders`, `PixelWidgetRenderer`, `AndroidManifest`, `SettingsStudio`, `MainActivity`, `ReaderScreen`):** pikselowe widżety z portretem towarzysza, tytułem aktywnej książki, 12-segmentowym paskiem postępu, serią dni i celem dziennym dla 4 `AppUiSkin`; przypinanie `requestPinWidget` w `Ustawienia -> Wygląd`, obsługa `EXTRA_WIDGET_BOOK_ID` (`singleTop`) oraz odświeżanie `LibrariumWidgets.refreshAll`.
- **Księga Postaci — *Dramatis Personae* (`LibraryDb` v11, `DramatisPersonaeDialog`, `ReaderScreen`, `LibraryOrganizer`, `MainActivity`):** tabela `book_characters` + kaskadowe usuwanie w `deleteBook`, modal z 4 kategoriami, pikselowymi herbami 12×12 w 8 kolorach RPG, wyszukiwarką i filtrem, akcja „Postacie” w czytniku i organizerze książki oraz przycisk „+ Postać” w zaznaczeniu EPUB (`prefillName`).
- **Tryb Skupienia: Bionic Reading i Linijka Czytania (`ReadingFocusTools`, `ReadingRulerOverlay`, `ReaderScreen`, `SettingsStudio`):** deterministyczny procesor HTML `BionicHtmlProcessor` (`Wył.`/`Lekki`/`Średni`/`Mocny`) z zachowaniem polskich znaków i `restoreScroll`, nieblokująca nakładka `ReadingRulerOverlay` dla EPUB/PDF z bocznym uchwytem, oraz `FocusToolsSheetSection` w czytniku i `Ustawienia -> Czytanie`.
- **Karta Bohatera 16-bit PNG `1080×1350` (`PixelHeroCardExporter`, `HeroCardDialog`, `ReadingClubPanel`, `SettingsStudio`, `MainActivity`, `file_paths.xml`):** generator PNG dopasowany do 4 `AppUiSkin` z edycją przydomka (`HeroProfilePrefs`), atrybutami `WIS/STA/FOC/ERU`, portretem chowańca i pieczęciami 4 bossów; udostępnianie `ACTION_SEND` (`shared_hero_cards/`) i zapis `CreateDocument("image/png")` dostępne z Klubu RPG i `Ustawienia -> Statystyki`.
- **Backup JSON v9, Prezentacja GitHub i Ikona (`LibraryBackup`, `ic_logo.xml`, `README.md`, `docs/`, `edition50/`):** manifest v9 (akceptuje `1..9`) obejmujący `book_characters` i `hero_profile`, nowa 16-bitowa ikona RPG grimoire (`ic_logo.xml` + `512×512 PNG`), baner `1280×640` i galeria zrzutów w `README.md`, etykieta `LIBRARIUM • v0.50`, stopka `"Librarium 0.50 · Jubileuszowa Edycja"` oraz zestaw bazowy `edition50`.

## Rzeczywiście sprawdzone automatycznie (`11.12.2026`, lokalny build Windows)
- Gradle `gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:recordRoborazziDebug`: **BUILD SUCCESSFUL**
- Testy jednostkowe i Robolectric (`app/build/test-results/testDebugUnitTest/*.xml`): **62 pliki XML, 252 testy — 252 PASS**, `0` failures, `0` errors, `0` skipped
- Android Lint (`lint-results-debug.xml`): **0 błędów, 0 ostrzeżeń** + **0 ostrzeżeń kompilatora Kotlin**
- Roborazzi (`scripts/verify_visual.py` + `edition50.sha256`): **15/15 PASS** (20 wygenerowanych plików PNG)
- APK debug (`app/build/outputs/apk/debug/app-debug.apk`): **67 268 284 B**, SHA-256 `c1880382cd37b45aa472909973662060546b4dd09207f0938982efb6996daf83`, `apksigner verify`: **Verifies** (v2 scheme, cert SHA-256 `891b599e78b4bb53ef0bdada4d459432081021f237d7064d69510faab463b170`)

## Niesprawdzone (`NOT TESTED`)
- Fizyczny tablet ~13″ i telefon (przypinanie widżetów `4×2` / `2×2` na launcherze, otwieranie księgi przez `EXTRA_WIDGET_BOOK_ID`, płynność przesuwania linijki czytania, Bionic Reading w WebView na realnych EPUB, `+ Postać` z zaznaczenia EPUB, eksport/udostępnianie Karty Bohatera PNG `1080×1350`, ewolucja, wyprawy, okładki 16-bit i dźwięki `AudioTrack`).
- Rzeczywiste logowanie do Z-Library, pobieranie z kluczem członkowskim Anna’s Archive, pomiary opóźnień luster w sieci na żywo i omijanie bramek Cloudflare.
- Rzeczywista synchronizacja WebDAV z serwerem, migracja SQLite `v10 -> v11` i przywracanie backupu v9 na urządzeniu z danymi użytkownika oraz podpis release keystore.
