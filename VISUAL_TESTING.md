# Librarium — visual regression baselines

The four PNGs under `app/src/test/snapshots/` are **committed, approved visual references** for real Jetpack Compose components rendered by Robolectric/Roborazzi. They are not browser mockups.

The `Librarium — natywne testy wizualne` workflow runs `verifyRoborazziDebug` with these files copied into the expected screenshot directory. An unintended pixel difference fails the PR check and uploads diagnostic images/report. Existing tests cover:
- `reader_studio_tablet.png`: 1100dp landscape tablet
- `paper_themes_tablet.png`: paper theme selector on tablet
- `reader_studio_night.png`: tablet dark theme
- `reader_studio_phone.png`: 360dp phone

Snapshots were generated once on the same pinned Ubuntu/Java/Gradle/Robolectric environment used by verification. They should **never** be silently replaced by every new build. Ordinary screenshots can be viewed in CI artifacts for the current branch.

When a new design is intentional, create a dedicated PR with the new approved PNGs and explain the difference, then update the stored baselines explicitly (using `gradle :app:recordRoborazziDebug` on a matching environment). Do not disable verification to make a regression pass.

Robolectric screenshot tests do not guarantee correct EPUB rendering, device performance, system fonts or PDF behavior on a physical 13-inch tablet. Those still require device testing.
