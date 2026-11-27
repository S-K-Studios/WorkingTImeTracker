# Work Time Tracker — VERIFY

**Project:** Work Time Tracker · **Version:** 1.9.1.0.0 (MAJOR.MINOR.PATCH.BUILD.ISSUE) · **Publisher:** SK Studios (Personal Use Only)

## Release checklist
- [x] Version identical in manifest/UI/filenames: `app/build.gradle.kts` (1.9.1.0.0, versionCode 12); `aapt` reports versionName `1.9.1.0.0`, versionCode 12; Settings footer `v1.9.1.0.0 · SK Studios (Personal Use Only)`.
- [x] Artifact named `WorkTimeTracker-1.9.1.0.0.apk` in `release\` and `_SK_Studios_Releases\Apps\Work Time Tracker\` (byte-identical, `cmp`); superseded 1.5–1.9.0 APKs sit in that folder's `_archive_old_builds\`.
- [x] Publisher = SK Studios (Personal Use Only) in UI footer, docs, commit footer.
- [x] Offline-first, zero telemetry: no INTERNET permission in the APK (`aapt dump badging`).
- [x] Tests + build: `./gradlew testDebugUnitTest lintDebug exportReleaseApk` → BUILD SUCCESSFUL (tests and lint executed, not cached); APK written 2026-11-27 18:20, 14,038,942 bytes.
- [x] `aapt`: package `com.worktracker`, versionCode 12, versionName 1.9.1.0.0, label `Work Time Tracker`, minSdk 26.
- [x] `apksigner verify`: Verifies (APK Signature Scheme v2).
- [x] SHA-256 `708c7156460e6defb78c6f4bb5d4396a17220cc66bb7cf379fb580533f0de0cc`; `RELEASE_MANIFEST.md` and `checksums.sha256` edited directly after the per-app copy was final (collect scripts not run); checksum line verified with `sha256sum -c`.

## Test coverage added in 1.7
- (a) Delete all data: `DataWipeTest` — `SettingsStore.clearAll` leaves storage empty, resets onboarding/current job/app lock/reminders and legacy values; `DataWiper` order (reminders → db → files → settings → widget), failure isolation, export-file deletion.
- (b) Job title & company: `JobIdentityAndOutlinesTest` — labels, fallbacks, survival through settings saves and backup round trip, two jobs with separate rates/allowances/pay rules/records.
- (c) Pay cycles: `PayPeriodsTest` — weekly, bi-weekly, 4-weekly, monthly (fixed day, last working day, weekend adjust, month-end/leap clamping), cut-off 1 week / 2 weeks / none / custom days, every-day-in-exactly-one-period sweeps, out-of-range values.
- (d) Settings outlines: `JobIdentityAndOutlinesTest` — every outline function and constant (non-blank, ≤100 chars) plus exact strings for jobs, job row, pay cycle, allowances, reminders, diagnostics.
- Not unit-testable here: the Room wipe itself (needs Android) and the Compose screens — covered by the emulator run below.

## Visual / on-device (Pixel_6a emulator, API 34 — closed afterwards)
Confirmed (Dark): welcome with quick steps, Your job step, payday & cut-off (weekly; 2-weekly with "Next payday" and five cut-off cards), confirmation summary (a wrapping-row layout bug was found here and fixed with `StackedRow`), setup completion, dashboard with active-job label, every Settings section outline, Diagnostics rows, Delete all data screen → welcome with "All data deleted" notice → relaunch still at welcome; `shared_prefs/settings.xml` empty after the wipe; re-setup gave one fresh "Job 1" (weekly defaults), so nothing stale survived.
Confirmed (Light): post-wipe welcome; Settings top (jobs + outlines) after re-setup.

Needs manual check: Monthly / 4-weekly / custom-days UI paths, adding a second job + switcher chips, Light-theme payday step with the new cut-off cards, Export Log File share sheet, DB contents after the wipe beyond the one-job check (no sqlite3 on the device image).

## 1.8 UI refinement
- Tests: `DesignSystemTest` (16dp/48dp, tnum on all text styles, contrast ≥ thresholds in Light and Dark, Haptics failure-safe), `PayslipCountdownTest`; full `testDebugUnitTest lintDebug exportReleaseApk` green.
- Visually confirmed (Dark, Pixel_6a): Home, History, Guide, Settings, EditDay; Undo snackbar auto-dismisses after fix.
- NOT visually confirmed: Light-theme screens (emulator ANR/focus theft after theme switch), IME overlap on EditDay, haptic feel (no hardware).
- Emulator closed with `adb emu kill`; night mode and animation scales restored.

## 1.9 bank holidays, take-home, quick-log
- Tests: `UkBankHolidayPaydayTest` (E&W/Scotland/NI Good Friday, Easter Monday, May/August, Christmas/Boxing/New Year substitutions, payday shifting, 2026–2035 sweep), `TakeHomeEstimateTest` (weekly/fortnightly/4-weekly/monthly, NI toggle/rate, pension, tax code), `QuickLogTest` (pattern, +30m/+1h, rest day, cap, Undo); full `testDebugUnitTest lintDebug exportReleaseApk` green; PayPeriodsTest still green after the nominal cut-off fix.
- aapt: versionName 1.9.1.0.0, versionCode 12, label Work Time Tracker, no INTERNET permission (`aapt dump permissions`); apksigner v2 verifies.
- Visually confirmed (Pixel_6a, read-only AVD): Dark and Light Home (pattern/chips/take-home show-hide), Settings bank-holiday + take-home groups (both themes), Light History with Summer bank holiday badge; Log Today's Pattern → +30m changed 7.5h → 8h and gross £91.58 → £97.68.
- NOT visually confirmed: Undo snackbar for the new actions (auto-dismissed before capture; same code path as 1.8), Scotland/NI region badges, payday shift display in the cut-off pill, Light Settings top, Export/Diagnostics.
- Emulator instance closed with `adb emu kill`; night mode and animation scales restored.

## 1.9.1.0.0 — Delete All Data + outlined sections
- Unit tests and lint green (`./gradlew testDebugUnitTest lintDebug`); `DataWipeTest` full-wipe + confirmation-phrase tests, `DesignSystemTest` outline contrast.
- Emulator (Pixel_6a, `-read-only`, fresh install of the release APK): visually confirmed Light and Dark Settings with outlined Weekly schedule / Pay / other sections; Pay expanded in both themes; Diagnostics showed 3 entries before wipe; Delete all data typed "DELETE DATA" -> button enabled (was blocked by a case-sensitive match, fixed) -> welcome screen with "All data deleted" notice; force-stop + cold relaunch still lands on welcome.
- Not visually confirmed: Diagnostics log count after the wipe (needs setup to reach Settings again; covered by the unit test), notification/cache/datastore removal on device (release APK is not debuggable, so `run-as` could not list the files; unit-tested only), Weekly schedule expanded, Guide topic boxes.
- Emulator closed; night mode restored to no. The release was signed, `aapt` and v2 verified, no INTERNET permission.
