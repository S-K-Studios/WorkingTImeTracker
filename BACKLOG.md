# Work Time Tracker — BACKLOG

**Project:** Work Time Tracker · **Version:** 1.9.3.0.0 (MAJOR.MINOR.PATCH.BUILD.ISSUE) · **Publisher:** SK Studios (Personal Use Only)

## Plan / open work
- [ ] Weekly / fortnightly / 4-weekly paydays that land on a bank holiday are not shifted (only monthly paydays are).
- [ ] Re-check Light-theme + bank-holiday badge on a device with the Scottish St Andrew's Day and NI regions (unit-tested only).
- [ ] Capture Light-theme screenshots (Home, History, Settings, setup) on a clean emulator; audit keyboard overlap on EditDay with IME up.
- [ ] Instrumented (Compose UI / Room) tests: setup → dashboard, and Delete all data against a real in-memory Room DB (today: JVM tests with a fake SharedPreferences + manual emulator run).
- [ ] Align `androidx.activity` / `androidx.fragment` versions so the permission launcher no longer needs the fallback (guard stays regardless).
- [ ] "Last working day" ignores bank holidays (weekends only) — optionally use the job's bank-holiday nation.
- [ ] Apply an allowance to a whole pay period (today: per shift only).
- [ ] Base-vs-allowance split in tax-year-to-date and History month views.
- [ ] Restore-from-backup option on the welcome screen after Delete all data.

## Done
- 1.9.3.0.0: audit fixes: cloud auto-backup off, widget respects App lock + take-home toggle, backup import validation.
- 1.9.2.0.0: Edit Day start/finish/breaks section (overnight, chips, net hours), DB v13, permission-request fix, sqlite_sequence reset.
- 1.9.1.0.0: complete Delete All Data (diagnostics, caches, notifications, all work) + outlined SectionBox containers.
- 1.9.0.0.0: offline UK bank-holiday calendar + region (E&W default) + bank-holiday-aware monthly paydays + badge, optional take-home toggle with NI toggle/rate, Log Today's Pattern + +30m/+1h chips, DB v12.
- 1.9.0.0.0: calm palette, 16dp/48dp/tnum design tokens, haptics, motion (nav, sections, setup steps), empty states, cut-off pill + offline badge, undo snackbar, DesignSystemTest + PayslipCountdownTest.
- 1.9.0.0.0: Delete all data end to end, welcome + job title/company, weekly/bi-weekly/4-weekly/monthly pay cycles with customizable cut-off, Settings outlines, DB v11.
- 1.6.0.0.0: launch-crash fix, 3-zone setup, 1–4 week pattern cards, payday/cut-off + payslip periods, Sunday/night/custom/ad-hoc allowances, local crash logger + banner + Diagnostics screen, DB v10.
- Open: the notification-permission prompt re-appears whenever the activity is recreated (e.g. a theme switch) until Android blocks it after two denials; remember "asked" once (a settings flag cleared by Delete all data).
- Open: weekly / fortnightly / 4-weekly paydays are still not shifted for bank holidays (monthly ones are).
