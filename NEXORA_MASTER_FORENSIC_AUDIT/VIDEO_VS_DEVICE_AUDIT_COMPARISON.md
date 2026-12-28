# 13 — Video Audit vs. Device & Source Cross-Check

Cross-checking all **10** earlier video-recording observations against **real `v10.0.25-production` source code and live Vivo T2 Pro 5G (`V2321`) ADB evidence**:

| # | Earlier Video Observation | Confirmed Verdict | Exact Root Cause & Evidence |
|---:|---|---|---|
| 1 | Camera shortcut showed `"No camera app found on this device"` | **CONFIRMED `FAIL` (`P1`)** | `com.android.camera.VideoCamera` **IS installed & resolved** by ADB. `CAMERA` permission is declared (`AndroidManifest.xml:5`) but **`granted=false`** on device. `NexoraV9HomeHub.kt:271` launches `ACTION_VIDEO_CAPTURE` without requesting permission → `SecurityException` swallowed in `catch (_: Exception)` → false toast! |
| 2 | Preview changed between portrait & landscape | **CONFIRMED `PARTIAL`/`P1` (`REN-01`)** | `NexoraEditorScreen.kt:2367–2375` sets preview `aspectRatio` from per-clip `cropRatio` (or `aspect.ratio`), switching dynamically when scrubbing clips of different orientations. |
| 3 | Startup showed ~6s black screen | **NOT REPRODUCED on `v10.0.25` (PASS today)** | Live cold start measured **`572 ms`** (`Hot: 122 ms`). Earlier ~6s delay occurred on online session restore (`MainActivity.java:360` `refreshAccessToken()` + `syncProfileAndEntitlements()`) or older `v1000` build. |
| 4 | AI Chat displayed raw Markdown | **CONFIRMED `FAIL` (`P2`)** | `MainActivity.java:2739` calls `bodyTv.setText(m.content)` directly — zero Markdown parser (`Markwon` / `Html.fromHtml`) exists in the project. |
| 5 | Catalog mismatch: 150 advertised, Effects showed 8 | **CONFIRMED `PARTIAL` (`P2`)** | Pro Catalog **genuinely has `150` unique FX + `150` Anim + `150` Tr (`450`, `0` dups)**, BUT timeline `EFFECT_PICKER` (`NexoraTracksAndSheetsStep3.kt:674`) iterates over legacy 10-item `EffectPreset` enum (~8 visible without scrolling!). |
| 6 | Optical flow interpolation displayed as pending | **CONFIRMED `FAIL` (`P2`)** | `NexoraCapCutParityBatchE.kt:249` still prints `"Optical flow interpolation pending"` with a live `Switch` that silently boosts bitrate `1.1x` (`NexoraEditorExportEngine.kt:400`). Inconsistent with `"Bitrate+"` label in `NexoraCapCutAdjustSheet.kt:245`. |
| 7 | `Your Files` showed `0` despite `Continue Editing` projects | **CONFIRMED `FAIL` (`P2`)** | `MainActivity.java:3184` (`Your Files`) reads legacy `MediaLibraryManager` (`imports/exports/`), completely disconnected from V9 `nexora_v9_projects/proj_*.json` and `nexora_recent_drafts` `SharedPreferences`! |
| 8 | Navigation labels inconsistent | **IMPROVED in `v10.0.25` (`PARTIAL`)** | V9 Hub unified to **`Home / Create / Projects / AI Lab / Me`** in `TASK-0015`; legacy `MainActivity` still uses **`Home / Studios / AI / Library / Profile`**. |
| 9 | Brief blank screens during navigation | **PARTIAL (`P3`)** | Imperative `MainActivity` clears & rebuilds the whole `LinearLayout` on every tab switch; Compose V9 Hub swaps content inside `Box`. |
| 10 | Generic gradient catalog thumbnails | **CONFIRMED `PARTIAL` (`P3`)** | `NexoraPresetPreviewThumbnail.kt` uses synthetic Compose `Canvas` gradients/circles/paths driven by real math (`ColorMatrix`/motion/transition eval), NOT real video-frame previews. |

## High-Level CapCut / VN Workflow Parity Gap

- **Strengths vs. baseline:** 450 unique math-driven presets, real GLES 2.0 3D `.cube` LUT shader, dual-sequence A/B cross-dissolve, A–Z read-only diagnostics + `.bak` recovery, Project Passport, offline-first editing, zero ads/paywall.
- **Biggest gaps vs. CapCut/VN:** Ununified camera/runtime permissions, dual navigation shells (legacy Views vs Compose), 10-item legacy `EFFECT_PICKER` masking 150 FX, no draggable Bezier curve graph UI, no multi-select, no Roll/Slip/Slide, no ASS timeline subtitles, no real video-frame preset thumbnails, no offline Whisper STT (`libwhisper.so` absent).
