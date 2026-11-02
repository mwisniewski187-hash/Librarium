# Podgląd Librarium — jak stale śledzić wygląd aplikacji

Podgląd jest uruchamiany z repozytorium GitHub. Nie trzeba ręcznie wysyłać ZIP-ów.

## A. Szybki podgląd WEB (automatyczny)
1. Otwórz **Actions → Librarium — prywatny podgląd UI**.
2. Wybierz najnowszy udany przebieg (zielony znacznik).
3. W sekcji **Artifacts** pobierz `Librarium-podglad-interaktywny`.
4. Rozpakuj ZIP, otwórz `Librarium-podglad.html` w Chrome/Edge.
5. W ZIP są też 6 screenów: biblioteka, rozkładówka, panel Aa, nocny motyw, ustawienia, telefon.

Wersja WEB to interaktywna **makieta**, a nie uruchomiony kod Kotlin. Aktualizacja pliku `preview/index.html` aktualizuje makietę przy następnym przebiegu, ale funkcje Kotlin nie pojawią się w HTML automatycznie — wymagają dopisania odpowiedniego UI webowego. Oba mogą rozwijać się niezależnie. Dane demonstracyjne nie pochodzą z biblioteki na telefonie.

## B. Zrzuty PRAWDZIWEJ aplikacji Android (na żądanie)
1. **Actions → Librarium — zrzuty prawdziwego Androida**.
2. **Run workflow → main → Run workflow**.
3. Po zakończeniu pobierz artefakt `Librarium-Android-prawdziwe-ekrany`.
4. Są to screenshoty faktycznie uruchomionego APK w emulatorze (emulowana szerokość tabletu, plus ekran telefonowy).
5. Jeśli emulator lub uruchomienie aplikacji się nie powiodą, sprawdź logi — ten workflow może wymagać dalszej stabilizacji.

## C. Instalacja i test najbardziej wiarygodny
**Actions → Build Librarium APK → ostatni udany przebieg → Artifacts → Librarium-debug-APK**. 
Rozpakuj i zainstaluj na prawdziwym tablecie. Niektórych problemów WebView, responsywności, przypisów i PDF nie wykryje ani HTML, ani screenshot z emulatora.

## Czy da się mieć stały URL bez pobierania ZIP?
Tak, przez hosting (np. GitHub Pages), jeśli użytkownik go włączy. Nie włączamy hostingu automatycznie — Pages dla prywatnego repozytorium może publikować stronę publicznie, a dostępność zależy od planu GitHub. Zrzuty i interaktywny HTML w artefaktach Actions pozostają widoczne dla osób z dostępem do prywatnego repozytorium.

**Przy nowej funkcji:** aktualizuj implementację Android, osobno aktualizuj jej demonstrację w `preview/index.html`, a następnie sprawdź oba workflow. To zapobiega niezgodności podglądu z APK.
