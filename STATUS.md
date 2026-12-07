# Status projektu Librarium

**Wersja aplikacji:** `0.49.0-evolution-expedition` (`versionCode = 49`)
**Gałąź rozwojowa:** `feature/companion-stability-backup-v042`

## Zrealizowano w kodzie (v0.49.0 nad v0.48.0)
- **Ewolucja Towarzysza 2.0 (`CompanionEvolution`, `PremiumMascotArt`, `ReadingCompanion`, `CompanionGallery`, `ReadingClubPanel`, `MainActivity`):** stadia I / II (`120 XP`) / III (`360 XP`), naliczanie `awardBondXp` za minuty czytania, rozdziały, sesje Focus, ukończone tomy, głaskanie, karmienie, dzienny dar, wyprawy i zdarzenia w Sanktuarium; warstwy 32×32 `evolutionStageLayer` / `CompanionEvolutionStageOverlay`, pasek więzi i przełącznik odblokowanych form `I / II / III` w Bestiariuszu.
- **Wyprawy Czytelnicze (`ReadingExpedition`, `ExpeditionHudBar`, `ReaderScreen`):** 4 presety (`15 min`, `25 min`, `45 min`, `Do końca rozdziału`), akcja „Wyprawa” i `ExpeditionPickerDialog`, zwijany pasek `ReaderExpeditionStrip` u dołu czytnika, 1s ticker aktywny tylko przy `paused == false`, premia `+10%` od stadium >= 2, `ReadingExpeditionStore`, `SfxTone.CHEST_OPEN` i `ExpeditionChestDialog`.
- **16-bit Okładki SNES/GBA (`PixelCoverFilter`, `LocalCoverThumbnails`, `MainActivity`, `SettingsStudio`):** kwantyzacja 8 poziomów RGB + Bayer 2×2 + nearest-neighbor z grzbietem i nitami (`_px16.png`), przełącznik `16-bit / Oryg.` w pasku półki biblioteki oraz „Okładki 16-bit (SNES/GBA)” w `Ustawienia -> Wygląd`.
- **Bestiariusz 4 Bossów i Zdarzenie w Sanktuarium (`ReadingGame`, `BossBestiaryArt`, `SanctuaryDailyEvent`, `ReadingClubPanel`):** 4. boss *Lewiatan Bezsenności*, `BossPixelSprite` 24×24 + `BossBestiarySection` z licznikiem pokonań `bossDefeatCounts` i trofeami, oraz `SanctuaryDailyEventCard` (3 archetypy rotowane przez `epochDay % 3`, blokada 1×/dzień).
- **Backup JSON v8 i Podpora Wizualna (`LibraryBackup`, `LibraryBackupTest`, `scripts/verify_visual.py`, `edition49/`):** manifest v8 (akceptuje `1..8`) obejmujący `companion_evolution`, `reading_expeditions`, `sanctuary_events` i `library_view` oraz zweryfikowany zestaw bazowy `edition49`.

## Rzeczywiście sprawdzone automatycznie (`07.12.2026`, lokalny build Windows)
- Gradle `gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:recordRoborazziDebug`: **BUILD SUCCESSFUL**
- Testy jednostkowe i Robolectric (`app/build/test-results/testDebugUnitTest/*.xml`): **58 zestawów XML, 228 testów — 228 PASS**, `0` failures, `0` errors, `0` skipped
- Android Lint (`lint-results-debug.xml`): **0 błędów, 0 ostrzeżeń** + **0 ostrzeżeń kompilatora Kotlin**
- Roborazzi (`scripts/verify_visual.py` + `edition49.sha256`): **15/15 PASS** (20 wygenerowanych plików PNG)
- APK debug (`app/build/outputs/apk/debug/app-debug.apk`): **65 527 809 B**, SHA-256 `55d071a434d8b13d38f1f5f7e98e6d5b227a38002d989a646b97ed6c0f9479a3`, `apksigner verify`: **Verifies** (v2 scheme, cert SHA-256 `891b599e78b4bb53ef0bdada4d459432081021f237d7064d69510faab463b170`)

## Niesprawdzone (`NOT TESTED`)
- Fizyczny tablet ~13″ i telefon (ewolucja towarzysza I/II/III, wyprawy czytelnicze i `ExpeditionChestDialog` na żywo, 16-bit pixelizacja okładek na realnych książkach i przełącznik `16-bit / Oryg.`, Codzienne Zdarzenie w Sanktuarium, Bestiariusz 4 Bossów, dźwięki `AudioTrack` w `PixelSfxEngine`).
- Rzeczywiste logowanie do Z-Library, pobieranie z kluczem członkowskim Anna’s Archive, pomiary opóźnień luster w sieci na żywo i omijanie bramek Cloudflare.
- Rzeczywista synchronizacja WebDAV z serwerem, przywracanie backupu v8 na urządzeniu z danymi użytkownika oraz podpis release keystore.
