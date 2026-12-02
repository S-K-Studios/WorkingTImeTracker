# Work Time Tracker — SNAPSHOT

**Project:** Work Time Tracker · **Version:** 1.9.3.0.0 (MAJOR.MINOR.PATCH.BUILD.ISSUE) · **Publisher:** SK Studios (Personal Use Only)

## Current state
- Stack / entry points: native Android — Kotlin, Jetpack Compose, Room (schema v11), Glance widget, WorkManager. Entry: `WorkTrackerApp` (crash logger) → `MainActivity` → `AppRoot` (setup if not onboarded, else tabs).
- Layout: `data/` (Room, SettingsStore, BackupManager, `DataWiper`), `domain/` (SummaryEngine, `PayCycle` pay-period engine, AllowanceEngine, Rota), `pay/` (tax engine, Allowances), `diag/` (CrashLogger), `ui/` (screens; `OnboardingScreen`, `PayslipFields`, `PayExtrasUi`, `SettingsOutlines`, `DiagnosticsUi`), `util/PermissionRequests`.
- Package `com.worktracker`; offline only (no INTERNET permission); APK `release/WorkTimeTracker-1.9.3.0.0.apk`.
- Jobs: each has its own title + company (`name` = combined label), rate, rota, allowances, pay cycle and records.
- Pay cycles: weekly / bi-weekly / 4-weekly / monthly; cut-off = fixed weekday/date or N days before payday (quick 7 / 14 / 0 / custom).
- UI system (1.8): `ui/theme/Type.kt` (CardShape 16dp, MinTouch 48dp, tnum), `ui/Haptics.kt`, `ui/IosKit.kt` (`AnimatedSection`, haptic buttons), `ui/HomeExtras.kt` (cut-off pill, offline badge, empty state), `domain/PayslipCountdown.kt`.

## Root causes found
- 1.5 launch crash (`Can only use lower 16 bits for requestCode`, `MainActivity.kt:139`): activity-result launcher on a `FragmentActivity`; fixed with `PermissionRequests.requestIfNeeded` (guard + fixed-code fallback). Reproduced and caught on-device (see GOTCHAS).
- Delete all data (fixed in 1.7): never cleared the onboarding flag, legacy prefs, app lock, reminders or export files; the screen's coroutine scope would also have been cancelled mid-wipe. Now `DataWiper` + `SettingsStore.clearAll()` in the ViewModel scope.

## Verification
- Tests / build: see VERIFY.md (unit tests, lint, release build, aapt, signature, checksum).
- Visual (Pixel_6a, API 34, 1.8): Dark Home (cut-off pill, offline badge, hero, empty state, undo snackbar now dismisses), History, Guide, Settings, EditDay confirmed. Earlier (1.7): Dark: welcome, Your job, payday & cut-off (weekly and 2-weekly with Next payday + five cut-off cards), confirmation summary (stacked rows after a layout fix), dashboard with active-job label, all Settings outlines, Delete all data screen, post-wipe welcome with the "All data deleted" notice. Light: post-wipe welcome, Settings top with outlines after re-setup. Re-setup after the wipe produced exactly one fresh "Job 1" with weekly defaults (no stale data); `shared_prefs/settings.xml` was an empty map after the wipe.
- Light + Dark (1.9, Pixel_6a): Home with Log Today's Pattern and +30m/+1h chips, take-home show/hide, Settings > Bank holidays / Estimated take-home, History week with the Summer bank holiday badge confirmed; DB migration 11→12 confirmed on-device in Dark (existing data opened).
- Needs manual check: Light-theme Home/History/Settings/setup, keyboard overlap on EditDay with IME, Monthly / 4-weekly / custom-days UI paths, second-job switcher, Export Log File share sheet.
- Privacy posture (audited 1.9.3): no INTERNET permission, cloud auto-backup disabled for all domains, widget hides pay under App lock, restore validates every number/date.
