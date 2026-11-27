# Work Time Tracker — BACKLOG

**Project:** Work Time Tracker · **Version:** 1.7.0.0.0 (MAJOR.MINOR.PATCH.BUILD.ISSUE) · **Publisher:** SK Studios (Personal Use Only)

## Plan / open work
- [ ] Instrumented (Compose UI / Room) tests: setup → dashboard, and Delete all data against a real in-memory Room DB (today: JVM tests with a fake SharedPreferences + manual emulator run).
- [ ] Align `androidx.activity` / `androidx.fragment` versions so the permission launcher no longer needs the fallback (guard stays regardless).
- [ ] "Last working day" ignores bank holidays (weekends only) — optionally use the job's bank-holiday nation.
- [ ] Apply an allowance to a whole pay period (today: per shift only).
- [ ] Base-vs-allowance split in tax-year-to-date and History month views.
- [ ] Restore-from-backup option on the welcome screen after Delete all data.

## Done
- 1.7.0.0.0: Delete all data end to end, welcome + job title/company, weekly/bi-weekly/4-weekly/monthly pay cycles with customizable cut-off, Settings outlines, DB v11.
- 1.6.0.0.0: launch-crash fix, 3-zone setup, 1–4 week pattern cards, payday/cut-off + payslip periods, Sunday/night/custom/ad-hoc allowances, local crash logger + banner + Diagnostics screen, DB v10.
