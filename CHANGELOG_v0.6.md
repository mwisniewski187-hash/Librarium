# Librarium 0.6 — czytanie na tablecie 13 cali

## Funkcje dodane w źródłach

1. **Czytnik PDF jak papierowa książka.** W trybie poziomym na dużym ekranie pierwsza strona wyświetla się samotnie po prawej; kolejne strony układają się parami 2–3, 4–5 itd. Przyciski nawigacji, licznik stron i przechodzenie do strony wykorzystują tę samą logikę. W pionie pozostaje jedna strona.
2. **Ograniczenie przesuwania PDF po powiększeniu.** Przesunięcie jest ograniczone do aktualnego przybliżenia i powierzchni ekranu, co zmniejsza ryzyko zgubienia strony poza widocznym obszarem.
3. **Cztery profile tekstu EPUB.** Klasyczna książka, Komfort na tablecie, Czytanie nocne i Większy tekst. Profil ustawia jednocześnie rozmiar, szerokość kolumny, margines, interlinię, motyw i krój pisma. Wartości zapisywane są osobno dla każdej książki.
4. **Jasność ekranu w czytniku.** Regulacja 5–100% lub automatycznie zgodnie z ustawieniami Androida. Po opuszczeniu czytnika aplikacja przywraca poprzednią jasność okna, bez zmiany systemowych ustawień wyświetlacza.
5. **Przywracanie pozycji EPUB w trybie ciągłym.** Pozycja jest zapisywana jako ułamek przewinięcia rozdziału, a nie tylko liczba pikseli. Po zmianie fontu lub orientacji przywracana jest przybliżona pozycja w tekście.
6. **Precyzyjniejsze wyszukiwanie EPUB.** Wyniki mają także przybliżony współczynnik położenia w rozdziale; wybranie wyniku prowadzi do właściwej okolicy, zamiast na początek rozdziału. To nadal przybliżenie, nie pełny standard EPUB CFI.
7. **Zakładki w trybie przewijania.** Oprócz starych pozycji pikselowych mogą zapisywać ułamek rozdziału.
8. **Systemowy przycisk Wstecz.** Zamykanie czytnika zapisuje pozycję, a w trybie skupienia pierwsze naciśnięcie przywraca interfejs.
9. **Widoczność silników TTS na Androidzie 11+.** Dodano deklarację `TTS_SERVICE` do manifestu.

## Poprawki weryfikacji

- Dodano `PdfSpread.kt` oraz `ReadingPreset.kt` jako niezależne od Androida moduły logiki.
- Rozszerzono `ReadingPosition.kt` o frakcję przewijania i zabezpieczenie niepoprawnych wartości (`NaN`).
- Dodano jednostkowe testy JUnit `TabletReadingTest.kt` i testy uruchamiane bez Android SDK w `scripts/VerifyCore.kt`.
- Numer wersji Android zmieniono na 0.6.0-tablet (`versionCode=6`).

## Co **zostało** sprawdzone

- Kompilacja modułów czystego Kotlina oraz uruchomienie `bash scripts/verify-core.sh` — **PASS**.
- Składnia XML manifestu — **PASS**.
- Integralność ZIP oraz obecność kodu/zasobów — kontrola przed wydaniem.

## Co **nie zostało** sprawdzone

- Kompilacja aplikacji Android/Compose (w środowisku nie ma Android SDK, Gradle ani pobranych bibliotek).
- Uruchomienie czytnika na fizycznym tablecie 13″ oraz realne obliczanie paginacji WebView.
- Pobieranie z Gutenberg i działanie nieoficjalnego adaptera Z-Library na żywym API.
- Długotrwała stabilność, wydajność PDF i dostępność w trybie TalkBack.

Wersja 0.6 to **pakiet źródłowy**, nie instalacyjne APK. Nie wolno interpretować wyników lokalnych testów czystego Kotlina jako potwierdzenia działania aplikacji na Androidzie.
