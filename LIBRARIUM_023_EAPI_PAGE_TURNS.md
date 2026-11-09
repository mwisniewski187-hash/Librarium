# Librarium 0.23 — EAPI, API członkowskie i animacje

## Co zostało dodane
- Z-Library: niezależny klient JSON EAPI, `/eapi/info/domains` (diagnostyka), `/eapi/user/login` (logowanie, jeśli usługa je dopuszcza), wprowadzenie istniejących tokenów `remix_userid` i `remix_userkey`, weryfikacja przez `/eapi/user/profile`, `/eapi/book/search`, pobieranie autoryzowanego URL z `/eapi/book/{id}/{hash}/file`.
- Z-Library: sesje przechowywane wyłącznie w pamięci aplikacji. Wpisany login, hasło lub token nie są zapisywane w preferencjach ani WorkManager. Bez aktywnej i zweryfikowanej sesji pobieranie jest zablokowane.
- Anna’s Archive: API członkowskie `/dyn/api/fast_download.json` po MD5 (32 znaki) i kluczu członkowskim, formularz użytkownika i pobieranie EPUB/PDF wybranego formatu. Nie ma stabilnego publicznego API wyszukiwania: w tym zakresie pozostaje wyszukiwanie w przeglądarce.
- EPUB: host-side JavaScript wykorzystujący `requestAnimationFrame` i krzywą ease-in-out cubic, anulowanie poprzedniego ruchu, efekt krawędzi kartki bez obracania całego tekstu, regulowany czas 120–850 ms, respektowanie ograniczeń ruchu Android.
- Natywny podgląd ekranów kont i API, testy parserów JSON oraz skryptów animacji.

## Testy live 9.11.2026, wyłącznie endpointy bez konta
- `GET https://z-library.ec/eapi/info/domains`: HTTP 200; poprawny JSON `success=1` z listą domen.
- `POST https://z-library.ec/eapi/book/search` z tytułem *Pride and Prejudice*: HTTP 200; poprawny JSON `success=1` i książki zawierające `id`, `hash`, `extension`, `href`.
- `GET https://annas-archive.gd/dyn/api/fast_download.json` bez parametrów: HTTP 400; opis API wymaga `md5` i `key`. Nie testowano prywatnego konta.
- `z-lib.gd`: zewnętrzna próba pobrania diagnostyki przekroczyła limit czasu; tej domeny nie potwierdzono.

## Czego nie deklarujemy
- Nie testowano loginu ani pobrania kontem Z-Library, bo brak prywatnych tokenów użytkownika. Część kont odrzucana jest na nieoficjalnym EAPI login mimo poprawnych danych; aplikacja może przyjąć autoryzowane tokeny sesji.
- Nie testowano członkowskiego pobierania z Anna’s Archive, bo brak klucza API i MD5 legalnego pliku testowego. Nie omijamy mechanizmów dostępu, CAPTCHA ani limitów.
- Nie testowano płynności animacji na fizycznym tablecie 13″; testy JVM i natywne zrzuty Compose nie mierzą klatek WebView.
- Domeny mogą się zmieniać. Użytkownik sam wprowadza i weryfikuje domenę; login/klucz należy wysyłać wyłącznie do zaufanego serwera.
- Linki API mogą wygasać lub być niedostępne; pliki muszą przejść weryfikację EPUB/PDF przed importem.

## Kryterium wydania
GitHub Actions na commit końcowy: assembleDebug, testDebugUnitTest, lintDebug, natywne testy wizualne, artefakt APK i kontrole podpisu. Wyniki udostępniać dopiero po zakończeniu przebiegu.

PR: https://github.com/mwisniewski187-hash/Librarium/pull/21
