# Work Time Tracker — GOTCHAS

**Project:** Work Time Tracker · **Version:** 1.6.0.0.0 (MAJOR.MINOR.PATCH.BUILD.ISSUE) · **Publisher:** SK Studios (Personal Use Only)

One or two lines per resolved bug: root cause + fix.

- `Can only use lower 16 bits for requestCode` (1.5.0.0.0 launch crash): `rememberLauncherForActivityResult(...).launch` on a `FragmentActivity` hits `ActivityCompat.requestPermissions` with a registry code > 0xFFFF. Fixed by `PermissionRequests.requestIfNeeded` (guarded launch + fixed-code fallback).
- Shell/Gradle on this machine: first cold Gradle build takes ~5 min; emulator needs `-gpu swiftshader_indirect` and animations off to avoid ANRs on cold start.
- Do not change `PaySettings.payFrequency` for payslip grouping — it drives tax maths (weekly basis). Payslip cadence is the separate `payslipFrequency`.
