# Material 3 Adaptive Navigation — Librarium

Native Android navigation is now implemented with the stable `androidx.compose.material3:material3-adaptive-navigation-suite:1.3.0` artifact.

- Navigation bar for compact windows, rail/drawer for wider windows according to library window-size and posture policies.
- One destination state; no duplicate hard-coded NavigationBar/NavigationRail branches.
- The reading screen remains distraction-free and is not wrapped in application navigation.
- Library, downloads, discover and settings keep their previous state and behavior.
- App theme colors are respected for Material surfaces.
- This is native Jetpack Compose code, **not** an HTML preview modification.

Validation: `assembleDebug`, `testDebugUnitTest`, then check on 13-inch landscape/portrait and split-screen. Screenshot regression infrastructure is planned separately. The emulator screenshot workflow currently fails at emulator boot and must not be presented as passing.
