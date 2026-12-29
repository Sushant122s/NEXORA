# TASK-0016 — Timeline Feature Matrix

Status legend: **Active & Connected** (canonical UI + engine + persistence + export), **Engine + Unit Tested**, **Source-Only / Partial**, **Blocked**, **Still Missing**.

| Feature | Pre-TASK-0016 | TASK-0016 State | Source / Evidence |
|---|---|---|---|
| Canonical Timeline Engine (`NexoraV9TimelineEngine`) | Disconnected (diagnostic-only) | **Active & Connected** via `NexoraCanonicalTimelineBridge` | `v9/timeline/NexoraCanonicalTimelineBridge.kt` |
| Inline Old Timeline (`NexoraTimelineSection`) | Active in `NexoraEditorScreen.kt` | **Retired & Deleted** (349 lines removed) | Replaced by `NexoraProTimelineWorkspace` |
| Roll Edit (symmetric duration-preserving) | Hidden fixed `±0.3s`, asymmetric bug | **Active & Connected** (drag cut seams in `Roll` mode + fixed clamp) | `NexoraV9TimelineEngine.rollEdit`, `NexoraTask0016TimelineTest` |
| Slip Edit (source-window shift) | Hidden fixed `±0.5s` | **Active & Connected** (drag clip body in `Slip` mode) | `NexoraCanonicalTimelineBridge.slipClip` |
| Slide Edit (neighbor-adjusting move) | Engine-only | **Active & Connected** (drag clip body in `Slide` mode) | `NexoraCanonicalTimelineBridge.slideClip` |
| Lift (gap-preserving) | Fake (`disabled=true, muted=true`) | **Active & Connected** (explicit `isGap` slot + black silent export) | `NexoraCanonicalTimelineBridge.liftClip`, `liftRange`, `NexoraEditorExportEngine` |
| Extract (remove + close gap + sync audio) | Hijacked by Audio Extract! | **Active & Connected** (true NLE Extract; audio extract stays in toolbar) | `NexoraCanonicalTimelineBridge.extractClip` |
| Close Gaps (video + audio) | Audio-only | **Active & Connected** (both video gaps and audio gaps) | `closeAllVideoGaps`, `closeAllAudioGaps` |
| Insert Gap (`+Gap 1s`) | Not wired | **Active & Connected** (explicit hatched/dark gap block) | `insertGapAfter` |
| Multi-Selection (long-press / `Multi` toggle) | Not wired | **Active & Connected** (`Group`, `Dup Sel`, `Del Sel`, lock-safe) | `NexoraProTimelineWorkspace.kt` |
| Grouping / Ungrouping | Engine-only | **Active & Connected** (`groupId` persisted in Schema v3) | `NexoraProjectPersistence.kt` |
| Clip Reorder (`◀ Ord` / `Ord ▶`) | Engine-only | **Active & Connected** | `NexoraCanonicalTimelineBridge.moveClipOrder` |
| In/Out Range & Loop Playback | Engine-only | **Active & Connected** (`[I`, `O]`, `Loop`, `Clr I/O`, ruler band) | `NexoraEditorScreen.kt` + `NexoraProTimelineWorkspace.kt` |
| Edit-Point Nav (`\|◀` / `▶\|`) & `Fit` & `Expand ▴` | Missing | **Active & Connected** (`212dp` ↔ `340dp`) | `NexoraProTimelineWorkspace.kt` |
| Exact FPS Timebase (`24/25/30/50/60`) | Truncating integer math | **Active & Connected** (`roundToLong`, zero drift) | `NexoraV9TimelineEngine.msToFrame`/`frameToMs` |
| Full Snapshot Undo/Redo (tracks/markers/I-O) | Clips & basic track states only | **Engine + Unit Tested** | `V9TimelineSnapshot` |
| Real PCM Audio Waveforms | Working (`NexoraAudioTrackEngine`) | **Preserved & Active** (no fake waveforms) | `NexoraAudioSheets.kt` |
| Schema v3 Persistence (backward compatible) | Schema v2 (no `isGap`/`groupId`/`locked`) | **Implemented & Source-Verified** (reads v1/v2/v3) | `NexoraProjectPersistence.kt` |
| Dynamic Multi-Video / Nested Sequences | Engine `V9TimelineTrack` exists | **Partial / Still Missing in UI** (single sequential primary + PIP overlays) | Documented honestly |
| Physical Device QA of v10.0.27 | Not Run | **NOT RUN** (pending CI release APK install) | See `TASK_0016_DEVICE_QA_AND_LIMITATIONS.md` |
| Offline Whisper / AI Tracking / Optical Flow | Not bundled | **Blocked / Not Implemented** (unchanged, honest disclosures) | `NexoraCapabilityRegistry.kt` |
