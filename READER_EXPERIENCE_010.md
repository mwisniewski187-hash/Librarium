# Librarium 0.10 — Reader Experience (gałąź rozwojowa)

Ta iteracja dotyczy natywnego kodu Android, a nie podglądu HTML.

## Wdrożone w tej gałęzi
- Inteligentny układ EPUB: automatyczny wybór jednej lub dwóch stron według szerokości okna (również split-screen), z ręcznym przełączeniem.
- Profile typografii: istniejące profile czytania + zapis i odczyt własnego profilu (czcionka, marginesy, interlinia, szerokość tekstu i motyw).
- Przypisy: osobny panel z prawej strony na tablecie, obsługujący przypisy z odnośnikami `#identyfikator` w bieżącym dokumencie EPUB. Linki prowadzące do innych plików EPUB wymagają późniejszej obsługi.
- Tryb skupienia i animacje kartek: funkcje istniejące już w 0.9, zachowane w 0.10; pozostaje ocena płynności na urządzeniu.
- Słownik/tłumaczenie: zaznaczony tekst można otworzyć w zewnętrznym Wikisłowniku lub Google Translate. To NIE jest słownik offline i nie używa API tłumaczeń; wysłanie tekstu następuje dopiero po kliknięciu przycisku.
- Notatki na marginesie: zapis notatek i cytatów lokalnie w SQLite, lista w wysuwanym panelu, powrót do przybliżonej pozycji EPUB, usuwanie. Migracja bazy 3→4 nie usuwa książek.
- PDF: istniejący układ rozkładówkowy + ręczne przycinanie marginesów 0–12% per książka, z zachowaniem ustawień i możliwością przywrócenia 0%.
- Widok paneli czytelniczych dostosowany do szerokiego ekranu (~13 cali) i telefonu.

## Ograniczenia
- Samo przejście kompilacji APK nie jest testem działania WebView na rzeczywistym tablecie.
- Przypisy między rozdziałami i w innych plikach XHTML EPUB jeszcze nie są obsługiwane w panelu.
- Notatka ma przybliżoną pozycję ułamkową w rozdziale, nie pełny CFI/zakres DOM.
- PDF: przycinanie jest sterowane ręcznie; automatyczne wykrywanie pustych marginesów i pisanie rysikiem nie są jeszcze gotowe.
- Gdy tekst nie jest zaznaczony, można utworzyć własną notatkę do bieżącej pozycji.
- Nie kopiujemy zawartości książek do zewnętrznych usług automatycznie.

## Kontrola
Weryfikacja odbywa się w GitHub Actions przez `:app:assembleDebug`, a wyniki i artefakty znajdują się w zakładce Actions. Testy interfejsu na 13-calowym tablecie wymagają instalacji APK.
