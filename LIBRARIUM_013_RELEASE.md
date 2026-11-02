# Librarium 0.13 — Library Plus

Native Android update focused on managing a growing EPUB/PDF collection on a 13-inch tablet and on phones.

## New features
1. **Collections / shelves:** create, rename, delete collections; add any book to several shelves; filter books by shelf. Deleting a shelf does not delete the book or EPUB/PDF files.
2. **Reading pipeline:** explicit states To Read / Reading / Finished. Opening a planned book updates its status to Reading; reopening a finished book preserves Finished. Existing read books migrate to Reading automatically.
3. **Book details:** local reading time, last chapter/page, category membership, status, and a brief preview of notes.
4. **Reading journal:** cross-book search of local quotes and margin notes, with sharing through Android Sharesheet as plain UTF-8 text.
5. **Safe DB migration:** v4 -> v5 introduces collection tables and book status without deleting books, notes, bookmarks or reading sessions. User-defined favorites from the prior version stay in SharedPreferences.

## How to try it
- Open **Biblioteka** and use **Zarządzaj** beside collection chips to create your own shelves.
- Tap the three-dot menu on a book to set its reading status and select one or more collections.
- Use the **Czytam**, **Do przeczytania**, **Przeczytane** and collection chips to filter the library.
- Tap **Dziennik notatek** to search and export quotes and notes.
- Use the book details dialog for per-book reading time and note export.

## Verification
CI runs `:app:assembleDebug`, `:app:testDebugUnitTest`, and six reference UI snapshots.
Database migration test simulates existing v4 data and confirms book preservation.
No internet connection is required for collections, notes or reading progress.
The HTML prototype is separate and does not automatically implement new native functions.

### Known limitations
- The reading journal shares text; it does not yet export an EPUB of notes or generate a PDF.
- Deleting a book *does* permanently delete its imported local file. Deleting a collection does not.
- Restore and cross-device sync are not implemented. Keep backups before uninstalling debug builds.
