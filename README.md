<p align="center">
  <img src="docs/assets/github-banner.png" alt="Librarium v0.50.0 — 16-bit Pixel-Art RPG E-Reader" width="100%" />
</p>

<p align="center">
  <img src="docs/assets/librarium-icon-512.png" alt="Ikona Librarium 16-bit" width="84" />
</p>

<h1 align="center">Librarium — 16-bit Pixel-Art RPG Czytnik E-Booków (Android)</h1>

<p align="center">
  <img src="https://img.shields.io/badge/wersja-v0.50.0--jubilee--flagship-D8A648?style=for-the-badge" alt="Wersja v0.50.0" />
  <img src="https://img.shields.io/badge/Android-API%2026--35%20(Jetpack%20Compose)-2E6B52?style=for-the-badge" alt="Android API 26-35" />
  <img src="https://img.shields.io/badge/Testy-252%2F252%20PASS-214D3D?style=for-the-badge" alt="Testy 252/252" />
  <img src="https://img.shields.io/badge/Android%20Lint-0%20ostrzeżeń-3B2D4A?style=for-the-badge" alt="Lint 0/0" />
  <img src="https://img.shields.io/badge/Roborazzi-15%2F15%20PASS-59321F?style=for-the-badge" alt="Roborazzi 15/15" />
</p>

**Librarium** to natywny czytnik e-booków na Androida (Kotlin + Jetpack Compose, *tablet-first* pod ekrany ~13″ oraz w pełni responsywny na telefon), zaprojektowany od podstaw w spójnym, autorskim stylu **16-bit Pixel-Art RPG**. Aplikacja działa **offline-first** (biblioteka, statystyki, baza SQLite, generator kart PNG i słownik działają bez sieci), oferując opcjonalne wyszukiwanie katalogów online i szyfrowane kopie zapasowe WebDAV.

---

## Galeria ekranów (`edition50` — natywne zrzuty Jetpack Compose)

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

## Główne funkcje (`v0.50.0-jubilee-flagship`)

### 1. Czytnik wieloformatowy i Tryb Skupienia
- **Obsługiwane formaty:** `EPUB`, `PDF`, `CBZ`, `FB2`, `MOBI`, `TXT` (dwustronicowe rozkładówki na tablecie, kotwice akapitowe, OCR dla skanów PDF offline przez ML Kit, własne fonty `.ttf`/`.otf`).
- **Tryb Skupienia (`v0.50.0`):**
  - **Bionic Reading (EPUB):** 3 poziomy siły pogrubienia początków słów (`Lekki`, `Średni`, `Mocny`) z pełnym wsparciem polskich znaków diakrytycznych i nienaruszaniem tagów `<script>`, `<style>`, `<code>` czy encji HTML.
  - **Linijka Czytania (EPUB & PDF):** przesuwana pionowo pikselowa szczelina lektury z regulacją wysokości (`48–140 dp`) i przyciemnienia (`25–75%`), nieblokująca zaznaczania tekstu.
- **Audio i Atmosfera:** synteza mowy TTS, miksowane pejzaże dźwiękowe (`AmbientSoundscape`) oraz 8-bitowe dźwięki chiptune PCM (`PixelSfxEngine`).

### 2. Świat Pixel-Art RPG, Towarzysz 2.0 i Wyprawy
- **4 światy stylistyczne `AppUiSkin`:** spójne pikselowe ramki `PixelPanelSurface`, siatki tła, schodkowe przyciski i nity narożne.
- **16-bit Pixelizacja Okładek (`v0.49.0`):** filtr SNES/GBA (`48 px` + dithering 2×2 Bayera + pikselowy grzbiet księgi) z 1-tap przełącznikiem `16-bit / Oryg.` i bezstratnym cache `_px16.png`.
- **Towarzysz 2.0 (8 pupili, 3 stadia ewolucji):** awanse więzi (`I · Młody Uczeń` → `II · Strażnik Pergaminu` → `III · Arcymistrz Biblioteki`), nakładki 32×32 (szalik gildii, zwój, korona, skrzydła), pokój w Sanktuarium oraz codzienne zdarzenia RPG (Kupiec, Skrzynia Run, Zagadka Mędrca).
- **Wyprawy Czytelnicze (Dungeon Focus Timer):** sesje `15 / 25 / 45 min` lub `Do końca rozdziału` ze zwijaną listwą trasy w Czytniku i dialogiem **„SKRZYNIA WYPRAWY!”**.
- **Pracownia Alchemii i Bestiariusz:** warzenie 4 eliksirów za Iskry (`Tarcza Serii`, `2× XP`, `+50% Iskier`, `Ostrze na Bossów`) oraz Bestiariusz 4 Bossów z indywidualnymi sprite'ami 24×24 (*Golem Rozproszenia*, *Smok Prokrastynacji*, *Arcymag Zapomnienia*, *Lewiatan Bezsenności*).

### 3. Wiedza, Kronika i Karty 16-bit PNG
- **Księga Postaci (*Dramatis Personae* — `v0.50.0`):** wpisy per książka w 4 kategoriach (`Postać`, `Frakcja`, `Miejsce`, `Artefakt`), 8-kolorowy pikselowy herb, rozdział pierwszego pojawienia, wyszukiwarka i akcja **„+ Postać”** prosto z zaznaczenia w EPUB.
- **Ekran Zwycięstwa i Kronika Czytelnika:** oceny `1–5` kryształów, recenzje, oś ukończonych tomów oraz słownik offline + fiszki.
- **Eksport Kart 16-bit PNG (`1080×1350`):**
  - **Karty Cytatów PNG** bezpośrednio z Czytnika, Notatnika i Organizera.
  - **Karta Bohatera Czytelnika PNG (`v0.50.0`):** podgląd na żywo, edytowalny przydomek, portret towarzysza, 4 atrybuty RPG, statystyki i 4 pieczęcie bossów — eksport przez `FileProvider` lub zapis SAF.

### 4. Ekosystem Androida, Katalogi 3.0 i Kopie Zapasowe
- **Dwa Pikselowe Widżety Ekranu Głównego (`v0.50.0`):** `4×2` (*Towarzysz i Aktualny Tom*) oraz `2×2` (*Zwierzak + Seria Dni*) z 1-tap powrotem prosto do czytanej książki i przypinaniem z poziomu `Ustawienia -> Wygląd`.
- **Katalogi 3.0:** wyszukiwanie OPDS + katalogi sieciowe, wykrywanie duplikatów (`✓ MASZ NA PÓŁCE`), lista życzeń **„Poszukiwane Zwoje”** i historia zapytań.
- **Trwałość danych:** lokalna baza **SQLite v11**, kopia zapasowa **JSON v9** (z kompatybilnością `1..9`), szyfrowane archiwa oraz WebDAV Auto-Sync.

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
- Ściąga architektoniczna dla agentów: [AGENTS.md](AGENTS.md)

---

## Status weryfikacji i `NOT TESTED`

- **Zweryfikowano automatycznie:** kompilacja APK debug, **252/252** testy jednostkowe/Robolectric (`62` pliki XML), **0 błędów i 0 ostrzeżeń** Android Lint oraz kompilatora Kotlin, **15/15 PASS** natywnych zrzutów Compose Roborazzi (`edition50.sha256`), podpis APK v2 (`apksigner verify`) oraz zielone workflow GitHub Actions CI.
- **`NOT TESTED` (poza zasięgiem testów automatycznych):** uruchomienie na fizycznym tablecie ~13″ i telefonie, przypinanie i działanie widżetów `4×2` / `2×2` na prawdziwym launcherze Androida, płynność przeciągania Linijki Czytania i odsłuch AudioTrack na urządzeniu, udostępnianie PNG przez systemowy arkusz `FileProvider`, migracja SQLite `v10 → v11` z rzeczywistą bazą użytkownika, logowanie/pobieranie z zewnętrznych kont Z-Library/Anna’s Archive, realny serwer WebDAV oraz podpis produkcyjny (*release keystore*).
