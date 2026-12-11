# Librarium 0.14 — Local Backup Foundation

## Changes
- User-initiated offline ZIP export and restore using Android Storage Access Framework.
- Versioned manifest.json first; snapshot of tables: books, bookmarks, reader_notes, reading_sessions, collections, collection_books, book_tags and dictionary_entries, plus whitelisted preferences (`settings.darkUi`, `settings.uiPalette`, `reader_settings`, `reading_goals`, `library_shelf`, `library_view`, `reading_rewards`) and EPUB/PDF files.
- Book content bounded to 150 MiB each, 1 GiB total archive. The importer checks exact lengths and SHA-256 before touching the library.
- Restore performs **merge only**, never deletes existing books. Already-present files are deduplicated by hash; missing notes, bookmarks, sessions, collections and favorites are merged. Companion/gamification rewards (`reading_rewards`) merge monotonically (`lifetime_credited_seconds = max`, `spark_balance = max` idempotently without re-crediting milestones, union of owned room items, achievements and quest claims; `uiPalette` clamped to unlocked level). New book files are removed if the SQLite transaction rolls back.
- Network source domains, credentials and transient setup flags are not exported.
- Tablet and phone: Ustawienia → Biblioteka → Zapisz kopię / Przywróć kopię.
- Robolectric tests: round-trip, idempotent second import and tampered archive rejection.

## Privacy and limitations
The ZIP contains the full book files and private reading notes. Backups are NOT encrypted; choose a trusted place to store the ZIP. No remote upload is performed.
Restore is currently non-destructive MERGE, not destructive REPLACE. It is not a cloud sync feature.
Export may be interrupted by Android process termination, so a partial ZIP must never be considered valid.
Large backups are currently foreground user actions, not persistent WorkManager jobs. Native device QA remains required.

## Verification matrix
- CI: assembleDebug, testDebugUnitTest, existing Roborazzi golden screenshots.
- On-device: save a ZIP, verify it exists and reopens; test restore on a spare installation or emulator, including 20+ books and notes.
- Test corrupt ZIP and low storage without deleting existing data.
- A green CI is not a guarantee for interruption, disk failure or huge archive scenarios.

## Manual operation
1. Ustawienia → Biblioteka → Zapisz kopię bezpieczeństwa.
2. Choose an output ZIP location, retain it outside the app.
3. On a disposable test installation, choose Przywróć kopię ZIP, confirm and inspect the resulting library.
4. Before uninstalling your current app, independently check that the ZIP opens and the restored data are correct.

**Status:** this is the backup subsystem of the 0.14 wave. Other planned versions 0.15–0.20 are not implemented by this change.