# Work Time Tracker — BACKLOG

**Project:** Work Time Tracker · **Version:** 1.6.0.0.0 (MAJOR.MINOR.PATCH.BUILD.ISSUE) · **Publisher:** SK Studios (Personal Use Only)

## Plan / open work
- [ ] Instrumented (Compose UI) test for setup completion → dashboard; currently covered by pure-logic unit tests plus manual emulator run.
- [ ] Align `androidx.activity` / `androidx.fragment` versions so the launcher path no longer needs the fallback (guard stays regardless).
- [ ] Pay periods beyond WEEKLY/MONTHLY (fortnightly, four-weekly) — needs tax-engine period support.
- [ ] Apply an allowance to a whole pay period (today: per shift only).
- [ ] Tax-year-to-date and History month views: show base vs allowance split.

## Done
- 1.6.0.0.0: launch-crash fix, 3-zone setup, 1–4 week pattern cards, payday/cut-off + payslip periods, Sunday/night/custom/ad-hoc allowances, local crash logger + banner + Diagnostics screen, DB v10.
