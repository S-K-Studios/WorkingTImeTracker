# Work Time Tracker — GOTCHAS

**Project:** Work Time Tracker · **Version:** 1.7.0.0.0 (MAJOR.MINOR.PATCH.BUILD.ISSUE) · **Publisher:** SK Studios (Personal Use Only)

One or two lines per resolved bug: root cause + fix.

- `Can only use lower 16 bits for requestCode` (1.5.0.0.0 launch crash): `rememberLauncherForActivityResult(...).launch` on a `FragmentActivity` hits `ActivityCompat.requestPermissions` with a registry code > 0xFFFF. Fixed by `PermissionRequests.requestIfNeeded` (guarded launch + fixed-code fallback).
- Shell/Gradle on this machine: first cold Gradle build takes ~5 min; emulator needs `-gpu swiftshader_indirect` and animations off to avoid ANRs on cold start.
- Do not change `PaySettings.payFrequency` for payslip grouping — it drives tax maths (weekly basis). Payslip cadence is the separate `payslipFrequency`.
- "Delete all data" looked like it worked but kept the app on the main tabs: `Repository.clearAllData` only emptied Room and re-inserted a job; it never cleared the `onboarded` flag, legacy prefs, app lock, reminders (WorkManager) or `cacheDir/exports`. Fix: `DataWiper` (isolated steps, DB → files → settings last) + `SettingsStore.clearAll()`; run it in the ViewModel scope (the screen leaves composition when onboarding flips) and create the NavController after the onboarding check so no stale route survives.
- Don't put a long string in `ValueRow` (label has `weight(1f)`, so the value gets squeezed into a tall narrow column). Use `StackedRow` for pay-cycle / allowance / job summaries.
- Job `name` always holds the combined "Title · Company" label (set by `Job.withIdentity`); saving pay settings rebuilds the job via `Job.from(...)` — copy `jobTitle`/`company` back or the identity is lost.
- Payslip cut-off model: period for a payday = the days up to and including its cut-off date (`DAYS_BEFORE_PAYDAY` offset, or latest fixed weekday/day-of-month before payday). Offset 0 = cut-off on payday itself.
- Emulator: "Process system isn't responding" right after boot/install is the emulator's system_server, not the app — tap Wait / press Home and give it a couple of minutes.
- Material3 `showSnackbar` with an `actionLabel` defaults to `Indefinite` — pass `SnackbarDuration.Short` and dismiss `currentSnackbarData` first, or the Undo bar lingers across tabs.
- `AnimatedSection` removes its content when collapsed, so state inside a section (text fields, scroll) resets on collapse; keep state in the caller.
- Emulator (Pixel_6a, 2 GB RAM): "not enough space" on install → `adb uninstall` + `pm trim-caches 3G`; flipping `cmd uimode night` can trigger repeated ANR dialogs; the emulator may also have other projects' apps installed that grab focus — check `dumpsys window | grep mCurrentFocus` before screenshotting.
- Another Claude session (Simran Time App) drives the same single Pixel_6a AVD: it relaunches its app, and a plain `emu kill` ends both sessions' emulator. Start with `-read-only` and check `dumpsys window | grep mCurrentFocus` before tapping; taps may otherwise land in the other app.
- `perl -pi` replacement strings interpolate `@Composable` as an empty array (`buildList< () -> Unit>`); use the Edit tool or escape `\@`.
- Fixed cut-off dates must be measured from the NOMINAL monthly payday, not the bank-holiday-shifted one, or a payday shifted earlier than the cut-off day flips pay periods (see `PayPeriods.monthlyCutOff`).

- `rtk ./gradlew ... | tail` buffers all output until Gradle exits, so a slow lint looks hung; run `./gradlew ... --console=plain > log` in the background instead. A stopped shell does not stop its Gradle daemon, and the next run waits on it.
- Delete All Data must clear: DB (2 tables), prefs ("settings"), all WorkManager work, notifications, cacheDir + externalCacheDir, filesDir/diagnostics, filesDir/datastore; settings (onboarding flag) last. Any new storage location must be added to `Repository.wiper` and `DataWipeTest`.

- `MainActivity` is a `FragmentActivity`: use `ActivityCompat.requestPermissions` with a code <= 0xFFFF. `rememberLauncherForActivityResult(RequestPermission)` always throws "lower 16 bits for requestCode" there (it was caught and logged on every fresh start before 1.9.2).
- Shift times are minutes after midnight (-1 = none); a finish <= start means overnight (+1 day), equal times = 24 h. Anything that changes `hours` (e.g. QuickLog overtime) must clear the clock times.
- Emulator taps right after `am start` hit the splash screen; wait ~15 s after a fresh install. Release builds are not debuggable, so `run-as` cannot inspect app files.

- Auto Backup: `allowBackup="true"` + include rules uploads app data to the user's Google account. Keep `<cloud-backup>` with excludes only (and no `<include>`); `AuditHardeningTest` reads the XML and fails the build if that changes.
- Every number read from a backup file must go through `JSONObject.finite(key, default, min, max)`; every date must stay inside `BackupManager.EPOCH_DAY_RANGE` or screens that call `LocalDate.ofEpochDay` can throw.
- The widget runs outside the app's lock screen; anything pay-related it shows must pass through `WidgetPrivacy.figure`.
- Another session's emulator (non read-only) blocks starting a second one ("Another emulator instance is running"); check `adb devices` and the focused app before using it.
