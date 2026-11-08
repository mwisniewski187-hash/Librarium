# Librarium 0.16 — Research Desk

## Implemented in native Android

- New SQLite v6 `reading_highlights` table. New highlight entries record a quote, structured DOM Range anchor, current EPUB chapter, one of four safe colors, optional comment and timestamp.
- Highlights survive ordinary font/size/margin reflow if the underlying EPUB XHTML and its text node structure stay stable. Their position is not a portable EPUB CFI and is not guaranteed after publishers change the EPUB file.
- App-authored JavaScript accesses the current selection (within restrictive CSP; no EPUB scripts or external network calls). It saves DOM node paths, offsets and quoted text. A short-lived selection cache limits Android toolbar focus problems.
- Four in-text highlight colors using CSS Custom Highlight API in supported Android WebView versions; if unsupported or content differs from the original XHTML, data remain visible in the side panel without risking content changes.
- New tablet research panel: create, filter, browse, edit comments and colors, delete; traditional notes can now be edited too; jump to saved passages.
- Library-wide notebook searches notes and highlights together; per-book detail counts both; Markdown and versioned JSON exports are available from the reader; library share uses readable Markdown.
- TTS: adjust speed from 0.6x to 1.8x, 10/20/30-minute sleep timer; accessible on narrow phone via Appearance as well as tablet toolbar.
- Existing EPUB chapter search, footnotes, book progress, PDF and Z-Library experimental adapter remain available; no DRM bypass is added.
- SQLite v5 → v6 migration preserves existing books, notes and collections. Full ZIP backup now includes highlighted passages and remains able to read older v0.14 backups.
- CI stages the pinned Android 15 Robolectric runtime through Gradle, then runs JVM tests offline so Maven Central rate limiting cannot be mistaken for a functional regression. Assertions still fail the build.

## UX usage

1. Open an EPUB and select some text with a long press.
2. Tap the highlighter icon on a wide tablet or open the Notes/Research panel; choose **Podkreśl zaznaczony tekst**.
3. Pick yellow/mint/rose/blue and an optional comment. Return to the book; on supported WebView versions a colored highlight appears.
4. Use the side panel to locate, edit or delete the highlight, or export your notebook to Markdown or JSON via Android Sharesheet.
5. In the reader's Appearance options open **Czytanie na głos** to choose speed and timer.

## Limits and acceptance tests

- This release does not yet implement cross-file footnotes, true EPUB CFI, OCR of scanned PDFs, automatic PDF margin crop, cloud sync or background monitoring.
- Android CSS Highlight API availability depends on installed WebView/Chromium. A stored highlight may display only in the side panel if unsupported.
- A selection from a newly edited or replaced EPUB source might fail exact-range verification; no destructive fallback is attempted.
- Sharesheet text exports are limited to 180k characters to prevent oversized Binder payloads; use full backup ZIP for durable library data.
- Manually test the selection toolbar, appearance changes and rotation on a physical 13-inch tablet before considering this a production release.
- Verify Gradle assembleDebug, testDebugUnitTest including SQLite migration and export fixtures, 6 Roborazzi golden comparisons, then rerun on merged main SHA.

## Safety notes

All notes, highlight annotations and search are local. External dictionary/translation actions only happen after an explicit user tap. Book content is not uploaded silently.
Before replacing an old APK or uninstalling, export the full ZIP library and independently test the restore on a disposable installation.

**Release status:** source implementation. Requires green CI and physical-device QA; not yet a fully signed production APK.