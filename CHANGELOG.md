# Changelog

Versioning: `MAJOR.MINOR.PATCH.BUILD.ISSUE` (e.g. `1.5.0.0.0`). `ISSUE` is `0` for a planned release and is
incremented for hot-fix re-issues of the same build. `versionCode` increases with every Play upload.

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
