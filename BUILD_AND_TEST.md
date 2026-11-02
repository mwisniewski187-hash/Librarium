# Librarium 0.6 — kompilacja i kontrola

## Weryfikacja możliwa bez Android SDK

Z folderu `Librarium`:

```bash
bash scripts/verify-core.sh
```

Wymagane `kotlinc` i `kotlin`. Skrypt kompiluje parser i czyste moduły Kotlin, analizuje przykładowy plik `samples/Witaj_w_Librarium.epub`, testuje nawigację PDF, procentową pozycję czytania, profile typografii, TTS i bezpieczeństwo URL.

## APK bez lokalnego Android Studio

1. Utwórz repozytorium GitHub z zawartością tego folderu w katalogu głównym.
2. Workflow `.github/workflows/android-apk.yml` instaluje Android SDK 35, JDK 17 i Gradle 8.11.1.
3. Uruchom **Actions → Build Librarium APK → Run workflow**.
4. Po powodzeniu `:app:testDebugUnitTest`, `:app:lintDebug` i `:app:assembleDebug` pobierz artefakt `librarium-debug-apk`.
5. Jeśli kompilacja się nie powiedzie, przejrzyj logi i artefakt `librarium-build-diagnostics`. Nie zakładaj, że istnieje APK, dopóki workflow nie przejdzie.

## Android Studio

Otwórz folder `Librarium` w Android Studio. Użyj JDK 17, Android SDK platform 35 i Gradle 8.11.1. Projekt nie zawiera `gradle-wrapper.jar`; lokalnie potrzebna jest dostępna dystrybucja Gradle lub wygenerowany wrapper. Polecenia:

```bash
gradle :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Po udanej kompilacji plik: `app/build/outputs/apk/debug/app-debug.apk`.

## Minimalny test na 13-calowym tablecie

1. Uruchom Librarium, otwórz książkę „Witaj w Librarium”.
2. Zmień tryb EPUB na „Strony”; w poziomie włącz dwie strony.
3. Przejdź do środka rozdziału; zmień profil z „Klasyczna książka” na „Komfort na tablecie”, obróć ekran i sprawdź przywrócenie pozycji.
4. Utwórz zakładkę, przejdź do kolejnego rozdziału, wróć do zakładki.
5. Wypróbuj przewijanie ciągłe i jasność okna; po opuszczeniu czytnika jasność systemowa powinna wrócić.
6. Zaimportuj własny DRM-free PDF. Poziomo sprawdź osobną okładkę i rozkładówki 2–3, 4–5; przetestuj zoom/pan oraz skok do strony.
7. Sprawdź działanie systemowego przycisku Wstecz i powrót do czytania po ponownym otwarciu.
8. Przeprowadź testy na legalnie udostępnionych plikach, bez obchodzenia DRM.

**Ograniczenie:** EPUB wykorzystuje własny parser + WebView, nie Readium. Poprawna kompilacja nie dowodzi poprawności zaawansowanych publikacji EPUB3. Warto w kolejnej iteracji zastąpić ten silnik dojrzałym komponentem, jeśli testy na tablecie ujawnią problemy z paginacją.
