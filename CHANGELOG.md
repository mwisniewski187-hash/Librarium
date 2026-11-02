# Historia zmian Librarium

## 0.4.0 — Tablet Edition / reliability (24.10.2026)

### Nowe funkcje w kodzie natywnym
- Długotrwała kolejka pobierania przez AndroidX WorkManager 2.12.0 (połączenie internetowe, postęp, status, anulowanie i automatyczny import po sukcesie) zamiast coroutine powiązanego z ekranem.
- Biblioteka usuwa zduplikowane importy przy użyciu SHA-256 i unikatowego indeksu SQLite; migracja schematu do wersji 3.
- Zakładki potrafią przechowywać frakcję rozdziału; powrót do czytania i otwarcie po obrocie/zmianie fontu przeliczają przybliżoną pozycję do nowego numeru strony.
- Wyszukiwanie offline tekstu w całym EPUB, podgląd fragmentu i przejście do rozdziału.
- Statystyka sumy sesji czytania (sekundy, wyświetlane godziny/minuty).
- PDF w układzie dwustronicowym na szerokich ekranach, opcja przejścia do numeru strony przez suwak.
- Sortowanie biblioteki po dacie, tytule, autorze i czasie ostatniego czytania.
- Cache 24 MB bitmap okładek ograniczający dekodowanie PDF i EPUB na przewijanej półce.
- Limit odpowiedzi katalogu przed odczytaniem pełnej treści; HTTPS i walidacja domen przy pobieraniu/przekierowaniach.
- Podniesiona wersja Kotlin do 2.2.21 zgodna z AGP 8.9 i Gradle 8.11.1; dodano testy JVM i lint w CI.

### Zweryfikowano w środowisku
- `bash scripts/verify-core.sh` PASS (EPUB, wyszukiwanie, CSS stron, lokalizator reflow, TTS, bezpieczne URL).
- Sprawdzono poprawność podstawowego XML w AndroidManifest i zasobach.
- Uwaga: to testy modułów JVM i plików źródłowych, **nie kompilacja aplikacji Android**.

### Nadal nieweryfikowane
- Rzeczywisty APK / build Gradle, testy Compose, Android WebView, WorkManager i działanie na tablecie 13″.
- Aktualne działanie API Z-Library oraz pobieranie z katalogów.

## 0.3.0 — Tablet Reader
- Pierwszy mechanizm natywnej paginacji EPUB WebView, dwie kolumny, gesty, przyciski i spis treści.
- Książka testowa w assets, TTS porcjowane, tabletowa półka.

## 0.2 — Tablet Preview
- Interaktywny podgląd HTML dla dużego tabletu; nie był aplikacją natywną.

## 0.1 — MVP
- Parser EPUB, import offline, PDF, biblioteka i pierwsza integracja katalogów.
