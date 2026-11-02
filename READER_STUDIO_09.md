# Librarium — Reader Studio 0.9

## Podgląd
Uruchom `preview/index.html` lub `preview/atelier-v09.html` w przeglądarce. Wybierz Bibliotekę, otwórz książkę, użyj Aa i sprawdź sześć motywów oraz przejścia stron. W podglądzie są autorskie teksty próbne, okładki stylizowane i demonstracyjne statystyki — żadna książka nie jest pobierana ze źródeł online.

## Projekt Android
Źródła: `app/src/main/java/pl/librarium/`. Wymagany Android SDK 35, JDK 17, Gradle i zależności Compose. Docelowe budowanie: `.github/workflows/android-apk.yml` lub Android Studio. Brak zweryfikowanej kompilacji w tym środowisku.

## Motywy
`ReadingPalettes.choices` zawiera sześć kolorów papieru i tekstu. Obie warstwy — WebView EPUB i natywny pasek przycisków — korzystają z tej samej palety. Nawet gdy EPUB zawiera sztywno zdefiniowaną biel w tagach tekstowych, arkusz czytnika wymusza właściwy kolor tekstu dla większości elementów HTML. Złożone, niestandardowe EPUB-y wymagają testów na urządzeniu.

## Domyślne ustawienia
Główne: Ustawienia → Domyślne ustawienia nowych książek. W czytniku: Aa → konkretna książka. Kolory i animacje zapisują się w `reader_settings`.

## Ograniczenie animacji
W przeglądarce kartka 3D to CSS `rotateY`. W Android WebView animacja „Kartka” to łagodniejszy obrót kartki z cieniem i płynny przesuw tekstu. Prawdziwy page curl wymaga oddzielnego silnika / renderowania obydwu stron.

## Testy
`scripts/verify-core.sh` testuje Kotlin bez Android SDK. Podgląd był również sprawdzany w Chromium. Nie zweryfikowano kompilacji natywnego APK.
