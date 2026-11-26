# WorkTimeTracker

A private, offline Android app for keeping a record of hours worked and estimating UK take-home pay. Built as an ad-free, fully-controlled alternative to store apps — it has **no `INTERNET` permission**, so it cannot show ads, track you, or send your data anywhere.

**Publisher:** SK Studios (Personal Use Only) · **Version:** 1.5.0.0.0 (single source: `versionName` in `app/build.gradle.kts`)

## What it does

- **Weekly schedule** — set expected hours per weekday (repeating). Non-working days are supported (0 hours).
- **Confirm worked hours** — each scheduled working day is pre-filled with its expected hours for you to confirm or adjust. Only confirmed days count toward pay.
- **Absences** — mark a day as **annual leave** or **sick**.
- **Weekly & monthly** views of expected vs confirmed hours and pay.
- **CSV export** of all recorded days.
- Everything is stored locally (Room/SQLite). No account, no network.

## Pay & deductions (estimates, 2026/27)

All figures are **estimates**, clearly labelled in-app, and every rate is **editable** in Settings so the app never goes stale when HMRC changes figures each April.

- **Income Tax** — non-cumulative basis, personal allowance from tax code (default `1257L`), 20/40/45% bands with allowance taper.
  - Tax codes handled: numeric + `L`/`M`/`N`/`T` suffix (e.g. `1257L`, `1100L`), emergency `X`/`W1`/`M1` suffixes, `BR`, `D0`, `D1`, `NT`, `0T`, and `K` codes.
  - **Out of scope (by decision):** Scottish (`S`) codes are not band-accurate — they read the allowance but apply rest-of-UK bands. Scottish tax is intentionally not supported and is not planned. Welsh (`C`) codes are correct (rates match England).
- **National Insurance** — Class 1 employee, weekly thresholds (£242 PT / £967 UEL), 8% / 2%.
- **Pension** — % of pay, with Net pay arrangement / Relief at source / Salary sacrifice handled correctly for tax and NI.
- **Annual leave** — paid at the normal rate ([gov.uk holiday pay](https://www.gov.uk/holiday-entitlement-rights/holiday-pay-the-basics)).
- **Sick pay** — Statutory Sick Pay: lower of £123.25/week or 80% of average weekly earnings, no waiting days, spread across working days ([gov.uk SSP](https://www.gov.uk/statutory-sick-pay/what-youll-get)). Average weekly earnings is approximated as normal expected weekly pay.

Rate sources: [Rates & thresholds for employers 2026 to 2027](https://www.gov.uk/guidance/rates-and-thresholds-for-employers-2026-to-2027).

## Tech stack

Kotlin · Jetpack Compose (Material 3) · Room · MVVM. AGP 8.11 · Gradle 8.14.3 · `compileSdk 36` · `minSdk 26`.

## Build & run

Open in Android Studio and Run, or from a terminal:

```bash
./gradlew installDebug      # build + install on a connected device/emulator
./gradlew testDebugUnitTest # run the tax / NI / SSP unit tests
./gradlew bundleRelease     # signed .aab for Play Console (requires keystore.properties)
```

Play Console requires an Android App Bundle (`.aab`), not an APK — use `bundleRelease`, not
`assembleRelease`, for store submissions. Signing reads from `keystore.properties`
(gitignored; see `app/build.gradle.kts`) — keep that file and its keystore backed up
somewhere safe outside this machine, since losing them blocks future updates to a published
listing. The privacy policy required for the Play Console listing is at
[`docs/privacy-policy.html`](docs/privacy-policy.html) — host it (e.g. GitHub Pages) and
use that URL in the store listing.

## Project layout

```
app/src/main/java/com/worktracker/
  data/     Room entities, DAO, repository, settings store
  pay/      PAYE calculation engine + rate/config models
  domain/   Schedule-driven weekly/monthly summary engine
  ui/       Compose screens (Track, History, Settings, day editor)
  util/     Date, formatting, CSV export helpers
```

Unit tests: `app/src/test/java/com/worktracker/` cover the tax/NI/pension engine and the absence/SSP summary logic.
