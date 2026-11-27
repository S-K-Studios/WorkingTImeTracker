# Work Time Tracker — VERIFY

**Project:** Work Time Tracker · **Version:** 1.6.0.0.0 (MAJOR.MINOR.PATCH.BUILD.ISSUE) · **Publisher:** SK Studios (Personal Use Only)

## Release checklist
- [x] Version identical in manifest/UI/filenames: `app/build.gradle.kts` (1.6.0.0.0, versionCode 8); `aapt` reports versionName `1.6.0.0.0`; Settings footer shows `v1.6.0.0.0 · SK Studios (Personal Use Only)` (seen on emulator).
- [x] Artifact named `WorkTimeTracker-1.6.0.0.0.apk` (`release\` and `_SK_Studios_Releases\Apps\Work Time Tracker\`); previous 1.5.0.0.0 APK moved to that folder's `_archive_old_builds\`.
- [x] Publisher = SK Studios (Personal Use Only) in UI footer, docs, commit footer.
- [x] Offline-first, zero telemetry: no INTERNET permission in the APK (`aapt dump badging`); crash log stays in app-private storage.
- [x] Tests + build: `./gradlew testDebugUnitTest` BUILD SUCCESSFUL; `./gradlew lintDebug exportReleaseApk` ran to completion (artifact written 2026-11-27 14:23, 13,989,790 bytes).
- [x] `aapt`: package `com.worktracker`, versionCode 8, versionName 1.6.0.0.0, label `Work Time Tracker`, minSdk 26.
- [x] `apksigner verify`: Verifies (APK Signature Scheme v2).
- [x] SHA-256 `d0455d28f175fde2010d7337afdbecc1d052475b7f4e4497fcf94d511bfbc7c4`; `RELEASE_MANIFEST.md` and `checksums.sha256` edited directly after the per-app copy was final (collect scripts not run); the checksum line verified with `sha256sum -c`.

## Visual (Pixel_6a emulator, API 34 — closed afterwards)
Confirmed: Dark — welcome, rate, pattern cards, 1-week hours grid, payday/cut-off, extra pay, confirmation summary, setup completion (permission dialog, no crash), dashboard, cold relaunch. Light — welcome, payday/cut-off, cold-launch dashboard, Settings > Diagnostics. Footer clears the navigation bar in all captured steps.

Needs manual check: 2–4 week setup flow, Monthly payday fields, Edit Day allowance fields, crash banner after a real fatal crash, Export Log File share sheet, Light-theme confirmation step.

## Crash regression
The original `Can only use lower 16 bits for requestCode` exception was reproduced on-device with the new guard; it was caught, logged non-fatally and the fallback dialog appeared. Unit coverage: `PermissionRequestsTest`.
