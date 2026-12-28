# 03 — Complete Timeline Forensic Audit

**Primary Files Audited:** `NexoraEditorScreen.kt` (`3,132` lines), `NexoraV9TimelineEngine.kt` (`961` lines), `NexoraFrameTimebase.kt` (`32` lines), `NexoraABCrossDissolvePlanner.kt` (`119` lines), `NexoraTracksAndSheetsStep3.kt` (`828` lines)

## A. Structure & Timebase

| Element | Implementation | Status | Notes |
|---|---|---|---|
| Main video track | `clips: List<EditorClip>` in `NexoraEditorScreen.kt` | **PASS (Source/JVM)** | Supports video + image + freeze-frame clips |
| Secondary video / PIP | `overlayItems: List<EditorOverlayItem>` | **PASS (Source/JVM)** | Per-PIP scale, opacity, rotation, mute, volume, trim-in |
| Audio tracks | `audioClips: List<EditorAudioClip>` | **PASS (Source/JVM)** | Multi-track audio with fade, speed, volume, mute, loop |
| Text / Stickers / Draw | `textItems`, `stickerItems`, `drawStrokes` | **PASS (Source/JVM)** | Persisted separately via `NexoraExtrasPersistence` |
| Effects track | `effectItems: List<EditorEffectItem>` | **PARTIAL** | Uses legacy 10-item `EffectPreset` enum; separate from per-clip 150 `proFxId` |
| Transition boundaries | `NexoraABCrossDissolvePlanner.buildSchedule` | **PASS (Source/JVM)** | Symmetric A/B overlap with short-clip clamping (`>=200ms`, `maxSafe = min(prev/2, cur/2)`) |
| Frame timebase | `NexoraFrameTimebase.kt` | **PASS (JVM)** | `1000.0 / fps.coerceIn(1, 120)` + `stepFrameMs` clamped `[0, total]` |
| Aspect / crop ratio | `PreviewAspect` (`ORIGINAL`, `9:16`, `16:9`, `1:1`, `4:5`) + `clipProExtrasMap[id]?.cropRatio` | **PARTIAL** | Per-clip `cropRatio` overrides global `aspect.ratio` (`L2367–2373`), causing preview aspect jumps between portrait/landscape clips! |

## B. Clip Operations

| Operation | Implementation | Automated Test | Physical Phone QA | Status |
|---|---|---|---|---|
| Add / import clip | SAF `OpenDocument` + `NexoraMediaSourceRouter` | Yes (`NexoraTask0006ImageRoutingTest`) | NOT TESTED | **PASS (JVM)** |
| Split at playhead | `splitVideoClip()` (`L842`), `splitSelectedAudio()` (`L934`) | Yes (`NexoraEditorEngineUnitTest`) | NOT TESTED | **PASS (JVM)** |
| Freeze frame | `freezeCurrentFrame()` (`L875`) | Yes (`NexoraTask0006ImageRoutingTest`) | NOT TESTED | **PASS (JVM)** |
| Trim / Move / Reorder / Delete / Ripple / Duplicate / Copy-Paste | Inline state transforms in `NexoraEditorScreen.kt` | Yes (core engine tests) | NOT TESTED | **PASS (JVM)** |
| Undo / Redo | Snapshot stack via `pushUndo()` | Yes | NOT TESTED | **PASS (JVM)** |
| Track lock / mute / solo / hide | `audioTrackLocked`, `mainTrackMuted`, `audioTrackMuted`, `audioTrackSolo`, `hideVideoTrack` | Partial | NOT TESTED | **PARTIAL** |
| Multi-select | Not implemented | None | — | **NOT IMPLEMENTED** |
| Roll / Slip / Slide / Lift / Extract | Not implemented | None | — | **NOT IMPLEMENTED** |
| Magnetic snap | `magneticSnap` + `magneticLinked` toggles | Partial | NOT TESTED | **PARTIAL** |

## C. Keyframes, Animation & Gestures

- **Keyframes (`NexoraKeyframeEngine`):** Supports `scale`, `offsetX`, `offsetY`, `rotationDeg`, `opacity` with `4` easing modes; persisted via `NexoraProjectPersistence.kt:109–120`. **Gap:** No volume/effect-parameter keyframes, no draggable Bezier curve graph editor in V9 Compose.
- **Transform Gestures (`L2390–2425`):** `detectTransformGestures` supports pan/zoom/rotation snapping (`±180°`, `±90°`, `0°` within `2.5°`), updates keyframes automatically if `c.keyframes.isNotEmpty()`.
- **Physical Touch / Scroll Conflict Testing:** **NOT TESTED** (requires manual touch interaction inside an active project on Vivo T2 Pro 5G).

**Key Defect Found (`P1`):** `NexoraEditorScreen.kt:2367–2375` switches preview `aspectRatio` dynamically per `activeClip`'s `cropRatio` (or `aspect.ratio`), which explains why preview appeared to jump between portrait and landscape when scrubbing across mixed-orientation clips.

**Confidence:** High (source + JVM tests); Physical touch QA pending.
