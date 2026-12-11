# Librarium 0.35 — Reading Companions

## User experience
- Home now contains a softly animated companion portrait, current reading level, progress to the next level, and a native collection picker.
- Every earned level grants one new distinct collectible companion. The first eight are different species; subsequent tiers feature evolved variations. Previously unlocked pets remain selectable.
- Settings → Wygląd shows eight application color themes, including five collectible palettes. Previous blue/amethyst/sand palettes remain available without progression for compatibility.
- Light and dark color schemes, the tablet rail, and the featured book card follow the selected UI palette. EPUB/PDF paper and typography settings are unchanged.
- The companion respects the Reader Studio "Ogranicz animacje" preference.

## XP rules
- Level 1 starts at 0 minutes. Next levels require 15, then 20, 25, 30… additional minutes; each completed level awards one companion.
- XP derives from completed reader foreground sessions. Sessions shorter than 60 seconds grant no XP, and a single interval credits a maximum of 90 minutes. Reader opening by itself awards nothing.
- Attention cannot be measured reliably offline: leaving an open book on screen can still inflate a foreground session (up to the cap). This is a simple local reading-time estimate, not proof of continuously reading.
- Existing users receive initial credit based on their existing SQLite reading history on first launch after the upgrade.
- Rewards and selected companion live in private local preferences independently of books, so deleting a book does not revoke XP. Current backup ZIP exports do **not** include this rewards preference; reinstalling or restoring to a new device can therefore lose rewards. Portable reward backups should be a separate follow-up.
- The selected UI palette and pet survive ordinary process restarts; no network requests or accounts are required.

## Unlockable UI palettes
| Theme | Required level |
| --- | ---: |
| Błękit, Śliwka, Piaskowy | 1 (existing unlocked defaults) |
| Szmaragd | 3 |
| Zachód | 5 |
| Atrament | 8 |
| Bursztyn | 12 |
| Mięta | 16 |

## Checks
- JVM unit tests cover XP thresholds, increasing level costs, available theme gates, pet uniqueness, and progression bounds.
- Android build/quality gates and visual screenshot CI must pass before this update can be merged.
- Recommended physical-device checks: 390dp phone, 13-inch landscape tablet, open/close short vs 60-second reading sessions, light/dark, level transitions, pet selection, reader reduced motion, and upgrades from 0.34 without losing reader state.
- Existing visual snapshot tests intentionally keep the original library fixture (without a live rewards state). The new companion is wired into the real app home; it still needs live-device visual acceptance.
