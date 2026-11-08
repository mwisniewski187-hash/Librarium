# Stan Librarium — 0.16 Research Desk

## Ukończone w kodzie

- 0.13: biblioteka offline EPUB/PDF, kolekcje, statusy czytania, notatki i historia.
- 0.14: eksport ZIP i scalające przywracanie książek, zakładek, notatek, półek, preferencji. Kontrola sum SHA-256 i limitów danych.
- 0.15: dodatkowe kotwice akapitów EPUB i powrót po zmianie typografii; strefy dotyku i opcja ograniczenia animacji.
- 0.16 (gałąź bieżąca): trwałe podkreślenia w 4 kolorach z fragmentem i zakotwiczeniem DOM, edycja i filtrowanie podkreśleń oraz notatek, precyzyjny powrót do cytatu, Markdown/JSON, wspólny dziennik, TTS z prędkością i timerem, SQLite v6 oraz zgodny wstecz backup.
- Natychmiastowa obsługa offline, tryb dwustronicowy przy odpowiednio szerokim oknie, tekst EPUB w WebView z CSP, PDF przez PdfRenderer, lokalne statystyki i eksperymentalne opcjonalne katalogi.

## Weryfikacja

- Gradle debug APK, testy jednostkowe i sześć stabilnych referencyjnych zrzutów UI przez GitHub Actions.
- Nowe testy 0.16: migracja SQLite 5→6, CRUD podkreśleń, format lokatorów, eksport, archiwum z podkreśleniami, natywny zrzut Research Desk (tablet).
- Wynik testów dla 0.16 należy sprawdzić w Actions dla końcowego SHA i po scaleniu PR.
- Testy na fizycznym tablecie 13 cali, w tym selekcji WebView, przerwania backupu i large-file PDF, pozostają do przeprowadzenia.

## Znane ograniczenia

- Zakotwiczenie zaznaczeń działa dla stabilnej struktury XHTML. To nie jest przenośny EPUB CFI.
- Kolorowe zaznaczenia w tekście wymagają Android WebView wspierającego CSS Custom Highlight API. Bez tego zapisane wpisy są w panelu.
- Nie ma jeszcze cross-file footnotes, OCR skanów PDF, automatycznego cropu PDF ani synchronizacji między urządzeniami.
- Z-Library: wyłącznie eksperymentalny adapter z konfigurowalnym źródłem, brak potwierdzonego niezawodnego API.
- Eksport przez Sharesheet ograniczony do 180 tys. znaków; do kopii całej biblioteki należy użyć ZIP w ustawieniach.
- APK debug może mieć inny podpis niż poprzednia instalacja. Nie odinstalowuj wersji z danymi bez sprawdzonej kopii.

## Kolejne etapy

Plan dużych aktualizacji [Librarium 2.0](ROADMAP_LIBRARIUM_2_0.md): 0.17 Intelligent PDF, 0.18 katalogi, 0.19 tablet UI, 0.20 wydanie podpisane. Niezrealizowanych pozycji nie należy przedstawiać jako funkcjonujących.

Zobacz też [opis 0.16](RESEARCH_DESK_016.md) i [GitHub Actions](https://github.com/mwisniewski187-hash/Librarium/actions).