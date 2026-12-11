# Librarium — release quality gates (pre-RC)

This document describes verification, **not** a completed v0.20 release.

## Scope

The Android workflow builds a **debug APK only**. A successful build is not a signed production release, a migration test, or a physical-device test. Do not distribute it as v0.20 RC.

## Automated checks

- `:app:assembleDebug` — native Android build.
- `:app:testDebugUnitTest` — JVM/Robolectric tests.
- `:app:lintDebug` — Android lint.
- `:app:verifyRoborazziDebug` — compare approved UI snapshots without silently overwriting goldens.
- APK provenance — SHA-256, source commit and `apksigner verify --print-certs` for the generated **debug** artifact.

The workflow fails if any command fails (`pipefail`), or if no APK is produced. Logs, test reports and APK provenance are retained as separate artifacts. No secrets or signing keys are added.

## Manual gates before a release candidate

1. Verify v0.13 installation's package name and signing certificate. An APK with a different certificate **cannot** upgrade it in place.
2. Test v0.13 → target version on a copy of real data without uninstalling; verify books, reading position, notes and collections.
3. Separately test backup → uninstall → install → restore; verify hashes and record counts. Never uninstall before confirming backup.
4. Test corrupt archives, out-of-space, process death, malformed EPUB/PDF, offline catalog and interrupted downloads.
5. Run a mixed EPUB/PDF/notes session for at least 60 minutes on a physical ~13-inch tablet, and a phone smoke test. Record Android version and outcome.
6. Release only from a frozen final commit with successful CI **after** merge to main, release signing verification, Polish installation guide, changelog, limitations and recovery plan.

## Gate record

`Gate ID | PASS/FAIL/NOT RUN | commit SHA | test device | evidence URL | issue | reviewer`

No evidence means NOT RUN, not PASS. Any unverified P0 gate means NO-GO.

See [issue #17](https://github.com/mwisniewski187-hash/Librarium/issues/17) for the full matrix.
