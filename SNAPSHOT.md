# Work Time Tracker — SNAPSHOT

**Project:** Work Time Tracker · **Version:** 1.6.0.0.0 (MAJOR.MINOR.PATCH.BUILD.ISSUE) · **Publisher:** SK Studios (Personal Use Only)

## Current state
- Stack / entry points: native Android — Kotlin, Jetpack Compose, Room (schema v10), Glance widget, WorkManager. Entry: `WorkTrackerApp` (crash logger) → `MainActivity` → `AppRoot` (setup if not onboarded, else tabs).
- Layout: `data/` (Room, SettingsStore, BackupManager), `domain/` (SummaryEngine, PayPeriods, AllowanceEngine, Rota), `pay/` (tax engine, Allowances), `diag/` (CrashLogger), `ui/` (screens; `OnboardingScreen` 3-zone setup, `PayExtrasUi`, `DiagnosticsUi`, `SettingsPayExtras`), `util/PermissionRequests`.
- Package `com.worktracker`; offline only (no INTERNET permission); APK `release/WorkTimeTracker-1.6.0.0.0.apk`.

## Root causes found
- Fatal launch crash `IllegalArgumentException: Can only use lower 16 bits for requestCode` at `MainActivity.kt:139`: `ActivityResultLauncher.launch(POST_NOTIFICATIONS)` on a `FragmentActivity` routes through `ActivityCompat.requestPermissions`, which rejects the registry's request codes (> 0xFFFF). Reproduced on the Pixel_6a emulator (API 34) with the new guard: the exception was caught, logged non-fatally by `CrashLogger` (stack in `files/diagnostics/crash_logs.json`) and the classic fallback (code 4101) showed the permission dialog. Fix: `PermissionRequests.requestIfNeeded` (check grant → guarded launch → fallback).
- Hardening: `DayRecord.recordType` no longer throws on unknown types; `SettingsStore` reads tolerate wrong-typed prefs; widget refresh, reminder scheduling, setup save and first-run seeding are try/catch guarded.

## Verification
- Tests / build: see VERIFY.md (unit tests, lint, release build, aapt, signature, checksum).
- Visual (Pixel_6a, API 34): confirmed — Dark: welcome, rate, pattern cards, 1-week hours grid, payday/cut-off, extra pay, confirmation summary, completing setup (no crash, permission dialog shown), post-setup dashboard, cold relaunch. Light: welcome, payday/cut-off, cold-launch dashboard, Settings > Diagnostics. Footer button clears the nav bar in every captured step.
- Needs manual check: 2–4 week setup flow and Monthly payday fields on-device; Edit Day allowance fields; crash banner appearance after a real fatal crash; Export Log File share sheet.
