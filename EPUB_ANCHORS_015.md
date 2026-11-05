# Librarium 0.15 — Content Anchors & Reader Controls

## Native changes
- Introduces a paragraph-oriented EPUB position anchor: block index plus text fingerprint and chapter index; stored in existing per-book SharedPreferences.
- Anchor is captured from visible XHTML paragraphs, headings and list items, without injecting scripts into the EPUB itself.
- After reflow, orientation change or reopening a chapter, try the stored content anchor first; when it cannot be found, use the existing normalized chapter fraction.
- Reader tap zones: disabled, 13% standard or 22% large. Swipes remain available.
- Reduce-motion option disables page-turn animations without changing reader layout.
- Both options available in Reader Aa and Reader Studio → Sterowanie.
- Robolectric unit tests cover valid/malformed anchors, wrong chapter and JS argument encoding.
- CI uses the Apache Maven Central endpoint for Robolectric dependencies rather than relying on an occasionally unavailable mirror.

## Caveats
This is NOT full EPUB CFI. An identical text fragment may occur multiple times, while heavily modified EPUB XHTML may require the fractional fallback. Paragraph-level anchors are more precise than chapter-relative fractions but are not suitable for legally precise annotations.
Readium Kotlin Toolkit replacement remains a separate evaluation. No DRM bypass, no reprocessing of protected EPUBs.

## Manual tablet acceptance
1. Read an EPUB at around 50%, increase font and margins, confirm the same paragraph remains visible.
2. Rotate a 13-inch tablet from landscape 2-page to portrait 1-page and back.
3. Switch to continuous scroll and verify restored paragraph after reopening.
4. Disable tap zones and confirm swipes or toolbar buttons still navigate.
5. Toggle reduce motion while reading; turning pages must remain responsive.
6. Check books with repeated short paragraphs and RTL/complex formatting for fallback behavior.

CI passing proves Android/Kotlin code builds, not that all XHTML variants work on real WebView devices.