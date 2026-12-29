# TASK-0016 — Timeline Forensic Baseline

- **Base Commit:** `58b08db6c43c88bcf4ab35562dfcb2cea92922e6` (`main`, `v10.0.26-production`)
- **Task Branch:** `feat/task-0016-professional-timeline-replacement`
- **Audit Scope:** Every timeline model, engine, UI, controller, persistence layer, preview/export adapter, and entry point.

## Key Forensic Findings (Pre-TASK-0016)
1. **Three disconnected timeline implementations existed:**
   - `NexoraV9TimelineEngine.kt` (961 lines): rich NLE engine (roll/slip/slide/insert/overwrite/lift/extract/gaps/groups/markers/multi-select) — **ONLY referenced by `NexoraDiagnosticRegistry.kt`**, completely disconnected from the active Compose UI!
   - `NexoraEditorScreen.kt` inline `NexoraTimelineSection` (349 lines inside a 3,179-line file): the **active UI** managing its own separate `mutableStateOf(listOf<EditorClip>())` state.
   - `VideoTimelineController.java` (1,657 lines) + `MainActivity.renderVideoEditorScreen()` (`screen=10`): legacy Java path — **no longer launched by any Home/Studio/CreatorToolkit button** (kept only as a legacy `recovery_autosave.json` crash-recovery reader).
2. **Confirmed semantic bugs in pre-TASK-0016 active editor:**
   - **`"Lift"`** (`NexoraEditorScreen.kt:2228`) merely set `disabled = true, muted = true` instead of performing a true gap-preserving lift.
   - **`"Extract"`** (`NexoraEditorScreen.kt:2234`) called `onExtractAudio(false)` (audio extraction!) instead of NLE Extract (remove clip & close gap).
   - **`"Close Gaps"`** only packed audio clips, ignoring video gaps.
   - **`NexoraNleOps.rollWindow()` & `NexoraV9TimelineEngine.rollEdit()`** could fail to clamp both clips symmetrically, risking total sequence duration drift.
   - **No drag-based Roll/Slip/Slide handles:** only fixed `±0.3s` / `±0.5s` buttons hidden inside a sub-panel.
   - **`NexoraV9TimelineEngine` Undo/Redo snapshots** omitted `tracks`, `detailedMarkers`, `inPointMs`, and `outPointMs`.
   - **`msToFrame` / `frameToMs`** used integer truncation instead of exact rounding.
   - **No In/Out loop range UI, no multi-select/group bar, no expandable timeline height, no explicit gap blocks.**
