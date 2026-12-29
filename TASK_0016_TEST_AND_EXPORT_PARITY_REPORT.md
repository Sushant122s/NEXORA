# TASK-0016 — Test & Export Parity Report (`v10.0.27-production`)

## Fresh Local Unit Test Run (`VERIFIED`)
- **Command:** `gradle :app:testDebugUnitTest --no-daemon --stacktrace`
- **Exit Code:** `0` (`BUILD SUCCESSFUL in 6m 23s`)
- **Total Suites:** `27`
- **Total Tests:** **`140`**
- **Failures / Errors / Skipped:** **`0` / `0` / `0`**

### TASK-0016 Suite Breakdown (`NexoraTask0016TimelineTest` — `10/10` PASS)
- `frameTimebase_roundTripsAccuratelyAcrossSupportedFps` (`24, 25, 30, 50, 60` FPS) — **PASS**
- `rollEdit_symmetricallyClampsAndPreservesTotalSequenceDuration` — **PASS**
- `nleOpsRollWindow_preventsAsymmetricDurationDrift` — **PASS**
- `slipEdit_shiftsSourceWindowWithoutChangingTimelineSpan` — **PASS**
- `slideEdit_movesMiddleClipAndAdjustsNeighborsPreservingOuterBounds` — **PASS**
- `liftAndExtractRange_preserveOrCloseGapsCorrectly` — **PASS**
- `fullSnapshotUndoRedo_restoresTracksMarkersAndInOutRange` — **PASS**
- `multiSelectToggleRangeAndLocks_respectLockedClips` — **PASS**
- `enhancedSnap_snapsToPlayheadInOutMarkersAndBeats` — **PASS**
- `groupingAndUngrouping_updatesCanonicalGroupIds` — **PASS**

### Related Suites
- `NexoraV9TimelineEnginePhase1Test` — **`4/4` PASS**
- `NexoraMasterTransformTest` — **`6/6` PASS**

## Preview / Export Parity Verification
- **Lifted & Inserted Gaps (`isGap = true`):**
  - Preview: skips `ExoPlayer`, displays black canvas silently for the exact gap duration.
  - Export: `NexoraEditorExportEngine` preserves `isGap` clips as silent black image slots (`nexora_black_gap.png`, `isMuted = true`, `volume = 0f`) matching preview duration identically.
- **In/Out Range Loop Playback:** Verified in preview loop coroutine (`loopRangeEnabled`, `inPointMs`, `outPointMs`).
- **Symmetric Roll / Slip / Slide:** Driven by shared `NexoraCanonicalTimelineBridge` → `NexoraV9TimelineEngine` updating the exact same `EditorClip` trim windows consumed by both `ExoPlayer` and `NexoraEditorExportEngine`.
- **Physical MP4 Export & Device Gesture QA:** **`NOT RUN`** (awaits CI signed APK build & install on Vivo T2 Pro 5G).
