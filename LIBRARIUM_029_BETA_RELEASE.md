# Librarium 0.29.0-beta1 — pakiet 0.24–0.29

Wszystkie moduły rozwijane na gałęzi `feature/rc-quality-gates-20261108`.

## Faktycznie wdrożone

- Reader: bezpieczne otwieranie przypisów z innych plików XHTML w tym samym EPUB, podkreślenia cytatów w czterech kolorach, dostępne w bibliotece wraz z komentarzami, eksport do Markdown.
- PDF: OCR alfabetu łacińskiego na urządzeniu (dołączony model ML Kit), kopiowanie tekstu z bieżącej strony, heurystyczna analiza i przycinanie pustych marginesów. Pozostaje zoom i rozkładówka.
- Biblioteka: lokalny słownik z importu UTF-8 TSV, licznik haseł, odczyt w czytniku offline oraz uwzględnianie haseł w kopiach. Zachowane serie i tagi.
- Źródła: wspólne wyszukiwanie Gutenberg, Wolne Lektury, Open Library i publiczne OPDS (ze świadomym pomijaniem źródeł niedostępnych), filtry EPUB/PDF, autoryzowany OPDS / Calibre-Web Basic HTTPS. Z-Library i Anna’s Archive nadal wymagają sesji/klucza.
- Kopie: przenośny szyfrowany format .lbr (PBKDF2-HMAC-SHA256, AES-256-GCM), odszyfrowanie na innym urządzeniu, dobrowolne codzienne kopie WebDAV przez WorkManager, konfiguracja zabezpieczona Android Keystore.
- UI: na dużym tablecie niedymiący panel boczny (Popup) przypisów, OCR, notatek i słownika; na telefonie dostępny pełnoekranowy dialog. Podgląd HTML ma aktualną prezentację funkcji.
- Podpis: CI przewiduje stały podpis certyfikatem w zaufanym workflow main, po skonfigurowaniu czterech repozytoryjnych sekretów. Build PR nadal debug.

## Ograniczenia i prace nierozwiązane

- **Pełna migracja silnika do Readium Kotlin** nie została wykonana. Aktualne wydanie zachowuje własny silnik EPUB. Readium 3.4.0 wymaga nowszego toolchain niż obecne compileSdk 35.
- **Wielokolumnowe PDF reflow** nie jest jeszcze pełnym reflow; dostępny jest OCR z tekstem w panelu, nie rekonstruowanie całego layoutu dokumentu. OCR obejmuje alfabet łaciński, a jakość zależy od skanu.
- **Słownik offline** wymaga własnego słownika TSV użytkownika. Tłumaczenie całkowicie offline nie jest jeszcze zaimplementowane (nadal dostępna przeglądarka).
- **Automatyczne WebDAV** to zaszyfrowane, codzienne kopie wysyłane jednokierunkowo. Nie ma jeszcze dwukierunkowego rozwiązywania konfliktów ani deduplikacji fragmentów. Dla każdego urządzenia zalecany jest inny plik .lbr.
- **Calibre-Web** jest integrowany przez adres OPDS, nie osobnym API Calibre z zarządzaniem stanem biblioteki.
- **Stały podpis APK** wymaga sekretów `LIBRARIUM_KEYSTORE_B64`, `LIBRARIUM_KEYSTORE_PASSWORD`, `LIBRARIUM_KEY_ALIAS`, `LIBRARIUM_KEY_PASSWORD`. Należy zachować ten sam certyfikat dla wszystkich następnych wydań; bez niego APK debug z CI może mieć zmienny podpis.

Nie wolno deklarować zielonej kompilacji, testów sprzętowych ani działającego APK bez sprawdzenia najnowszych artefaktów GitHub Actions.
