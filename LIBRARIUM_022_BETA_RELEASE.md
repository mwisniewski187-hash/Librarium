# Librarium 0.22.0-beta1 — zakres i status

## Zmiany zaimplementowane

- 0.17: Wolne Lektury (publiczny indeks, lokalne filtrowanie, pobranie opisu EPUB/PDF), Open Library (wyszukiwanie metadanych, strony książek), OPDS 1.2 przez szablon OpenSearch.
- 0.18: zachowany eksperymentalny adapter Z-Library, jawny komunikat o wymaganej domenie i ograniczeniach nieoficjalnego EAPI. Nie twierdzimy, że autoryzowane pobieranie działa.
- 0.19: Anna’s Archive jako otwarcie wyszukiwania w domyślnej przeglądarce po ręcznym wskazaniu zaufanej domeny. Brak automatycznego scrapingu lub omijania ograniczeń.
- 0.20: edycja istniejących notatek na marginesie, tempo Android TTS (0,6–1,8×), wcześniejsze funkcje dwustronicowego EPUB i osi postępu.
- 0.21: schemat SQLite v6, serie i numery tomów, tagi i wyszukiwanie po tytule/autorze/serii/tagach. Bez utraty dotychczasowej biblioteki.
- 0.22: ręczny WebDAV (HTTPS PUT/GET) kopii ZIP, przywracanie przez scalanie, brak przechowywania haseł; OPDS 2.0 JSON. Archiwum v2 zapisuje tagi i serię, można nadal odtwarzać archiwum v1.

## Ograniczenia wersji beta

- Z-Library: nieoficjalny endpoint wyszukiwania; brak stabilnego uwierzytelniania i pobierania dla źródeł wymagających zalogowania.
- Anna’s Archive: brak stabilnego API wyszukiwania — otwieranie strony w przeglądarce. Użytkownik odpowiada za legalność udostępnianych treści.
- Open Library: wyniki metadanych nie gwarantują darmowego EPUB; aplikacja nie obchodzi blokad wypożyczenia/DRM.
- OPDS: publiczne katalogi OPDS 1.2/2.0 z ręcznie wpisanym URL szablonu wyszukiwania; bez OPDS Auth, wykrywania OpenSearch i automatycznego indeksowania.
- Wolne Lektury: indeks może ważyć kilka MB; pobierany raz podczas sesji. Wyniki lokalnie filtrowane, a szczegóły pobierane tylko dla pierwszych dopasowań.
- WebDAV: ręczny eksport/import, nie automatyczny obustronny system rozwiązywania konfliktów. Kopia ZIP nie jest szyfrowana przed wysłaniem, choć transmisja wykorzystuje HTTPS.
- Kompilacja debug podpisywana kluczem środowiska CI; bez trwałego certyfikatu debug urządzenie może wymagać ponownej instalacji. Przed tym zawsze eksportuj kopię.
- Integracje z płatnymi/zmiennymi źródłami wymagają weryfikacji na urządzeniu w dozwolonych kontekstach.

## Kryteria wydania

Wymagane: `assembleDebug`, `testDebugUnitTest`, `lintDebug`, zapis oraz testy wizualne Roborazzi, sprawdzenie podpisu `apksigner`, artefakt APK i podgląd UI.

Wyniki z GitHub Actions należy sprawdzać na najnowszym commit SHA. Nie deklarować testów integracyjnych z realnym kontem Z-Library, Anna’s Archive ani WebDAV, dopóki ich nie wykonano.

Repozytorium: https://github.com/mwisniewski187-hash/Librarium/pull/21
