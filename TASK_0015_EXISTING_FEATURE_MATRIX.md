# TASK-0015 — Existing Feature & CapCut/VN Parity Matrix

**Date:** 2026-12-28  
**Rating Legend:**
- **COMPLETE:** Verified implementation and JVM tests (real-device QA still noted separately).
- **PARTIAL:** Working implementation exists with known scope/parity limits.
- **UI ONLY:** Control/dialog exists without real end-to-end backend execution.
- **MISSING:** Not implemented.
- **BLOCKED:** External dependency, native binary, or hardware/auth blocker.

---

## Timeline & Core Editing

| Feature | Status | Evidence / File Path | Notes |
|---|---|---|---|
| Multi-track timeline (video/audio/text/FX/PIP) | **COMPLETE** | `NexoraEditorScreen.kt`, `NexoraV9TimelineEngine.kt` | Full state + persistence + undo/redo; device QA pending |
| Trimming, splitting & frame-step | **COMPLETE** | `NexoraFrameTimebase.kt`, `NexoraEditorScreen.kt` | Frame-accurate `stepFrameMs` tested (`NexoraTask0009Milestone3Test`) |
| Ripple delete, duplicate, copy/paste, magnetic snap | **COMPLETE** | `NexoraEditorScreen.kt` | Persisted & undoable |
| Track lock / mute / solo / visibility | **COMPLETE** | `NexoraEditorScreen.kt`, `NexoraTracksAndSheetsStep3.kt` | Main + audio + PIP tracks |
| Speed control & curve presets | **PARTIAL** | `NexoraV9SpeedCurveEngine.kt`, `NexoraEditorScreen.kt` | Preset curves wired; optical flow explicitly not implemented |
| Reverse video playback | **PARTIAL** | `NexoraReverseClipProcessor.kt` | Export-only FFmpeg pass via `libacf_ffmpeg.so` (no real-time reversed preview) |
| Freeze frame clip | **COMPLETE** | `NexoraMediaSourceRouter.kt`, `NexoraEditorScreen.kt` | Routed safely via Image renderer & `ImageAssetLoader` |
| Transitions (150 catalog + A/B cross-dissolve) | **COMPLETE** | `NexoraABCrossDissolvePlanner.kt`, `NexoraTransitionShaderEffect.kt` | Dual-sequence A/B cross-dissolve + GLES shader (`TASK-0011..0014` tests pass); PIP+A/B falls back to sequential |
| Keyframe animation (Bezier graph) | **PARTIAL** | `NexoraV9KeyframeEngine.kt`, `NexoraAnimationEngine.kt` | 4 easing modes + 150 catalog IDs; full draggable Bezier curve graph editor missing in V9 Compose |
| Roll / Slip / Slide / Lift / Extract | **MISSING** | `NexoraEditorScreen.kt` | Backlog item |
| Nested / compound clips | **MISSING** | — | Backlog item |

## Visual Tools

| Feature | Status | Evidence / File Path | Notes |
|---|---|---|---|
| Filters & 150 FX catalog | **PARTIAL** | `NexoraV9FxExtended150.kt`, `NexoraLiveFxColorMatrix.kt` | All 150 IDs wired + real thumbnails; some FX (`filmGrain`, `pixelate`, `comicMode`, `kaleidoscope`) export/fallback partial on API 24–30 |
| 3D `.cube` LUT import & export | **COMPLETE** | `NexoraCubeLutAtlasBuilder.kt`, `NexoraCubeLutGlEffect.kt` | GLES 2.0 trilinear strip-atlas shader (`NexoraTask0010LutShaderTest` pass) |
| Color correction (exposure/contrast/sat/temp/etc.) | **COMPLETE** | `NexoraCapCutAdjustSheet.kt`, `NexoraV9ColorGradingEngine.kt` | Live preview + Media3 export |
| Masking & Chroma key | **PARTIAL** | `NexoraV9MaskingEngine.kt`, `NexoraV9ChromaKeyEngine.kt` | Engine classes present; full live preview parity varies by API level |
| Crop, rotate, flip, zoom, aspect ratio | **COMPLETE** | `NexoraEditorScreen.kt`, `NexoraV9TransformMotionEngine.kt` | Vertical/square/landscape ratios supported |
| Multi-video PIP & multi-image overlays | **COMPLETE** | `NexoraV9ExportEngine.kt`, `NexoraTracksAndSheetsStep3.kt` | Per-PIP opacity/mute/volume/rotation/trim-in (`TASK-0005/0006`) |
| Stickers & freehand draw | **PARTIAL** | `NexoraV9CanvasAndStickerEngine.kt`, `NexoraEditorScreen.kt` | Basic Compose stickers/strokes wired |

## Audio, Captions & Export

| Feature | Status | Evidence / File Path | Notes |
|---|---|---|---|
| Multi-track audio, volume, fade, trim | **COMPLETE** | `NexoraAudioTrackEngine.kt`, `NexoraAudioSheets.kt` | Persisted & exported |
| Waveform display & silence detection markers | **COMPLETE** | `NexoraV9WaveformExtractor.kt`, `NexoraAudioSilenceHelper.kt` | Undoable markers (`NexoraTask0009Milestone2Test`) |
| Voice-over / TTS / Audio extraction | **COMPLETE** | `NexoraEditorScreen.kt`, `NexoraV9RealMediaTools.kt` | Real M4A extraction to Downloads |
| Audio EQ presets & ducking | **PARTIAL** | `NexoraV9EqPresets.kt`, `NexoraV9AudioStudioEngine.kt` | EQ presets wired; live ducking parity partial |
| Manual SRT captions & styling | **COMPLETE** | `NexoraSrtHelper.kt`, `NexoraV9ProTextEngine.kt` | Export & timing supported |
| ASS subtitle timeline support | **MISSING** | `NexoraSrtHelper.kt` | SRT only on timeline |
| Offline Whisper auto-captions | **BLOCKED** | `NexoraWhisperEngine.kt` | `libwhisper.so` & `ggml-*.bin` not bundled; returns honest `Result.failure` |
| Export (resolution/FPS/bitrate/HEVC/cancel/preflight) | **COMPLETE** | `NexoraV9ExportEngine.kt`, `NexoraExportPreflight.kt` | Cancel temp cleanup + trailing-gap fix (`TASK-0014`); physical MP4 QA pending |
| Preview–Export Truth / Preflight check | **PARTIAL** | `NexoraExportPreflight.kt`, `NexoraCapabilityRegistry.kt` | Preflight + honest registry exist; unified per-project Truth report UI enhanced in `TASK-0015` |

## App Shell, Auth, Projects, AI & Updates

| Feature | Status | Evidence / File Path | Notes |
|---|---|---|---|
| Global 5-tab shell (Home / Create / Projects / AI Lab / Me) | **PARTIAL** | `MainActivity.java`, `NexoraV9HomeHub.kt` | Split across legacy View shell & V9 Compose shell — unified in `TASK-0015` |
| Auth (Sign In / Sign Up / OTP Reset / Offline) | **COMPLETE** | `AuthRepository.java`, `SessionManager.java`, `MainActivity.java` | Works with Supabase Auth + offline creator bypass |
| Canonical Profile & Settings | **PARTIAL** | `MainActivity.java` (`renderProfileScreen`) vs `NexoraV9HomeHub.kt` (`ME`) | Duplicated & disconnected prefs — unified in `TASK-0015` |
| Global OTA Update System | **PARTIAL** | `NexoraUpdateManager.kt`, `NexoraUpdateSection.kt` | Secure HTTPS + SHA-256 + cert match + `FileProvider`, but **only reachable inside V9 HomeHub** — made global in `TASK-0015` |
| Project Manager (rename/duplicate/sort/filter/missing media) | **PARTIAL** | `NexoraProjectManagerTools.kt` vs `NexoraV9HomeHub.kt` | `NexoraProjectDraftManager` exists but not wired to HomeHub `PROJECTS` tab — wired in `TASK-0015` |
| AI Lab — Gemini BYOK Editor Chat (approval-gated) | **COMPLETE** | `NexoraGeminiEditorChat.kt`, `NexoraGeminiActionValidator.kt` | Encrypted Android Keystore key; requires Approve/Reject |
| AI Lab — Quick `ai_gen` HomeHub card | **UI ONLY** | `NexoraV9HomeHub.kt:1079` | Currently only shows `"Prompt ready for AI Studio: ..."` toast — fixed in `TASK-0015` |
| AI Video Generation / Object Tracking / Optical Flow | **MISSING** | `NexoraCapabilityRegistry.kt` | Honestly marked `NOT_IMPLEMENTED` |
| A–Z Smart Bug Detector & Forensics | **COMPLETE** | `v9/diagnostics/*` | 21 read-only checks, SHA-256 backup restore (`NexoraSmartBugDetectorTest`, `NexoraTask0008ForensicsTest`) |
