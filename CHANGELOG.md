# Changelog

Versioning: `MAJOR.MINOR.PATCH.BUILD.ISSUE` (e.g. `1.5.0.0.0`). `ISSUE` is `0` for a planned release and is
incremented for hot-fix re-issues of the same build. `versionCode` increases with every Play upload.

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
