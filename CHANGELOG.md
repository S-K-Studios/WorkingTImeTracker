# Changelog

Versioning: `MAJOR.MINOR.PATCH.BUILD.ISSUE` (e.g. `1.5.0.0.0`). `ISSUE` is `0` for a planned release and is
incremented for hot-fix re-issues of the same build. `versionCode` increases with every Play upload.

## 1.9.3.0.0 — 2026-12-02 — Privacy and import hardening from the full audit (versionCode 14)

### Fixed
- Android Auto Backup would have uploaded the pay database and settings to the user's Google account, contradicting "your data stays on this device". Cloud backup is now excluded for every domain (`data_extraction_rules.xml` cloud-backup; `backup_rules.xml` for Android 11 and older). Direct device-to-device transfer stays on (local).
- The home-screen widget showed take-home pay while App lock was on (it bypasses the lock screen) and ignored the take-home toggle. With App lock on it now shows "Locked" and no money; with take-home off it shows gross pay. Toggling App lock refreshes the widget.
- Backup restore trusted every number: NaN / "Infinity" / negative / absurd hourly rate, pension %, multipliers, NI rate, rate override and extra pay now fall back to defaults; anchor dates are clamped to 1970–~2243 (an out-of-range epoch day made `LocalDate.ofEpochDay` throw while drawing screens); leave-year month/day and rotation weeks are clamped; records with an implausible day or for a job that is not in the file are skipped; jobs without an id get one so their records stay linked.

### Audited and found clean
- Manifest: no INTERNET / network-state permission; only the launcher activity is exported; widget receiver, FileProvider (cache `exports/` only) not exported. No analytics / network / WebView libraries. No `Log` / `println` calls (the local crash log holds stack traces only). All Room `@Query` statements are parameterized; the only raw SQL is a constant (`DELETE FROM sqlite_sequence`).
- Pay cycles: weekly, fortnightly, 4-weekly and monthly (incl. 31st in short months, leap years, year boundaries, bank-holiday payday shift) have unit tests.
- Visual: Guide topic boxes (Light and Dark) and the Dark Finish-time picker confirmed on the emulator.

### Tests
- `AuditHardeningTest`: import validation, widget privacy rule, and guards that read the real manifest and backup rules (no INTERNET, only the launcher exported, cloud backup excluded for every domain).

## 1.9.2.0.0 — 2026-12-01 — Start, finish & breaks on Add/Edit shift (versionCode 13)

### Added
- Edit Day: collapsible "Start, finish & breaks" section (collapsed unless the shift already has times or a break; animated, rotating chevron). Start / Finish time pickers (24 h; finish at or before start is overnight, +1 day), break chips 0/15/30/45/60m + custom minutes, live Net worked hours (tabular numerals). Finish/start drive the Hours field; hand-editing hours clears the recorded times.
- `DayRecord.startMinute` / `finishMinute` (-1 = not recorded); Room v13 with additive `MIGRATION_12_13`; included in backup/restore (older backups restore as "not recorded").
- Settings > Diagnostics sits in its own outlined section box.

### Fixed
- Delete All Data also resets the AUTOINCREMENT counters (`sqlite_sequence`), so job ids restart at 1.
- Every fresh start logged a caught `IllegalArgumentException: Can only use lower 16 bits for requestCode` (launch/permission): the Activity Result launcher always generates >16-bit codes on a FragmentActivity. The notification-permission request now uses `ActivityCompat.requestPermissions` with a valid code directly; a fresh install shows 0 log entries.
- Quick-log overtime chips clear recorded clock times (the hours no longer match them).

### Tests
- `ShiftTimesTest`: standard and overnight spans, break deduction, section default state, existing fields intact, backup round trip + legacy backup, quick-log interaction.

## 1.9.1.0.0 — 2026-11-27 — Complete Delete All Data, outlined sections (versionCode 12)

### Fixed
- Delete All Data now also removes the local crash log and its "unseen crash" flag, the whole cache dir (not just `exports/`), external cache, `files/datastore`, and dismisses shown notifications; cancels all WorkManager work (not just the daily reminder). The onboarding flag (settings) is cleared last so the welcome screen appears only after everything else is clean.

- The Delete all data confirmation box was case-sensitive ("Delete Data") while the header showed the phrase in capitals, so typing what was shown left the button disabled. The match is now case-insensitive.

### Changed
- Settings sections (Weekly schedule, Pay, Pay cycle, Allowances, Leave, Reminders, Security, Rate tables, Backup) and Guide topics sit in a `SectionBox`: 1.5dp outline (new `outline` colour, >= 3:1 vs page and card in Light and Dark), subtle fill, larger title.

### Tests
- `DataWipeTest`: full-wipe leaves no prefs keys, files, diagnostics or notifications; settings step runs last. `DesignSystemTest`: outline contrast.

## 1.9.0.0.0 — 2026-11-27 — UK bank holidays, optional take-home, Home quick-log (versionCode 11)

### Added
- Offline UK bank-holiday calendar (England & Wales default, Scotland, Northern Ireland; rule-based, tested 2026–2035) with weekend/Christmas/New Year substitution; region selector in Settings > Pay > Bank holidays.
- Monthly paydays and "last working day" move to the preceding working day past weekends and (option "Pay before bank holidays", on by default) bank holidays. Fixed cut-off dates are measured from the nominal payday so periods stay stable.
- Bank Holiday badge + holiday name on schedule/history days; Bank holiday × uplift sits with the region setting.
- Optional Estimated Take-Home: "Show Estimated Take-Home" toggle (Settings and on the Home payslip card), employee NI toggle and rate override, per-job tax code and pension %; gross pay incl. allowances stays the headline; estimates labelled and disclaimed. Payslip summary in Settings shows the per-period estimate.
- Home: "Log Today's Pattern" one-tap action and +30m / +1h overtime chips (48dp) with Undo and haptics; rest days get an ad-hoc worked entry.
- Room schema v12 (additive `MIGRATION_11_12`); backup/restore carries the new fields.

### Tests
- `UkBankHolidayPaydayTest`, `TakeHomeEstimateTest`, `QuickLogTest`.

## 1.8.0.0.0 — 2026-11-27 — UI/UX refinement: calm surfaces, motion, empty states, cut-off pill (versionCode 10)

### Added
- Home: payslip **cut-off pill** ("Cut-off in N days", cut-off date, payday; turns orange when due today/tomorrow; tap opens Pay settings), "Offline · private" badge, active-job label.
- Polished **empty states** (no shifts logged, no allowances, no confirmed shifts in a period) with calm copy and direct actions.
- Subtle **haptics** on primary actions, confirmations, toggles, segmented controls and destructive buttons (`Haptics`, failure-safe).
- **Undo** snackbar after confirming today.

### Changed
- Calmer Light/Dark surface palette, 16dp card corners everywhere, hairline borders/dividers, 48dp minimum touch targets, tabular numerals on every text style, `imePadding` on screens.
- Motion: screen fade/slide transitions, animated expand/collapse of Settings sections, animated setup steps, `animateContentSize` on cards.
- Tests: `PayslipCountdownTest`, `DesignSystemTest` (shape/touch constants, tnum, WCAG-style contrast in both palettes, haptics).

### Deferred (see BACKLOG)
- UK bank-holiday table for last-working-day paydays, optional take-home estimate toggle, "Log Today's Pattern" and +30m/+1h chips.

## 1.7.0.0.0 — 2026-11-27 — Delete-all fix, jobs, UK pay cycles, Settings outlines (versionCode 9)

### Fixed
- **Delete all data** did not return to setup and left data behind: the onboarding flag was never cleared, legacy
  settings, app lock and scheduled reminders survived, and exported CSV/Excel files stayed in cache. It now wipes the
  database, every setting, reminders, export files and the widget (each step isolated so one failure can't leave the
  rest behind), clears in-memory state, and routes to the welcome screen with an "All data deleted" notice.
  The wipe runs in the ViewModel scope and a fresh NavController is used afterwards, so no stale route survives.

### Added
- Congratulatory welcome with a quick-steps outline; **Job title** and **Company** captured separately (setup and
  Settings), combined into the job label shown on Home, the job switcher and Settings. Jobs stay fully separate.
- **Weekly, bi-weekly, every-4-weeks and monthly** pay cycles; monthly payday as a fixed date or last working day
  (optional move to the previous Friday on weekends, month-end clamping); fortnightly/4-weekly anchored on a chosen payday.
- **Customizable cut-off**: 1 week, 2 weeks, none (payday), custom days before payday, or a fixed weekday / date.
- Descriptive outline under every Settings option (current job & company, pay cycle & cut-off, pattern, allowances,
  diagnostics, toggles and actions). DB v11 (additive migration).

### Changed
- Monthly paydays that fall on a weekend are paid on the previous Friday by default (switchable).

Publisher: SK Studios (Personal Use Only)

## 1.6.0.0.0 — 2026-11-27 — Launch-crash fix, payslip periods, allowances, diagnostics (versionCode 8)

### Fixed
- **Fatal launch crash** `IllegalArgumentException: Can only use lower 16 bits for requestCode` at
  `MainActivity.kt:139` (`permLauncher.launch(POST_NOTIFICATIONS)`). The grant is now checked first, the launcher
  call is guarded, and a classic `requestPermissions` with a fixed in-range code (4101) is the fallback.
- Unknown stored record types no longer throw (`DayRecord.recordType` falls back to WORKED); legacy/partial
  preferences, reminder scheduling, widget refresh, first-run seeding and setup saving are all guarded.

### Added
- Full-screen 3-zone setup (pinned step header, balanced scrolling middle, pinned footer above the nav bar/IME),
  1–4 week pattern cards (also in Settings; switching keeps stored weeks), payday + payroll cut-off with weekly or
  monthly cadence (month-end clamping), optional Sunday premium / night allowance / custom allowances / per-shift
  ad-hoc extras, base-vs-allowance totals, and a payslip-period summary in Settings. DB v10 (additive migration).
- Local-only crash logger (`crash_logs.json`, 200 KB cap, private storage), "Previous session crashed" banner,
  and Settings > Diagnostics & Issue Logs (view, copy, export via share sheet, clear).

Publisher: SK Studios (Personal Use Only)

## 1.5.0.0.0 — 2026-11-26 — Audit, fixes and UI/UX refresh (versionCode 7)

### Fixed (engine, with regression tests in `EngineAuditTest`)
- Auto-detected bank holidays were missed when a Mon–Sun week straddled 6 April (e.g. Good Friday 2023);
  the lookup used only the first day's tax year.
- Statutory Sick Pay was paid for sickness recorded on a rest day; SSP now counts scheduled days only.
- Cumulative Income Tax: the personal-allowance taper compared year-to-date pay with the full-year £100k
  threshold; it now uses the annualised run-rate.

### Fixed (data, widget, stability)
- Widget "Confirm today" stored hours as a `Float` (7.3 became 7.300000190734863) and could overwrite a day
  changed since the widget last refreshed. Hours now round-trip exactly and the callback re-checks the day.
- Widget did not refresh after tax-rate changes; it now does.
- Backup import no longer accepts records with an unknown type (would crash the app on next launch) and clamps
  hours / break minutes to sane ranges.
- Restore, clear-all and delete-job now run in a single Room transaction (no half-restored data).
- Room destructive fallback is limited to versions 1–2 only; unexpected version gaps no longer silently wipe data.
- Edit Day: malformed hours are rejected (previously saved as 0), hours capped at 24, break capped at shift
  length, rate override must be positive.
- Removed unused legacy code in `SettingsStore` and `DayRecordDao`.

### Changed (UI/UX)
- New geometric clock-dial / progress-arc logo (adaptive + monochrome icon) and in-app `AppLogoMark`.
- Refined slate + teal-emerald Material 3 palette (light and dark), WCAG AA text contrast.
- Tabular numerals (`tnum`) on every hours, rate, tax, NI and net-pay figure.
- Home: hero "Today" card (status, Confirm / Add shift action, today's gross estimate) and a Gross / Tax / NI /
  Take-home period card.
- History/Home day rows: shift-type pills, 48dp+ touch targets.
- Glance widget matches the new palette and uses tabular readouts.
- Settings footer: `Work Time Tracker v1.5.0.0.0 · SK Studios (Personal Use Only)`.

Publisher: SK Studios (Personal Use Only)
