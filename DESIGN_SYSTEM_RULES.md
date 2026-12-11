# Librarium — Design System Rules (`v0.50+` · 16-bit Pixel-Art RPG)

> **Zakres dokumentu:** Oficjalna specyfikacja systemu projektowego **Librarium** (`applicationId = "pl.librarium.reader"`) dla integracji Figma MCP (`create_design_system_rules`) oraz spójnego rozwoju UI w Jetpack Compose.
>
> **Zasada nadrzędna:** Interfejs aplikacji jest w 100% oparty na autorskim systemie **16-bit Pixel-Art RPG** (`LocalUiSkin`, `PixelPanelSurface`, ostre kąty `0.dp`, siatka bazowa `u = 2.dp`, twarde cienie bez rozmycia). Nie stosuj generycznych zaokrąglonych kart Material 3 ani zewnętrznych paczek ikon/CSS dla powłoki aplikacji.

---

## 1. Token Definitions (Tokeny kolorów, typografii i siatki)

### 1.1 Światy wizualne (`AppUiSkin`) i trwałość (`UiSkinStore`)
Definicja w [`app/src/main/java/pl/librarium/PixelUiSkin.kt`](app/src/main/java/pl/librarium/PixelUiSkin.kt):
- **`AppUiSkin`** (4 motywy światów RPG, każdy z `isPixelStyled = true`):
  - `PIXEL_GRIMOIRE` (`"pixel_grimoire"`) — *Gildia Skrybów 16-bit*: pergamin i dąb za dnia, nocne sanktuarium po zmroku.
  - `COZY_PIXEL_WOOD` (`"cozy_pixel_wood"`) — *Dębowa Tawerna 16-bit*: ciepły dąb, mosiężne okucia i blask świec.
  - `RETRO_EINK_DITHER` (`"retro_eink_dither"`) — *Karmazynowy Grimuar*: stara księga z woskową pieczęcią i fakturą 4×4.
  - `CLASSIC_EDITORIAL` (`"classic_editorial"`) — *Las Elfickich Kronik*: szmaragdowy pergamin, mosiądz i złocone runy.
- **`UiSkinStore`** zapisuje aktywny skin lokalnie w `SharedPreferences("settings")` pod kluczem `"uiSkin"`.
- **`LocalUiSkin`** (`compositionLocalOf { AppUiSkin.PIXEL_GRIMOIRE }`) oraz **`LocalUiPalette`** (`compositionLocalOf { 0 }`) propagują stan stylu w dół drzewa Compose.

```kotlin
// app/src/main/java/pl/librarium/PixelUiSkin.kt
enum class AppUiSkin(val id: String, val label: String, val subtitle: String) {
    PIXEL_GRIMOIRE("pixel_grimoire", "Gildia Skrybów 16-bit", "Pergamin i dąb za dnia, nocne sanktuarium po zmroku"),
    COZY_PIXEL_WOOD("cozy_pixel_wood", "Dębowa Tawerna 16-bit", "Ciepły dąb, mosiężne okucia i blask świec"),
    RETRO_EINK_DITHER("retro_eink_dither", "Karmazynowy Grimuar", "Stara księga z woskową pieczęcią i fakturą 4×4"),
    CLASSIC_EDITORIAL("classic_editorial", "Las Elfickich Kronik", "Szmaragdowy pergamin, mosiądz i złocone runy");

    val isPixelStyled: Boolean get() = true
}

internal val LocalUiSkin = compositionLocalOf { AppUiSkin.PIXEL_GRIMOIRE }
```

### 1.2 Kolory powłoki, palety nagród i powierzchnie (`LibrariumTheme.kt`, `EditorialChrome.kt`)
Definicje w [`app/src/main/java/pl/librarium/LibrariumTheme.kt`](app/src/main/java/pl/librarium/LibrariumTheme.kt) oraz [`app/src/main/java/pl/librarium/EditorialChrome.kt`](app/src/main/java/pl/librarium/EditorialChrome.kt):
- **`LibrariumTheme(dark: Boolean, palette: Int = 0, skin: AppUiSkin = AppUiSkin.PIXEL_GRIMOIRE, content)`**:
  - `palette == 0` dobiera schemat `MaterialTheme.colorScheme` na podstawie wybranego `AppUiSkin` i trybu `dark`.
  - `palette in 1..11` (korekta `palette.coerceIn(0, 11)`) aktywuje palety bazowe (`1..2`) i odblokowywane palety nagród z `ReadingRewards.themes` (`3..11`).
  - Kolory powierzchni (`background`, `surface`, `surfaceVariant`, `primary`, `primaryContainer`, `outline`, `outlineVariant`) płyną z `MaterialTheme.colorScheme` do `PixelPanelSurface`, a dodatkowo `EditorialChrome.kt` definiuje `woodRailPalette(skin, palette)` dla dębowego paska bocznego/dolnego oraz tokeny kompatybilności (`EditorialInk = 0xFF23150B`, `EditorialPaper = 0xFFDDC7A4`, `EditorialCoral = 0xFF7D431A`, `EditorialBlue = 0xFF2D6B4F`, `EditorialCream = 0xFFECDDC0`, `LibrarySoftBlue = 0xFFE5B856`).
  - Złote akcenty RPG używane konsekwentnie dla ramek trofeów, nitów i waluty Iskier: `Color(0xFFE5B856)` / `Color(0xFFE5BC54)` / `Color(0xFFD4A74A)`.
  - **Zakaz czystej bieli (`#FFFFFF`) i generycznego `#F3F5F9`** na tłach i powierzchniach (`PixelUiSkinTest` wymusza tę regułę dla wszystkich kombinacji `AppUiSkin × dark` oraz palet `1..11`).

| Świat (`AppUiSkin`) | Light `background` / `surface` / `primary` | Dark `background` / `surface` / `primary` |
|---|---|---|
| `PIXEL_GRIMOIRE` | `#DDC7A4` / `#ECDDC0` / `#7D431A` | `#141624` / `#1E2338` / `#E5B856` |
| `COZY_PIXEL_WOOD` | `#D9BE96` / `#E9D7B8` / `#7B461B` | `#1A110A` / `#271A10` / `#E9BA63` |
| `RETRO_EINK_DITHER` | `#DCCAC0` / `#EBDFD6` / `#8E242E` | `#191014` / `#26181E` / `#E2666B` |
| `CLASSIC_EDITORIAL` | `#CFD8C5` / `#E4EBD9` / `#245D41` | `#0E1B15` / `#172921` / `#7AD29E` |

### 1.3 Palety czytania EPUB (`ReadingPalette.kt`)
Definicja w [`app/src/main/java/pl/librarium/reader/ReadingPalette.kt`](app/src/main/java/pl/librarium/reader/ReadingPalette.kt):
- Kolory stron książki są **niezależne** od motywu powłoki (`LibrariumTheme`).
- `ReadingPalette(name, background, foreground, accent)` udostępnia `backgroundCss()`, `foregroundCss()`, `accentCss()`.
- `ReadingPalettes.choices` dostarcza 6 presetów: **Papier** (`#FCFBF7` / `#242A26`), **Noc** (`#1D2522` / `#F0EEE6`), **Sepia** (`#F0E2CA` / `#493929`), **AMOLED** (`#080B0A` / `#E3E7E2`), **Szałwia** (`#E3ECE4` / `#243C31`), **Łupek** (`#263640` / `#F2F5F5`).
- `ReadingPalettes.custom(background, ink, accent)` wymusza kontrast WCAG (`>= 7.0` dla tekstu, `>= 4.5` dla akcentu linków) funkcją `ReadingPalettes.contrast(...)`.

### 1.4 Typografia i siatka pikselowa (`u = 2.dp`)
- **Typografia UI (`LibrariumTheme.kt`):** Wszystkie 15 slotów `MaterialTheme.typography` (`displayLarge` 42.sp → `labelSmall` 10.sp) korzystają z `FontFamily.Monospace`.
- **Typografia literacka:** Tytuły książek, nazwy wpisów i cytaty w kartach/dialogach (`BookCompletionDialog.kt`, `DramatisPersonaeDialog.kt`, `LibraryOrganizer.kt`, `SettingsStudio.kt`, `ReaderScreen.kt`) stosują `FontFamily.Serif`.
- **Czcionka bitmapowa 5×7 (`PixelBitmapText` w `PixelUiSkin.kt`):** Rysowana pikselowo na `Canvas` (z pełną obsługą polskich znaków `ĄĆĘŁŃÓŚŹŻ` / `ąćęłńóśźż`) dla nagłówków sekcji RPG i banerów.
- **Kształty (`Shapes` w `LibrariumTheme.kt`):** Wszystkie sloty `extraSmall..extraLarge` mają `RoundedCornerShape(0.dp)`.
- **Jednostka siatki pikselowej (`u = 2.dp`):**
  - `stepPx = 2.dp.toPx().roundToInt().toFloat().coerceAtLeast(2f)` — wcięcie narożników 9-slice, grubość obramowań i nitów narożnych.
  - `shadowPx = 3.dp.toPx().roundToInt().toFloat().coerceAtLeast(2f)` dla `PixelPanelSurface` oraz `2.dp` (`u`) dla przycisków/chipów/przełączników.
  - Odstępy układów są wielokrotnością `2.dp` (`4.dp`, `6.dp`, `8.dp`, `10.dp`, `12.dp`, `14.dp`, `16.dp`, `18.dp`, `22.dp`).

---

## 2. Component Library (Biblioteka komponentów i testy wizualne)

### 2.1 Prymitywy 16-bit w [`PixelUiSkin.kt`](app/src/main/java/pl/librarium/PixelUiSkin.kt)
| Komponent | Przeznaczenie | Kluczowe cechy wizualne |
|---|---|---|
| `PixelPanelSurface` | Główny kontener kart, dialogów i sekcji | Narożniki schodkowe 9-slice (`u = 2.dp`), twardy cień `3.dp`, faktura Bayer 4×4, fazowanie top-left/bottom-right, mosiężne/złote nity narożne |
| `PixelRpgButton` | Przycisk akcji (`primary` / wtórny) | `minHeight = 40.dp`, fazowane obramowanie, złote nity, opcjonalny `PixelIconKind`, tekst `FontFamily.Monospace` |
| `PixelRpgIconButton` | Kwadratowy przycisk ikony | `minWidth/Height = 36.dp`, obsługa stanu `active` ze złotym akcentem |
| `PixelRpgChip` | Zakładka / filtr kategorii | `minHeight = 36.dp`, rola `Role.Tab`, kwadratowy złoty znacznik `6.dp` przy `selected == true` |
| `PixelRpgSlider` | Segmentowany suwak z krokami `[-]` / `[+]` | 4–32 cegiełkowych segmentów, klikalne `PixelSliderStepButton`, złoty kryształowy marker |
| `PixelRpgSwitch` | Dźwignia przełącznika RPG | `minWidth = 78.dp`, `minHeight = 32.dp`, etykiety tekstowe `"WŁ"` / `"WYŁ"` |
| `PixelSegmentedProgress` | Pasek postępu EXP / MANA / HP | `minHeight = 14.dp`, segmenty oddzielone szczeliną `0.75 * u` z górnym blikiem |
| `PixelRpgTextField` | Pole tekstowe wielo- lub jednoliniowe | Zagnieżdżony `PixelPanelSurface` + `BasicTextField` + etykieta monospace |
| `PixelRpgSearchBar` | Pasek wyszukiwania z ikoną lupy i przyciskiem wyczyść `[X]` | `minHeight = 42.dp`, `ImeAction.Search`, semantyka `contentDescription = placeholder` |
| `PixelBitmapText`, `PixelIcon16`, `PixelDitherBackdrop`, `PixelScreenBackdrop`, `ProceduralPixelBookCover` | Tekst bitmapowy, ikony, tła z ditheringiem i proceduralne okładki | Renderowanie bezpośrednio na `Canvas` / `drawBehind` bez antyaliasingu |

### 2.2 Kompozyty domenowe
- [`app/src/main/java/pl/librarium/EditorialChrome.kt`](app/src/main/java/pl/librarium/EditorialChrome.kt): `PixelRpgPartyHudBar` (portret towarzysza, serca nastroju, paski EXP/MANA, Iskry, seria, aktywne eliksiry `ActiveBuff`), `EditorialNavigationFrame`, `EditorialBrand`, `EditorialSectionHeading`.
- [`app/src/main/java/pl/librarium/BookCompletionDialog.kt`](app/src/main/java/pl/librarium/BookCompletionDialog.kt): `BookCompletionDialog` (ocena 1–5 `PixelRatingCrystal`, podsumowanie wyprawy, recenzja), `ReaderChroniclePanel` (chronologiczna oś ukończonych tomów).
- [`app/src/main/java/pl/librarium/DramatisPersonaeDialog.kt`](app/src/main/java/pl/librarium/DramatisPersonaeDialog.kt): `DramatisPersonaePanel`, `DramatisPersonaeDialog`, `CharacterEditorDialog`, `LoreCategory` (`CHARACTER`, `FACTION`, `LOCATION`, `ARTIFACT`), `PixelLoreEmblem` (herby 12×12 w 8 kolorach RPG).
- [`app/src/main/java/pl/librarium/HeroCardDialog.kt`](app/src/main/java/pl/librarium/HeroCardDialog.kt): `HeroCardDialog` (podgląd 4:5 Karty Bohatera 16-bit, edycja przydomka, eksport `Udostępnij PNG` / `Zapisz PNG`).
- [`app/src/main/java/pl/librarium/BossBestiaryArt.kt`](app/src/main/java/pl/librarium/BossBestiaryArt.kt): `BossPixelSprite` (24×24), `BossBestiarySection`, `SanctuaryDailyEventCard`.
- [`app/src/main/java/pl/librarium/reader/ReadingRulerOverlay.kt`](app/src/main/java/pl/librarium/reader/ReadingRulerOverlay.kt): `ReadingRulerOverlay` (`testTag("reading-ruler-overlay")`, `testTag("reading-ruler-handle")`), `FocusToolsSheetSection` (`testTag("focus-tools-sheet-section")`).

```kotlin
// app/src/main/java/pl/librarium/PixelUiSkin.kt — wzorzec wywołania przycisku i panelu 16-bit
PixelPanelSurface(
    modifier = modifier.fillMaxWidth(),
    skin = skin,
    containerColor = scheme.surface,
    borderColor = Color(0xFFE5BC54)
) {
    PixelRpgButton(
        text = "Zapisz w Kronice",
        onClick = { onSaveReview(rating, reviewNote.trim()) },
        icon = PixelIconKind.CROWN,
        primary = true
    )
}
```

### 2.3 Brak Storybooka — natywna bramka Roborazzi (`edition50+`)
Projekt **nie używa Storybooka**. Dokumentacja wizualna i regresja UI opierają się na **15 natywnych zrzutach Compose** generowanych przez Roborazzi + Robolectric i weryfikowanych skryptem [`scripts/verify_visual.py`](scripts/verify_visual.py) względem sum SHA-256 w [`app/src/test/snapshots/edition50.sha256`](app/src/test/snapshots/edition50.sha256) oraz katalogu [`app/src/test/snapshots/edition50/`](app/src/test/snapshots/edition50/):
- `reader_studio_tablet`, `reader_studio_phone`, `reader_studio_night`, `paper_themes_tablet`, `custom_paper_tablet`, `color_picker_dialog`
- `editorial_library_tablet`, `editorial_library_phone`, `library_amethyst_tablet`, `library_sand_tablet`
- `reading_club_tablet`, `reading_club_phone`, `companion_gallery_tablet`, `companion_gallery_phone`, `companion_home_tablet`

---

## 3. Frameworks & Libraries (Stack technologiczny i bramki jakości)

Zgodnie z [`build.gradle.kts`](build.gradle.kts) oraz [`app/build.gradle.kts`](app/build.gradle.kts):
- **Build & Toolchain:** Gradle `8.11.1`, Android Gradle Plugin `8.9.2`, Kotlin `2.2.21` (`JvmTarget.JVM_17`, `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`).
- **Jetpack Compose & Material 3:**
  - `androidx.compose:compose-bom:2025.04.01` (`ui`, `ui-tooling-preview`, `foundation`, `material3`, `material-icons-extended`)
  - `androidx.activity:activity-compose:1.10.1`, `androidx.lifecycle:lifecycle-runtime-compose:2.9.1`, `androidx.core:core-ktx:1.16.0`
  - `androidx.compose.material3:material3-adaptive-navigation-suite:1.3.0` (zadeklarowane w zależnościach; przełączanie szyna/dock realizuje własny `EditorialNavigationFrame` przy `screenWidthDp >= 840`)
- **Media, Kolor, SVG, Praca w tle i OCR:**
  - **Coil `3.3.0`** (`io.coil-kt.coil3:coil-compose:3.3.0`) — wyłącznie lokalne dekodowanie okładek (bez network fetchera)
  - **AndroidSVG `1.4`** (`com.caverock:androidsvg-aar:1.4`) — rasteryzacja statycznych portretów towarzyszy
  - **Skydoves ColorPicker Compose `1.1.3`** (`com.github.skydoves:colorpicker-compose:1.1.3`) — koło kolorów własnego papieru EPUB
  - **AndroidX WorkManager `2.12.0`** (`androidx.work:work-runtime-ktx:2.12.0`) — pobieranie w tle i auto-sync WebDAV
  - **Google ML Kit Text Recognition `16.0.1`** (`com.google.mlkit:text-recognition:16.0.1`) — w pełni offline OCR łaciński dla skanów PDF
  - **Kotlinx Coroutines Android `1.9.0`**
- **Testy & Roborazzi:**
  - `junit:junit:4.13.2`
  - `io.github.takahirom.roborazzi:roborazzi:1.77.0` + `roborazzi-compose:1.77.0`
  - `org.robolectric:robolectric:4.14.1` (`isIncludeAndroidResources = true`, `robolectric.pixelCopyRenderMode = "hardware"`)
  - `androidx.compose.ui:ui-test-junit4`
- **Bramka Android Lint:** Wymóg **0 błędów i 0 ostrzeżeń** (`app/build/reports/lint-results-debug.xml`), z wyłączonymi wyłącznie `OldTargetApi`, `GradleDependency`, `ConfigurationScreenWidthHeight`.

---

## 4. Asset Management (Assety proceduralne i zasoby lokalne)

Librarium działa w modelu **offline-first** — **brak CDN oraz zdalnych paczek grafik UI**. Prawie cała warstwa graficzna powstaje deterministycznie w kodzie Kotlin (`Canvas` / `Bitmap`):
- [`PremiumMascotArt.kt`](app/src/main/java/pl/librarium/PremiumMascotArt.kt) + [`PremiumCompanionPortrait.kt`](app/src/main/java/pl/librarium/PremiumCompanionPortrait.kt) + [`librarium_mascot_runtime.html`](app/src/main/assets/companions/librarium_mascot_runtime.html): siatki 32×32 towarzyszy, warstwa ewolucji (`evolutionStageLayer`), akcesoria i aury renderowane przez AndroidSVG (offline/Robolectric) lub lokalny WebView (animacja warstwowa na urządzeniu).
- [`BossBestiaryArt.kt`](app/src/main/java/pl/librarium/BossBestiaryArt.kt): siatki 24×24 pixel-art (`BossPixelSprite`) dla 4 bossów Gildii (`distraction_golem`, `procrastination_dragon`, `oblivion_archmage`, `insomnia_leviathan`).
- [`data/PixelCoverFilter.kt`](app/src/main/java/pl/librarium/data/PixelCoverFilter.kt): deterministyczny filtr `pixelize16Bit` (siatka `~48 px`, dithering 2×2 Bayera `BAYER_2X2`, 8-poziomowa kwantyzacja kanałów SNES/GBA, 3-pasmowe zagięcie grzbietu i złote nity narożne).
- [`data/LocalCoverThumbnails.kt`](app/src/main/java/pl/librarium/data/LocalCoverThumbnails.kt): lokalny cache `cacheDir/librarium-cover-cache` rozdzielający surowe miniatury (`.jpg`) od bezstratnych okładek 16-bit (`_px16.png`, sterowane flagą `PREF_PIXEL_COVERS`).
- [`data/PixelQuoteCardExporter.kt`](app/src/main/java/pl/librarium/data/PixelQuoteCardExporter.kt): generator kart cytatów `1080×1350` PNG dopasowanych do `AppUiSkin` z bezpiecznym udostępnianiem przez `FileProvider` (`res/xml/file_paths.xml`).
- [`data/PixelHeroCardExporter.kt`](app/src/main/java/pl/librarium/data/PixelHeroCardExporter.kt): generator Karty Bohatera 16-bit PNG (`1080×1350`, podgląd `540×675` w `HeroCardDialog.kt`).
- [`widget/PixelWidgetRenderer.kt`](app/src/main/java/pl/librarium/widget/PixelWidgetRenderer.kt): renderer bez antyaliasingu dla widżetów ekranu głównego `4×2` i `2×2`.
- **Zasoby statyczne w repozytorium:**
  - `app/src/main/res/`: `drawable/ic_logo.xml`, `drawable/widget_pixel_bg.xml`, `layout/widget_librarium_compact.xml`, `layout/widget_librarium_large.xml`, `values/strings.xml`, `xml/file_paths.xml`, `xml/backup_rules.xml`, `xml/data_extraction_rules.xml`, `xml/widget_librarium_*_info.xml`.
  - `app/src/main/assets/`: `witaj.epub` (wbudowana książka startowa), `companions/librarium_mascot_runtime.html`.
  - `docs/assets/` (`github-banner.png`, `librarium-icon-512.png`) oraz `docs/screenshots/` (zrzuty do dokumentacji).

---

## 5. Icon System (System ikon 16×16)

- **Katalog ikon UI:** [`PixelIconKind`](app/src/main/java/pl/librarium/PixelUiSkin.kt) (35 ręcznie zaprojektowanych siatek 16×16 pikseli) renderowanych przez `@Composable internal fun PixelIcon16(...)`.
  - Każda siatka ma dokładnie 16 wierszy × 16 znaków ze zbioru `{'.', '1', '2'}` (`.` = przezroczysty, `1` = `tint`, `2` = `secondaryTint`) i jest rysowana w `drawPixelGrid` z grupowaniem poziomych przebiegów i przyciąganiem do pełnych pikseli ekranu.
  - Pełny zestaw `PixelIconKind`: `LIBRARY`, `COMPANION`, `DISCOVER`, `DOWNLOADS`, `SETTINGS`, `CANDLE`, `SPARK`, `SCROLL`, `SWORD`, `POTION`, `HOURGLASS`, `SOUND`, `BOOK`, `CROWN`, `FOOTNOTE`, `DICTIONARY`, `SEARCH`, `PLUS`, `CLOSE`, `SORT`, `CHECKLIST`, `GRID`, `SPINES`, `LIST`, `HEART`, `HEART_OUTLINE`, `MORE`, `LOCK`, `FOLDER`, `EDIT`, `TRASH`, `FIRE`, `SHIELD`, `BOSS_SKULL`, `PALETTE`.
- **Ikony domenowe na `Canvas`:** `PixelLoreEmblem` (tarcza heraldyczna 12×12 w `DramatisPersonaeDialog.kt`) oraz `PixelRatingCrystal` (kryształ oceny 9×9 w `BookCompletionDialog.kt`).
- **Ikona launchera:** Wektorowa ikona 16-bit [`app/src/main/res/drawable/ic_logo.xml`](app/src/main/res/drawable/ic_logo.xml) (`108dp × 108dp`, zbudowana wyłącznie z prostokątnych ścieżek `pathData` bez zaokrągleń).
- **Brak ikon Material Icons w UI:** Mimo obecności `material-icons-extended` w `app/build.gradle.kts`, żaden komponent w `pl.librarium.*` nie wywołuje `Icons.Default.*` / `Icons.Filled.*` — wszystkie ikony nawigacyjne, pasków narzędzi, dialogów i kart korzystają z `PixelIcon16`.

```kotlin
// app/src/main/java/pl/librarium/PixelUiSkin.kt
@SuppressLint("ModifierParameter")
@Composable
internal fun PixelIcon16(
    kind: PixelIconKind,
    tint: Color = MaterialTheme.colorScheme.primary,
    secondaryTint: Color = MaterialTheme.colorScheme.tertiary,
    modifier: Modifier = Modifier.size(20.dp)
) {
    val grid = remember(kind) { pixelIconGrid(kind) }
    Canvas(modifier) {
        drawPixelGrid(grid = grid, primary = tint, secondary = secondaryTint)
    }
}
```

---

## 6. Styling Approach (Podejście do stylowania i zasady Compose)

- **Brak CSS dla UI aplikacji:** Cały interfejs stylowany jest natywnie w Jetpack Compose poprzez `LocalUiSkin`, `LocalUiPalette`, `MaterialTheme.colorScheme` oraz modyfikatory `Modifier.drawBehind` + `Modifier.clip(steppedPixelShape(u))`. (CSS występuje wyłącznie wewnątrz treści EPUB w WebView — `ReadingPalette.*Css()` / `BionicHtmlProcessor.BIONIC_STYLE_TAG` — oraz w offline HTML `librarium_mascot_runtime.html`).
- **Zasada `ModifierParameter` (Android Lint):** W każdym nowym `@Composable` parametr `modifier: Modifier = Modifier` **musi** być pierwszym parametrem opcjonalnym (bezpośrednio po parametrach wymaganych). Wyjątki historyczne opatrzone `@SuppressLint("ModifierParameter")` to jedynie `PixelIcon16` oraz `PixelRpgPartyHudBar`.
- **Zasada `UseKtx`:** Operacje na `android.graphics.Bitmap` muszą używać `androidx.core.graphics.createBitmap(...)`, `bitmap[x, y] = color` (`androidx.core.graphics.set`) oraz `SharedPreferences.edit { ... }`.
- **Determinizm animacji (`reducedMotion = true`):**
  - Każda animacja (`rememberInfiniteTransition`, kołysanie towarzysza, pulsowanie wskazówek) musi respektować flagę `reducedMotion` (zapisywaną też w `SharedPreferences("reader_settings")` pod kluczem `"reduceMotion"`).
  - Przy `reducedMotion = true` komponenty (`CompanionPortrait`, `PremiumCompanionPortrait`, `ExpeditionHudBar`, `ReadingLevelCelebration`, `ReaderScreen`) przechodzą w tryb w pełni statyczny, co gwarantuje identyczne sumy SHA-256 Roborazzi na Windows oraz Linux CI.
- **Adaptacja Tablet 13″ (`screenWidthDp >= 840`) vs Telefon:**
  - **Nawigacja (`EditorialNavigationFrame` w `EditorialChrome.kt`):** przy `LocalConfiguration.current.screenWidthDp >= 840` dolny dok (`76.dp`) przełącza się na lewy dębowy panel boczny (`240.dp`) z sekcją `SidebarCompanionShowcase`.
  - **Rozkład dwustronicowy (`PageLayout.kt` / `ReaderScreen.kt`):** `PageLayout.spreadColumns(availableWidthDp, requestedTwoUp)` włącza 2 kolumny przy `availableWidthDp >= 840`; szerokość wiersza w czytniku ograniczana jest parametrem `textWidth` (domyślnie `720.dp`), a nie rozciągana od krawędzi do krawędzi.
  - **Siatki i dialogi (`BoxWithConstraints` / `widthIn`):** dialogi limitują szerokość (`widthIn(max = 560.dp / 580.dp / 640.dp)`), a widoki responsywne przełączają liczbę kolumn i układ przycisków według `screenWidthDp` (`>= 560`, `>= 720`, `>= 840`, `>= 880`) oraz `BoxWithConstraints` (`maxWidth >= 460.dp` w `HeroCardDialog.kt`, `maxWidth >= 620.dp` w `PixelRpgPartyHudBar`).

---

## 7. Project Structure & Figma-to-Code Workflow (Struktura projektu i eksport z Figmy)

### 7.1 Struktura pakietów (`app/src/main/java/pl/librarium/`)
- **`pl.librarium`** — powłoka aplikacji, motyw i system 16-bit:
  - `MainActivity.kt`, `LibrariumTheme.kt`, `PixelUiSkin.kt`, `EditorialChrome.kt`, `LibraryShelf.kt`, `LibraryOrganizer.kt`, `SettingsStudio.kt`, `SourceAccountPanels.kt`
  - RPG i dialogi: `ReadingGame.kt`, `ReadingRewards.kt`, `ReadingAlchemy.kt`, `ReadingClubPanel.kt`, `ReadingCompanion.kt`, `CompanionEvolution.kt`, `CompanionGallery.kt`, `PremiumMascotArt.kt`, `PremiumCompanionPortrait.kt`, `BossBestiaryArt.kt`, `SanctuaryDailyEvent.kt`, `BookCompletionDialog.kt`, `DramatisPersonaeDialog.kt`, `HeroCardDialog.kt`, `ReadingDashboard.kt`, `ReadingLevelCelebration.kt`
- **`pl.librarium.data`** — warstwa danych, SQLite, kopie zapasowe, okładki i eksporty:
  - `LibraryDb.kt` (SQLite v11), `LibraryBackup.kt` (manifest JSON v9), `EncryptedBackup.kt`, `WebDavBackup.kt`, `WebDavAutoSync.kt`, `BookImporter.kt`, `ReadingInsights.kt`, `BuiltinOfflineLexicon.kt`
  - Grafika i eksport: `LocalCoverThumbnails.kt`, `PixelCoverFilter.kt`, `PixelQuoteCardExporter.kt`, `PixelHeroCardExporter.kt`, `ReadingNoteExport.kt`
- **`pl.librarium.reader`** — silnik czytnika i narzędzia skupienia:
  - `ReaderScreen.kt`, `ReaderSidePanel.kt`, `ReadingPalette.kt`, `ReadingPreset.kt`, `ReadingPosition.kt`, `ReadingTime.kt`, `ReadingTimeline.kt`, `ReadingTimelinePosition.kt`, `ReadingHighlights.kt`, `ReadingFocusTools.kt`, `ReadingRulerOverlay.kt`, `ReadingExpedition.kt`, `ExpeditionHudBar.kt`, `PixelSfxEngine.kt`, `AmbientSoundscape.kt`, `ForegroundReadingSession.kt`
  - Formaty i nawigacja: `EpubArchive.kt`, `EpubAnchors.kt`, `EpubFootnoteExtractor.kt`, `CbzArchive.kt`, `PdfSpread.kt`, `PdfPageJump.kt`, `PdfRenderBudget.kt`, `PdfTextTools.kt`, `PdfThumbnailNavigator.kt`, `MultiFormatConverter.kt`, `PageLayout.kt`, `PageTurnScript.kt`, `SpeechChunks.kt`, `ReaderJump.kt`, `ReaderNotesExporter.kt`
- **`pl.librarium.network`** — katalogi online i kolejka pobrań:
  - `UnifiedBookSearch.kt`, `OpdsCatalog.kt`, `AnnaArchiveClient.kt`, `ShadowCatalogClient.kt`, `BookDownloadWorker.kt`, `CatalogCredentialsStore.kt`, `InAppCatalogSheet.kt`, `RemoteCatalog.kt`, `SafeSourceUrl.kt`
- **`pl.librarium.widget`** — widżety 16-bit ekranu głównego:
  - `LibrariumWidgetProviders.kt`, `PixelWidgetRenderer.kt`

### 7.2 Jak eksportować design z Figmy do `PixelUiSkin` / `AppUiSkin`
1. **Kolory (Figma Variables → `LibrariumTheme.kt`):**
   - Zmapuj kolekcję zmiennych Figmy (`Mode: Light / Dark`) na role `MaterialTheme.colorScheme` (`primary`, `onPrimary`, `primaryContainer`, `secondary`, `tertiary`, `background`, `surface`, `surfaceVariant`, `outline`, `outlineVariant`) w `LibrariumTheme.kt`.
   - Pamiętaj: zero czystego `#FFFFFF` dla tła/powierzchni oraz zachowanie min. kontrastu WCAG AA (a dla palet czytnika w `ReadingPalette.kt`: `>= 7.0` dla tekstu, `>= 4.5` dla akcentu).
   - Jeśli dodajesz nowy świat RPG, dopisz wpis do `enum class AppUiSkin` w `PixelUiSkin.kt`, obsługę schematu w `LibrariumTheme.kt`, paletę belki w `woodRailPalette()` (`EditorialChrome.kt`) oraz palety kart/widżetów w `PixelQuoteCardExporter.kt`, `PixelHeroCardExporter.kt` i `PixelWidgetRenderer.kt`.
2. **Siatka i komponenty (Figma Auto Layout → `PixelUiSkin.kt`):**
   - Wszystkie wymiary, odstępy i grubości ramek w Figmie zaokrąglaj do wielokrotności `2.dp` (`u = 2.dp`), z promieniem narożników `0.dp`.
   - Kontenery kart przekładaj na `PixelPanelSurface` zamiast `Card`/`Surface(shape = RoundedCornerShape(...))`.
   - Nowe `@Composable` muszą przyjmować `modifier: Modifier = Modifier` jako **pierwszy parametr opcjonalny** (lint `ModifierParameter`) oraz respektować `reducedMotion`.
3. **Ikony i sprite’y (Figma Pixel Grid → `PixelIconKind` / `Canvas`):**
   - Nowe ikony UI projektuj w Figmie na siatce **16×16 px** z maksymalnie 2 kolorami (`'1'` główny, `'2'` akcent, `'.'` tło), a następnie eksportuj jako `List<String>` do `PIXEL_ICON_GRIDS` w `PixelUiSkin.kt` wraz z wpisem w `PixelIconKind`.
   - Dla większych ilustracji (np. bossowie 24×24, herby 12×12) stosuj analogiczne siatki `List<String>` na `Canvas`.
4. **Weryfikacja po implementacji:**
   - Uruchom `gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:recordRoborazziDebug`.
   - Zweryfikuj brak regresji w [`scripts/verify_visual.py`](scripts/verify_visual.py) (jeśli zmiana wizualna jest celowa, przejrzyj wygenerowane PNG, zaktualizuj `app/src/test/snapshots/editionXX/` i sumy SHA-256 w osobnym commicie).
