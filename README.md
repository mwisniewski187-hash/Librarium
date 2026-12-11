<p align="center">
  <img src="docs/assets/github-banner.png" alt="Librarium v0.50.0 — 16-bit Pixel-Art RPG E-Reader" width="100%" />
</p>

<p align="center">
  <img src="docs/assets/librarium-icon-512.png" alt="Ikona Librarium 16-bit" width="84" />
</p>

<h1 align="center">Librarium — 16-bit Pixel-Art RPG Czytnik E-Booków (Android)</h1>

<p align="center">
  <img src="https://img.shields.io/badge/wersja-v0.51.0--polish--master--reader-D8A648?style=for-the-badge" alt="Wersja v0.51.0" />
  <img src="https://img.shields.io/badge/Android-API%2026--35%20(Jetpack%20Compose)-2E6B52?style=for-the-badge" alt="Android API 26-35" />
  <img src="https://img.shields.io/badge/Testy-273%2F273%20PASS-214D3D?style=for-the-badge" alt="Testy 273/273" />
  <img src="https://img.shields.io/badge/Android%20Lint-0%20ostrzeżeń-3B2D4A?style=for-the-badge" alt="Lint 0/0" />
  <img src="https://img.shields.io/badge/Roborazzi-15%2F15%20PASS-59321F?style=for-the-badge" alt="Roborazzi 15/15" />
</p>

**Librarium** to natywny czytnik e-booków na Androida (Kotlin + Jetpack Compose, *tablet-first* pod ekrany ~13″ oraz w pełni responsywny na telefon), zaprojektowany od podstaw w spójnym, autorskim stylu **16-bit Pixel-Art RPG**. Aplikacja działa **offline-first** (biblioteka, statystyki, baza SQLite, generator kart PNG i słownik działają bez sieci), oferując opcjonalne wyszukiwanie katalogów online i szyfrowane kopie zapasowe WebDAV.

---

## Galeria ekranów (`edition51` — natywne zrzuty Jetpack Compose)

| Biblioteka & Biurko Skryby (Tablet) | Klub RPG, Sanktuarium i Karta Bohatera |
| :---: | :---: |
| ![Biblioteka Tablet](docs/screenshots/editorial_library_tablet.png) | ![Klub RPG Tablet](docs/screenshots/reading_club_tablet.png) |

| Atlas Towarzyszy 16-bit (Ewolucja I–III) | Kuźnia Skryby — Ustawienia i Podgląd |
| :---: | :---: |
| ![Atlas Towarzyszy](docs/screenshots/companion_gallery_tablet.png) | ![Ustawienia Tablet](docs/screenshots/reader_studio_tablet.png) |

| Świat Ametystowej Krypty | Świat Pustynnego Zwoju | Widok Mobilny |
| :---: | :---: | :---: |
| ![Ametyst](docs/screenshots/library_amethyst_tablet.png) | ![Pustynny](docs/screenshots/library_sand_tablet.png) | ![Telefon](docs/screenshots/editorial_library_phone.png) |

---

## Główne funkcje (`v0.51.0-polish-master-reader`)

### 1. Czytnik wieloformatowy, Tryb Skupienia i Słuchowisko TTS 2.0
- **Obsługiwane formaty:** `EPUB`, `PDF`, `CBZ`, `FB2`, `MOBI`, `TXT` (dwustronicowe rozkładówki na tablecie, kotwice akapitowe, OCR dla skanów PDF offline przez ML Kit, własne fonty `.ttf`/`.otf`).
- **Tryb Skupienia (`v0.50–v0.51`):**
  - **Bionic Reading (EPUB):** 3 poziomy siły pogrubienia początków słów (`Lekki`, `Średni`, `Mocny`) z pełnym wsparciem polskich znaków diakrytycznych i nienaruszaniem tagów `<script>`, `<style>`, `<code>` czy encji HTML.
  - **Linijka Czytania (EPUB & PDF):** przesuwana pionowo pikselowa szczelina lektury z regulacją wysokości (`48–140 dp`), przyciemnienia (`25–75%`) oraz zapisem z debounce `250 ms`, nieblokująca zaznaczania tekstu.
- **Tryb Słuchowiska TTS 2.0 (`v0.51.0`):**
  - Mini-odtwarzacz `TtsAudiobookMiniBar` (Play/Pauza, cykliczna zmiana prędkości `0.8× / 1.0× / 1.2× / 1.5×`, pigułka timera snu, wskaźnik `Ambient -40%`, Stop).
  - **Timer Snu (`SleepTimerPickerDialog`):** `15 / 30 / 45 / 60 min` oraz `Koniec rozdziału`, który automatycznie zatrzymuje TTS i dźwięk tła, resetuje przyciszenie oraz zapisuje pozycję lektury.
  - **Auto-ducking Ambientu (`AmbientSoundscapePlayer`):** automatyczne przyciszenie tła (`0.55×`) podczas czytania TTS na głos bez nadpisywania zapisanej głośności użytkownika oraz 8-bitowe efekty chiptune PCM (`PixelSfxEngine`).

### 2. Świat Pixel-Art RPG, Towarzysz 2.0 i Wyprawy
- **100% Spójność 16-bit Pixel-Art RPG (`v0.51.0`):** spójne pikselowe ramki `PixelPanelSurface`, siatki tła, schodkowe przyciski i nity narożne w całej aplikacji — włącznie z `ReaderSidePanel`, `PdfThumbnailNavigator` i `InAppCatalogSheet` — oraz specyfikacja [`DESIGN_SYSTEM_RULES.md`](DESIGN_SYSTEM_RULES.md).
- **16-bit Pixelizacja Okładek (`v0.49.0`):** filtr SNES/GBA (`48 px` + dithering 2×2 Bayera + pikselowy grzbiet księgi) z 1-tap przełącznikiem `16-bit / Oryg.` i bezstratnym cache `_px16.png`.
- **Towarzysz 2.0 (8 pupili, 3 stadia ewolucji):** awanse więzi (`I · Młody Uczeń` → `II · Strażnik Pergaminu` → `III · Arcymistrz Biblioteki`), nakładki 32×32 (szalik gildii, zwój, korona, skrzydła), pokój w Sanktuarium oraz codzienne zdarzenia RPG (Kupiec, Skrzynia Run, Zagadka Mędrca).
- **Wyprawy Czytelnicze (Dungeon Focus Timer):** sesje `15 / 25 / 45 min` lub `Do końca rozdziału` ze zwijaną listwą trasy w Czytniku i dialogiem **„SKRZYNIA WYPRAWY!”**.
- **Pracownia Alchemii i Bestiariusz:** warzenie 4 eliksirów za Iskry (`Tarcza Serii`, `2× XP`, `+50% Iskier`, `Ostrze na Bossów`) oraz Bestiariusz 4 Bossów z indywidualnymi sprite'ami 24×24 (*Golem Rozproszenia*, *Smok Prokrastynacji*, *Arcymag Zapomnienia*, *Lewiatan Bezsenności*).

### 3. Wiedza, Grimuar Słów 2.0 (SM-2) i Karty 16-bit PNG
- **Grimuar Słów 2.0 (`v0.51.0`):**
  - **Pojedynek Powtórkowy SM-2:** 4 oceny (`Powtórz`, `Trudne`, `Dobre`, `Łatwe`) z wyliczaniem interwałów i nagrodą `+2 Iskry, +5 Więzi` co 3 powtórzone fiszki.
  - **Zarządzanie talią i Eksport Anki TSV:** wyszukiwanie, dodawanie i usuwanie fiszek oraz eksport do UTF-8 `.tsv` (`VocabTsvExporter`) przez systemowy SAF; otwierany z półki Biblioteki (`„Grimuar · N”`), Klubu RPG (`„Grimuar Słów (SRS)”`) i Słownika Czytnika (`„Otwórz Grimuar”`).
- **Księga Postaci (*Dramatis Personae* — `v0.50.0`):** wpisy per książka w 4 kategoriach (`Postać`, `Frakcja`, `Miejsce`, `Artefakt`), 8-kolorowy pikselowy herb, rozdział pierwszego pojawienia, wyszukiwarka i akcja **„+ Postać”** prosto z zaznaczenia w EPUB.
- **Ekran Zwycięstwa i Kronika Czytelnika:** oceny `1–5` kryształów, recenzje, oś ukończonych tomów oraz słownik offline + fiszki.
- **Eksport Kart 16-bit PNG (`1080×1350`):**
  - **Karty Cytatów PNG** bezpośrednio z Czytnika, Notatnika i Organizera.
  - **Karta Bohatera Czytelnika PNG (`v0.50.0`):** podgląd na żywo, edytowalny przydomek, portret towarzysza, 4 atrybuty RPG, statystyki i 4 pieczęcie bossów — eksport przez `FileProvider` lub zapis SAF.

### 4. Ekosystem Androida, Katalogi 3.0 i Kopie Zapasowe
- **Dwa Pikselowe Widżety Ekranu Głównego (`v0.50.0`):** `4×2` (*Towarzysz i Aktualny Tom*) oraz `2×2` (*Zwierzak + Seria Dni*) z 1-tap powrotem prosto do czytanej książki i przypinaniem z poziomu `Ustawienia -> Wygląd`.
- **Katalogi 3.0:** wyszukiwanie OPDS + katalogi sieciowe, wykrywanie duplikatów (`✓ MASZ NA PÓŁCE`), lista życzeń **„Poszukiwane Zwoje”** i historia zapytań.
- **Trwałość danych:** lokalna baza **SQLite v11**, kopia zapasowa **JSON v10** (z kompatybilnością `1..10`, obejmująca `vocab_flashcards`), szyfrowane archiwa oraz WebDAV Auto-Sync.

---

## Budowanie lokalne i bramka jakości

Projekt używa **JDK 17**, **Gradle 8.11.1** i **Android SDK 35** (`minSdk = 26`, `targetSdk = 35`):

```powershell
gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:recordRoborazziDebug
python scripts/verify_visual.py
apksigner verify --verbose --print-certs app\build\outputs\apk\debug\app-debug.apk
```

Dodatkowe dokumenty techniczne:
- Historia zmian: [CHANGELOG.md](CHANGELOG.md)
- Szczegółowy status i metryki weryfikacji: [STATUS.md](STATUS.md)
- Reguły systemu projektowego 16-bit: [DESIGN_SYSTEM_RULES.md](DESIGN_SYSTEM_RULES.md)
- Ściąga architektoniczna dla agentów: [AGENTS.md](AGENTS.md)

---

## Status weryfikacji i `NOT TESTED`

- **Zweryfikowano automatycznie:** kompilacja APK debug, **273/273** testy jednostkowe/Robolectric (`65` plików XML), **0 błędów i 0 ostrzeżeń** Android Lint oraz kompilatora Kotlin, **15/15 PASS** natywnych zrzutów Compose Roborazzi (`edition51.sha256`), podpis APK v2 (`apksigner verify`) oraz workflow GitHub Actions CI.
- **`NOT TESTED` (poza zasięgiem testów automatycznych):** uruchomienie na fizycznym tablecie ~13″ i telefonie, odsłuch `AudioTrack` z auto-duckingiem TTS + timera snu na żywo, przypinanie i działanie widżetów `4×2` / `2×2` na prawdziwym launcherze Androida, płynność przeciągania Linijki Czytania i eksport `.tsv` Anki przez SAF na urządzeniu, udostępnianie PNG przez systemowy arkusz `FileProvider`, przywracanie backupu `v10` z rzeczywistą bazą użytkownika, logowanie/pobieranie z zewnętrznych kont Z-Library/Anna’s Archive, realny serwer WebDAV oraz podpis produkcyjny (*release keystore*).
