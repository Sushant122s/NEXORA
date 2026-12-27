# NEXORA `TASK-0011` Test Report

- **Commit Under Test:** `896b402`
- **CI Run:** [`52059225077`](https://github.com/Sushant122s/NEXORA/actions/runs/52059225077) — **`success`** (`5m02s`, unit tests + debug APK + lint report + CI diagnostics JSON all green)
- **Android Lint:** **`errorCount: 0`**, **`newApiErrors: 0`**, `warningCount: 255` (`DefaultLocale: 23`)

## 1. Automated Suite (`NexoraTask0011FullCatalogTest.kt`)
1. **`all150FxPresetsResolveWithExactIdAnd20ChannelParameters`** — Resolves all `150` FX IDs, verifies exact identity preservation, clamps, and asserts **`150` unique 20-channel resolved shader signatures**.
2. **`all150AnimationPresetsEvaluateDirectlyThroughBridge`** — Resolves & evaluates all `150` `In`/`Out`/`Combo` animation IDs directly via `NexoraProCatalogEngineBridge.evaluateCombinedAnimations`, verifying safe alpha/zoom/blur ranges.
3. **`all150TransitionPresetsSupportExactABOverlapPlanningAndEvaluation`** — Plans symmetric A/B overlap windows & runs both `evaluateOutgoing` and `evaluateIncoming` across all `150` transition IDs, verifying `blendWeightOut + blendWeightIn == 1.0`, plus asserts honest flagging of legacy `fade`/`dissolve` shared formula.
4. **`abOverlapWindowClampsSafelyForShortClips`** — Verifies short clips (`500 ms` + `400 ms` with `1200 ms` requested overlap) clamp safely to `200 ms` without duration inversion.

## 2. Prior Suites Maintained
- All `20` pre-existing JVM test files (incl. `NexoraTask0009MasterTest`, `NexoraTask0009Milestone5Test`, `NexoraTask0010LutShaderTest`, `NexoraTask0006ImageRoutingTest`, `NexoraSmartBugDetectorTest`, `NexoraTask0008ForensicsTest`) remain intact and run in CI.

## 3. Device Testing (`Vivo T2 Pro 5G` / `V2321` / Android 15 SDK 35)
- **Status:** **`NOT RUN`** (no physical device connected to CI/workstation).
