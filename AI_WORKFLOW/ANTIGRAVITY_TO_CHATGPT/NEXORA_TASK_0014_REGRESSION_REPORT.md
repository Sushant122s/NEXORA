# NEXORA `TASK-0014` Regression Report

- **Commit Under Test:** `1b49c7d`
- **CI Run:** [`52066880568`](https://github.com/Sushant122s/NEXORA/actions/runs/52066880568) — **`success`** (`4m26s`, unit tests + debug APK + lint report + CI diagnostics JSON all green)
- **Android Lint:** **`errorCount: 0`**, **`newApiErrors: 0`**, **`warningCount: 232`** (`DefaultLocale: 0`)
- **New Regression Tests (`NexoraTask0014RegressionTest.kt`):**
  1. `suppressAlphaDimPreventsDoubleDimmingDuringABCrossDissolve` — guards `T14-001`.
  2. `shaderFallbackDiagnosticsTrackAndResetCleanly` — guards `T14-004`.
  3. `effectiveDurationAccountsForABOverlapsWithoutOverestimating` — guards `T14-005`.
- **Existing `23` JVM Suites:** Preserved intact (total **`24`** JVM test suites).
