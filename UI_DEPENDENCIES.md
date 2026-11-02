# Librarium — UI dependencies (Coil pilot)

- Added Coil Compose 3.3.0 (Apache-2.0), selected to match the existing Kotlin 2.2.x toolchain.
- LocalCoverThumbnails extracts EPUB embedded cover or renders the first PDF page once, off the main thread, at a capped resolution.
- Thumbnails are JPEGs under Android's own cacheDir, named by SHA-256 of local file metadata. Nothing is uploaded, and no network fetcher module is added.
- Coil AsyncImage asynchronously displays local thumbnails with crossfade + built-in memory cache. Until available, the native decorative book-cover placeholder remains.
- Only the cover loading path is changed; reader and library data remain untouched.
- Android source build and unit tests must pass CI before merging.
- Material 3 Adaptive and Roborazzi are intentionally deferred to subsequent isolated updates. Current tablet layout and browser preview are already responsive; adding dependencies without adoption provides no benefit.

## Validation
GitHub Actions :app:assembleDebug and :app:testDebugUnitTest plus real-device testing on a populated 13-inch tablet. The web prototype does not render native Coil thumbnails.
