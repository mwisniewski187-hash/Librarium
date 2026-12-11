# Librarium 0.34 — nawigacja i stabilność czytnika

## Zakres

- **EPUB:** wybór wyniku wyszukiwania w innym rozdziale jest odkładany do momentu zakończenia ładowania i pomiaru układu nowego rozdziału. Dawny zapisany DOM-anchor nie nadpisuje miejsca wybranego przez czytelnika. Tak samo obsługiwane są zakładki i przełączanie między trybem stronicowym a ciągłym przewijaniem.
- **Zakładki:** lista otrzymała dodawanie bieżącego miejsca, zmianę nazwy i usunięcie z potwierdzeniem. Operacje bazodanowe sprawdzają identyfikator książki i zachowują zapisaną pozycję.
- **PDF:** dokładny numer strony można wpisać klawiaturą lub ustawić suwakiem. Niepoprawny numer blokuje nawigację zamiast przeskakiwać do innej strony.
- **PDF — wydajność:** limit 4096 px na krawędź oraz 8 mln pikseli bitmapy chroni przed niekontrolowanymi alokacjami w miniaturach, OCR i dużych dokumentach. Zwolnienie miniatury odczytuje aktualną wartość pamięci obrazu; uszkodzona strona wyświetla komunikat zamiast nieskończonego spinnera.

## Testy

- `ReaderJumpTest` — nawigacja między rozdziałami, ograniczanie ułamków, starsze zakładki bez ułamków.
- `PdfPageJumpTest` — pierwszy/ostatni numer strony, niepoprawne znaki, przekroczenie zakresu, wielkie liczby.
- `PdfRenderBudgetTest` — zwykły PDF, bardzo duże strony i skrajne proporcje.
- `LibraryDbMigrationTest` — zmiana i usunięcie zakładki z zachowaniem pozycji, walidacja i izolacja książek.
- Istniejące testy Robolectric/Roborazzi i pełne kontrole CI.

## Ograniczenia

Automatyczne testy na emulatorze Robolectric nie zastępują sprawdzenia gestów i płynności na fizycznym tablecie 13″. Certyfikat debug generowany w CI może się różnić między wydaniami; **przed reinstalacją zrób kopię biblioteki**.
