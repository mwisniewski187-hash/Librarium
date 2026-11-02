# Librarium 0.9 — Reader Studio (31.10.2026)

## Natywny Android
- Dodano sześć par tła i tekstu w `ReadingPalette.kt`: Papier, Noc, Sepia, AMOLED, Szałwia, Łupek; kontrast każdego motywu >= 7:1 (test Kotlin).
- EPUB HTML: wymuszenie spójnej czytelności p, span, h1–h6, font, tekstu linków i większości elementów blokowych nawet przy zewnętrznych stylach ebooka.
- Zmieniono natywne kolory powierzchni i ikon sterujących czytnikiem zgodnie z aktywnym motywem.
- Dodano wybór animacji: wyłączona / płynne przesuwanie / delikatny efekt kartki (CSS + WebView). To nie jest pełna fizyczna symulacja zaginania kartki.
- Rozbudowano panel Aa o sześć motywów oraz wybór animacji.
- Ustawienia główne: domyślny motyw nowych książek, dwustronicowość, animacje, marginesy, interlinia, rozmiar pisma. Dotychczasowe ustawienia konkretnego tytułu mają pierwszeństwo.
- Podniesiono numer wersji źródeł do 0.9.

## Podgląd przeglądarkowy (oddzielny frontend demonstracyjny)
- Zbudowano Reader Studio 0.9 z rozbudowaną biblioteką, kaflami, filtrowaniem, sortowaniem i listą.
- Ustawienia w siedmiu kategoriach i panel Aa edytują rzeczywiste style tekstu podglądu.
- Przejścia stron: animacja kartki 3D, przesuwanie, zanikanie i wyłączona animacja.
- Sześć tematów z oddzielnymi własnościami `--paper`, `--paper-ink` oraz zgodnym kolorem linków, niezależnymi od motywu aplikacji.
- Czytnik 1/2-stronicowy, tryb skupienia, skróty klawiatury, przykładowy spis treści, lokalne notatki i zakładki, statystyki demo, responsywny tryb telefon/tablet.
- Preferencje webowe przechowywane lokalnie w przeglądarce.

## Testy
- `scripts/verify-core.sh`: parser EPUB, pozycje, układ strony, linki, sześć par kolorów; PASS.
- Automatyczne testy przeglądarkowe Chromium: wszystkie sześć par fg/bg, przechodzenie stron, nawigacja, notatki i widok telefonu; PASS.
- Brak Android SDK / kompilacji instrumentacyjnej — nie deklarujemy zweryfikowanego APK.

## Ważne ograniczenia
- Pełna animacja 3D pokazana w HTML nie jest tożsama z delikatniejszym efektem CSS wewnątrz natywnego WebView.
- Ekrany zdalnego katalogu w podglądzie są demonstracyjne, nie pobierają ebooków.
- Zaawansowane ustawienia gestów, notatki i część opcji z webowego UI mogą nie mieć jeszcze natywnych odpowiedników.
