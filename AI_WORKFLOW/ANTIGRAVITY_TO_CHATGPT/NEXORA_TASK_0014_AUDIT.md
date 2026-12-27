# NEXORA `TASK-0014` Audit — Real Device Validation, Rendering Hardening & Regressions

- **Task ID:** `TASK-0014` (PR #15 — **MERGED** at `fece3a9`)
- **Base SHA:** `fece3a9` (backup branch: `backup/task0013-pre-task0014`)
- **Fix Commit SHA:** `1b49c7d`
- **Date:** `2026-12-27`

## Real Defects Caught Auditing `TASK-0013` Source Code
| ID | Priority | Location | Root Cause | Exact Fix | Status |
|---|---|---|---|---|---|
| `T14-001` | `P1` | `NexoraV9ExportEngine.kt` / `NexoraTransitionShaderEffect.kt` | Dual-sequence A/B cross-dissolve drove top-lane `VideoCompositorSettings.setAlphaScale(alpha)` **while** `NexoraTransitionShaderEffect` ALSO multiplied `col *= uAlpha` on both lanes — double-dimming overlap midpoints toward dark muddy frames | Added `suppressAlphaDim = willUseABDualSequence` so GLES transition shader preserves full brightness during Porter-Duff `SRC_OVER` blend | `Implemented` & `Unit tested` |
| `T14-002` | `P1` | `NexoraV9ExportEngine.kt` (`laneAItems` / `laneBItems`) | For even clip counts (`[A, B]`), `sequences[0]` (`laneA`) ended at `c0.endMs` while `sequences[1]` (`laneB`) ran through `totalDurationMs`, risking premature truncation on Media3 `1.4.1` | Padded shorter lane with trailing transparent `4×4` PNG gap so `laneA.duration == laneB.duration == abSched.totalDurationMs` | `Implemented` (device output `Not verified`) |
| `T14-003` | `P1` | `NexoraV9ExportEngine.kt` (`cancelExport`, stale listener branches) | `nexora_ab_gap_<jobId>.png` & `sfxMixWav` were NOT deleted on `cancelExport()` or stale `activeJobId != jobId` listener callbacks | Tracked `activeTempFiles` + `cleanupActiveTempFiles()` across `cancelExport()`, `onCompleted`, and `onError` | `Implemented` |
| `T14-004` | `P2` | `NexoraTransitionShaderEffect.kt` | GLES shader fallback logged to `Log.w` only; export completion message could silently look identical to a full shader render | Added `NexoraTransitionShaderDiagnostics` counter/reason reset per export; appends `(shader fallback xN)` to export result message if triggered | `Implemented` & `Unit tested` |
| `T14-005` | `P2` | `NexoraV9ExportEngine.kt` | `computeTimelineDurationMs` did not subtract A/B overlap durations | Added `computeEffectiveDurationMs(...)` reusing `NexoraABCrossDissolvePlanner` | `Implemented` & `Unit tested` |
