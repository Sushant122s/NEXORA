# NEXORA Bug & Regression Register (`TASK-0010`)

| ID | Status | Severity | Area | Root Cause | Fix & Commit | Verification |
|---|---|---|---|---|---|---|
| `T10-001` | `FIXED` | `HIGH` | Version Authority | `MainActivity.java` hardcoded `8.1.0-production` (`810`) | Read via `NexoraUpdateManager.INSTANCE.getInstalledVersionName/Code` (`67dd58e`) | CI `51988567062` green (`0` err) |
| `T10-002` | `FIXED` | `HIGH` | Auth Signup | UI hint said `6+ chars`, `AuthRepository` required `8+ chars` | Aligned hint + inline validation + `Show password` on all 3 tabs (`67dd58e`) | CI `51988567062` green (`0` err) |
| `T10-003` | `FIXED` | `MEDIUM` | Recovery Route | `checkRecoveryOnLaunch()` loaded legacy `timelineCtrl` then launched V9 Compose studio | Routed recovery to `screen = 10` (`67dd58e`) | CI `51988567062` green (`0` err) |
| `T10-004` | `FIXED` | `MEDIUM` | Lifecycle Leak | `ui.startLiquidWave()` ValueAnimator not stopped in `onPause()` / `buildShell()` | Added `ui.stopLiquidWave()` in both (`67dd58e`) | CI `51988567062` green (`0` err) |
| `T10-005` | `FIXED` | `MEDIUM` | Light Theme | `UiKit.spinner` dropdown hardcoded white-on-dark-purple; palette mismatch | Switched to `cMain()`/`cCard()` + Obsidian/Cyan palette (`67dd58e`) | CI `51988567062` green (`0` err) |
| `T10-006` | `FIXED` | `MEDIUM` | Billing Safety | `.toUpperCase()` missing `Locale.US` + unencoded `uid` in PostgREST query | Added `Locale.US` + `URLEncoder.encode(..., "UTF-8")` (`67dd58e`) | CI `51988567062` green (`0` err) |
| `T10-007` | `FIXED` | `HIGH` | 3D `.cube` LUT | Picker only applied scalar `ColorAdjustState` offsets | Added `NexoraCubeLutAtlasBuilder`, `NexoraCubeLutGlEffect`, SHA-256 atomic cache, IO pre-parse, persistence (`lutPath`/`lutIntensity`) (`271d76e`) | CI `51988900109` green (`0` err) |
| `T10-008` | `CONFIRMED` | `LOW` | Silent Catches | `91` empty `catch (...) {}` blocks across Java/Kotlin (`MainActivity`: 24, `VideoTimelineController`: 10, `NexoraEditorScreen`: 9) | Scheduled for phased `SafeLog.warn` instrumentation | Backlog |
| `NX-93EA2EFF` | `FALSE_POSITIVE` | `LOW` | Forensics | Pre-`TASK-0008` `extras_*.json` misclassification | Fixed in `TASK-0008`; preserved as `IssueLifecycle.FALSE_POSITIVE` | Verified |
| `T6-IMG-001` | `FIXED` | `CRITICAL` | Image Playback | `IMG-20261226-WA0002.jpg` routed into `ExoPlayer` | Fixed via `NexoraMediaSourceRouter` (`v10.0.19`) | Device re-test `NOT RUN` |
