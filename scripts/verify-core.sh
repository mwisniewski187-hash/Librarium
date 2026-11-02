#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if ! command -v kotlinc >/dev/null || ! command -v kotlin >/dev/null; then
    echo 'Need Kotlin compiler (kotlinc + kotlin) installed' >&2
    exit 2
fi
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT
SRC=app/src/main/java/pl/librarium/reader
kotlinc "$SRC/EpubArchive.kt" "$SRC/PageLayout.kt" "$SRC/SpeechChunks.kt" "$SRC/ReadingPosition.kt" "$SRC/ReadingTime.kt" "$SRC/ReadingPreset.kt" "$SRC/ReadingPalette.kt" "$SRC/PdfSpread.kt" app/src/main/java/pl/librarium/network/SafeSourceUrl.kt app/src/main/java/pl/librarium/LibraryShelf.kt -d "$WORK/core.jar"
kotlinc -cp "$WORK/core.jar" scripts/VerifyCore.kt -d "$WORK/tests.jar"
kotlin -cp "$WORK/core.jar:$WORK/tests.jar" VerifyCoreKt samples/Witaj_w_Librarium.epub
