# Librarium 0.8.0 — Atelier UI

## Zmiany w natywnej aplikacji Android

- Nowy, spójny system kolorów w dwóch motywach (ciepłe jasne tło, leśna zieleń, mosiężne akcenty; ciemny motyw z poprawionym kontrastem).
- Odnowiony pasek marki i nagłówki wykorzystujące typografię szeryfową. Interfejs jest projektowany dla szerokiego okna na 13-calowym tablecie, ale adaptuje się też do telefonu.
- Nowy ekran **Biblioteka** z kartą „Wróć do historii”, prawdziwą ostatnio otwieraną książką (gdy istnieje), mniejszymi kartami statystyk i wygodną siatką okładek.
- Przełączanie widoku biblioteki między siatką i listą oraz filtry: Wszystkie, Czytane, EPUB, PDF.
- Lepsze działanie wyszukiwania i sortowania; logika wydzielona do `LibraryShelf` i objęta testami JVM.
- Zastępcze okładki stylizowane na drukowane wydania: delikatne obramowanie, gradient, szeryfowe tytuły.
- Dodano dwustopniowe potwierdzanie usunięcia książki i pliku (przypadkowy klik nie kasuje danych).
- Ekran Odkrywaj otrzymał wprowadzającą kartę i spójniejsze nagłówki, ekran Ustawienia — sekcje z zaokrąglonym tłem i podpis wersji.
- Delikatnie ulepszony pasek czytnika oraz panel personalizacji tekstu.
- Nowy podgląd kierunku projektowego: `preview/atelier.html` (samodzielny, interaktywny HTML). Podgląd nie uruchamia kodu Android i nie łączy się z katalogami online.

## Weryfikacja

- `bash scripts/verify-core.sh`: PASS (EPUB, wyszukiwanie, PDF spread, pozycje, TTS, URL, nowy filtr biblioteki).
- HTML: sprawdzenie składni JS przez `node --check` — PASS.
- Nie wykonywano kompilacji Android Gradle/uruchomienia APK: brak lokalnego Android SDK oraz zależności Android/Compose w środowisku.
- Integracja Z-Library nie została ponownie weryfikowana. Tak jak w wersji 0.7, jest eksperymentalna.

## Co dalej

1. Uruchomić `:app:assembleDebug` w Android Studio lub GitHub Actions i naprawić błędy kompilacji, jeśli wystąpią.
2. Testować czytanie EPUB/PDF na prawdziwym tablecie ~13″ w orientacji pionowej i poziomej.
3. Dopracować panel sterowania czytnikiem i system czcionek po weryfikacji rzeczywistych ograniczeń WebView.
