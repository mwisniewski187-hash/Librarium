# Librarium — natywny czytnik EPUB/PDF na Androida

**Kod w tej gałęzi:** v0.16 Research Desk — podkreślenia EPUB, edycja notatek, dziennik, eksport Markdown/JSON i TTS z timerem. [Opis wydania](RESEARCH_DESK_016.md). **Ostatnie wydanie w `main`:** v0.15 (do czasu zatwierdzenia PR i testów). [Plan 0.14–0.20](ROADMAP_LIBRARIUM_2_0.md) · [Zadania](https://github.com/mwisniewski187-hash/Librarium/issues) · [Kompilacje](https://github.com/mwisniewski187-hash/Librarium/actions). Funkcje dalszych wydań są tylko planem. Test na fizycznym 13-calowym tablecie jest nadal wymagany.

---

## Historyczne opisy wersji (poniżej)

# Librarium 0.10 — Reader Experience (Android)

Nowości: responsywne rozkładówki EPUB, własny profil typografii, przypisy bieżącego rozdziału w panelu bocznym, lokalne notatki z cytatami, słownik i tłumaczenie przez świadomie otwieraną zewnętrzną przeglądarkę oraz ręczne przycinanie marginesów PDF. Zachowano tryb skupienia i animacje stron.

Szczegółowy zakres, bezpieczeństwo danych i ograniczenia: [READER_EXPERIENCE_010.md](READER_EXPERIENCE_010.md).

Ostrzeżenie: build APK i testy JVM nie zastępują sprawdzenia działania WebView, PDF i migracji SQLite na rzeczywistym tablecie.

---

# Librarium 0.8 — Atelier UI (projekt źródłowy Android)

**Nowości:** odnowiony interfejs biblioteki i tryb ciemny, półka z filtrowaniem EPUB/PDF, siatka/lista, wyróżniona aktualnie czytana książka, nowe okładki zastępcze i system typografii. Podgląd stylistyki: `preview/atelier.html` — otwórz w przeglądarce. **Podgląd HTML nie jest aplikacją Android ani dowodem działania APK.**

Najważniejsze ograniczenie: źródła i lokalne testy JVM są dostępne, ale APK nie zostało jeszcze skompilowane ani uruchomione w emulatorze. Uruchom workflow `.github/workflows/android-apk.yml` lub otwórz projekt w Android Studio, aby zweryfikować zgodność zależności.

## Testy bez Android SDK

```bash
bash scripts/verify-core.sh
```

Pełna lista zmian: `CHANGELOG_v0.8.md`.

---

# Librarium 0.6 — tablet-first reader for Android

Natywna aplikacja Android (Kotlin + Jetpack Compose), zaprojektowana przede wszystkim do wygodnego czytania EPUB i PDF na 13-calowym tablecie. Biblioteka działa offline; internet wymagany jest tylko do wyszukiwania i pobierania książek.

**Status (25 października 2026): źródła do kompilacji, nie zweryfikowany APK.** Zostały wykonane lokalne testy czystych modułów Kotlin/JVM, parsera EPUB, pozycjonowania, TTS i walidacji URL. W środowisku przygotowania nie ma Android SDK, Gradle ani sieciowego dostępu do repozytoriów Gradle/Google Maven. W konsekwencji **nie zbudowano APK, nie wykonano testów na tablecie, nie zweryfikowano integracji online**. Konfiguracja GitHub Actions podejmuje kompilację i publikuje APK tylko po pomyślnym buildzie.

## Aktualizacja 0.6

- Tabletowy PDF: pojedyncza okładka po prawej oraz kolejne rozkładówki 2–3, 4–5 itd.; ograniczony pan po powiększeniu.
- Cztery profile wyglądu tekstu i regulacja jasności wyłącznie dla okna czytnika (bez zmiany systemowej jasności urządzenia).
- Zachowanie względnej pozycji także w trybie przewijania; ulepszona nawigacja z wyników wyszukiwania; niezależne zakładki.
- Poprawny systemowy Wstecz, widoczność silników TTS na Androidzie 11+.
- Szczegóły: `CHANGELOG_v0.6.md`; instrukcja testów: `BUILD_AND_TEST.md`.

## Główne funkcje zaimplementowane w kodzie

- Import niezaszyfrowanych EPUB i PDF przez systemowy wybór pliku, limit 150 MB, podstawowa weryfikacja formatów.
- Offline biblioteka SQLite, siatka okładek na tablecie, wyszukiwanie tytułów, sortowanie, usuwanie, ostatnio czytane; automatyczny import prawdziwego EPUB testowego na pierwsze uruchomienie.
- Wykrywanie duplikatów po SHA-256. Migracja bazy SQLite z wersji 1 → 3 bez kasowania istniejących książek.
- EPUB: XHTML/CSS WebView z ograniczoną polityką zasobów, przewijanie i tryb stronicowany, rozkładówka dwustronicowa na szerokim ekranie (>= 840 dp), spis treści, wyszukiwanie w całej książce, zakładki, klawisze i gesty.
- Zapis pozycji w postaci **ułamka rozdziału**, a nie wyłącznie numeru strony: po zmianie orientacji, marginesów lub fontu czytnik oblicza przybliżoną nową pozycję. Pozycja zakładki może również przechowywać ułamek rozdziału. Wyszukiwanie prowadzi do rozdziału, nie precyzyjnej lokalizacji wystąpienia.
- Personalizacja: papier, sepia, ciemny motyw, fonty, interlinia, szerokość tekstu, marginesy, pełnoekranowy tryb skupienia; preferencje przypisane do książki.
- PDF: natywny PdfRenderer, zoom/pan, dwie strony jednocześnie na szerokim ekranie, wybór numeru strony przez suwak.
- Android TTS z podziałem długich rozdziałów na porcje, czas sesji czytelniczych oraz statystyki łączne.
- Katalog Gutendex / Project Gutenberg z wyszukiwaniem i plikami do pobrania; eksperymentalny adapter Z-Library EAPI z konfigurowaną domeną (bez logowania i bez obchodzenia ograniczeń usługi).
- Trwała kolejka pobrań `WorkManager 2.12.0`: próba odzyskania pracy po usunięciu Activity/rotacji/restartach procesu, warunek dostępności sieci, postęp, anulowanie, import pobranych plików. **Nie oznacza to, że wszystkie zadania będą działały w każdych warunkach po wymuszonym zatrzymaniu aplikacji.**
- Kontrola HTTPS, hosta źródła i przekierowań, limit wielkości odpowiedzi API oraz pobieranych plików.
- Cache bitmap okładek o budżecie pamięci 24 MB.

## Ograniczenia

1. **Brak zweryfikowanego APK**. Dopiero kompilacja w CI/Android Studio pokaże ewentualne błędy integracji bibliotek.
2. EPUB korzysta z własnego parsera + WebView, a **nie Readium**. Niektóre zaawansowane publikacje EPUB3, layout CSS i odnośniki mogą nie działać poprawnie. Dwustronicowe stronicowanie wymaga testów na docelowym tablecie.
3. Dokładna pozycja tekstu może się nieznacznie zmienić po reflow. Wyszukiwanie w całym EPUB zwraca fragmenty i indeksy rozdziałów.
4. PDF nie ma reflow, adnotacji rysikiem ani OCR. Renderowanie rozkładówki jest oparte na dwóch bitmapach.
5. Z-Library to nieoficjalny, **nieprzetestowany** adapter. Nie ma logowania ani gwarancji wyszukiwania/pobierania. API musi rzeczywiście zwracać bezpośrednie linki HTTPS. Nie ma obchodzenia DRM/CAPTCHA, limitów ani prawa autorskiego.
6. Nie ma jeszcze synchronizacji kont, OPDS, trwałych odręcznych notatek czy pełnego silnika zakładek CFI.

## Budowa APK w GitHub Actions — bez lokalnego Android Studio

1. Rozpakuj paczkę ZIP. Repozytorium Git powinno zawierać **zawartość katalogu `Librarium` w katalogu głównym**, np. pliki `settings.gradle.kts`, `app`, `.github`.
2. Utwórz prywatne repozytorium GitHub. Z wnętrza katalogu `Librarium` wykonaj:

   ```bash
   git init
   git add .
   git commit -m "Librarium 0.6"
   git branch -M main
   git remote add origin https://github.com/TWOJ_LOGIN/librarium.git
   git push -u origin main
   ```

3. GitHub → repozytorium → **Actions → Build Librarium APK → Run workflow** (lub poczekaj na workflow wywołany push).
4. Jeśli zadanie *Compile, unit tests and static analysis* zakończy się powodzeniem, w dolnej części podsumowania pobierz artefakt **`librarium-debug-apk`**, rozpakuj i zainstaluj `app-debug.apk` na tablecie. Nie instaluj aplikacji wrażliwych na dane, dopóki nie przejdzie testów bezpieczeństwa i użyteczności.
5. Przy nieudanym buildzie otwórz log błędu. Nie będzie artefaktu APK, dopóki błędy nie zostaną naprawione.

Workflow wykorzystuje **Gradle 8.11.1 / Android Gradle Plugin 8.9.2 / Kotlin 2.2.21 / JDK 17 / Android SDK 35**. Kotlin 2.2.21 jest deklarowaną przez JetBrains kombinacją kompatybilną z AGP 8.9 i Gradle 8.11.1. Compose BOM to 2025.04.01; nowe API Compose wymagające wyższych SDK nie są używane.

**Android Studio:** otwórz folder projektu `Librarium`, skonfiguruj SDK 35 / Gradle 8.11.1 / JDK 17. Archiwum nie zawiera binarnego `gradle-wrapper.jar`; lokalnie potrzebna jest dystrybucja Gradle. W trybie offline Gradle nie pobierze zależności.

## Testy lokalne JVM

```bash
bash scripts/verify-core.sh
```

Wymagane `kotlinc` i `kotlin`. Testuje parser EPUB na prawdziwym pliku, spis treści i wyszukiwanie, podstawy paginacji i przepływu, reguły rozkładówki, lokalizator pozycji, TTS oraz politykę publicznych HTTPS URL. Testy nie obejmują Android SDK, Compose, Workerów ani sieci. W GitHub CI dodano `testDebugUnitTest`, `lintDebug` i `assembleDebug`.

## Struktura

```
app/src/main/java/pl/librarium/
  MainActivity.kt               UI biblioteki, dostawcy, pobrania, ustawienia
  data/LibraryDb.kt             SQLite schema 3, zakładki, statystyki
  data/BookImporter.kt          EPUB/PDF import, walidacja, SHA-256
  network/RemoteCatalog.kt      Gutendex/Z-Library EAPI, pobieranie
  network/BookDownloadWorker.kt WorkManager download/autoimport
  network/SafeSourceUrl.kt      kontrola HTTPS, hostów i przekierowań
  reader/EpubArchive.kt         odczyt ZIP/OPF/spine/nav/search
  reader/ReaderScreen.kt        EPUB paginacja, TTS, PDF i dialogi
  reader/ReadingPosition.kt     zapis pozycji odporny na reflow
  reader/PageLayout.kt          wybór jednej/dwóch stron
  reader/SpeechChunks.kt        porcjowanie TTS
.github/workflows/android-apk.yml
scripts/verify-core.sh
preview/                        archiwalne podglądy HTML (nie są aplikacją Android)
samples/Witaj_w_Librarium.epub
```

## Źródła technologiczne

- [Dokumentacja WorkManager](https://developer.android.com/jetpack/androidx/releases/work)
- [Kotlin/Gradle/AGP compatibility](https://kotlinlang.org/docs/gradle-configure-project.html)
- [Gutendex](https://gutendex.com/)
- [Nieoficjalna dokumentacja EAPI Z-Library](https://github.com/baroxyton/zlibrary-eapi-documentation)

Wersja 0.4 to kolejny etap rozwoju rzeczywistego kodu Android, **nie potwierdzona produkcyjna aplikacja**. Następny etap prac: przeprowadzenie faktycznej kompilacji, naprawa błędów CI, przetestowanie gestów/rozkładówek na 13-calowym tablecie, następnie przejście na stabilny silnik EPUB (np. Readium) i dalszy QA.

## Wersja 0.5 — dodatkowe funkcje
Czytnik EPUB wyświetla orientacyjny czas pozostały do końca książki, na podstawie liczby słów i tempa 220 słów/min. Szczegóły: `CHANGELOG_v0.5.md`. Workflow zachowuje raporty błędów budowy jako artefakt `librarium-build-diagnostics`. APK nadal nie zostało skompilowane w tym środowisku.


## Reader Studio 0.9
Nowy podgląd: `preview/index.html`; opis zmian: `CHANGELOG_v0.9.md`; instrukcja: `READER_STUDIO_09.md`. Kompilacja Android APK nie została zweryfikowana w tym środowisku.
