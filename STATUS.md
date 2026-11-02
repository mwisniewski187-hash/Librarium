# Stan aktualny — Librarium v0.4.0

**Możliwe do pobrania:** kompletne źródła Android ZIP, podglądy HTML (archiwalne), testowy EPUB i GitHub Actions.

**Zrealizowano w kodzie:** obsługa EPUB/PDF, biblioteka i import, wykrywanie duplikatów, pamięć pozycji czytania po reflow, offline full-book search, czytanie dwustronicowe, personalizacja, nawigacja i zakładki, TTS, czytanie PDF na tablecie, WorkManager, historia pobrań, statystyki czasu, walidacja URL.

**Rzeczywiście sprawdzono:** czysto JVM: parser EPUB/spis treści/wyszukiwanie, CSS paginacji, matematyka reflow, polityka HTTPS, segmentacja TTS. Podstawowe pliki XML są parsowalne.

**Niesprawdzone:** cały Android APK, Gradle/SDK/Compose, integracja Z-Library, powiadomienia/ograniczenia działania zadań w tle oraz PDF/EPUB na 13-calowym tablecie.

**Bloker wydania produkcyjnego:** kompilacja i test aplikacji. Przygotowano workflow `.github/workflows/android-apk.yml`, który podejmie ten test w środowisku GitHub Actions. Przed użyciem jako głównego czytnika należy zweryfikować działanie i zgodność z publikacjami EPUB3 oraz danymi użytkownika.
