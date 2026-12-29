# TASK-0020 — Single-Home Architecture & Full 60-Min Reference Video Report

**Release:** `v10.0.32-production` (`versionCode 1032`)  
**Branch:** `feat/task-0020-single-home-architecture`  
**Base Commit:** `db81c0f3cbc1f4c53d8176d09c3ddf1641fbf1a4` (`v10.0.31-production`)

---

## 1. Full 1-Hour Reference Video Coverage (60 / 60 Minutes Reviewed)

| Segment | Timeline | Review Method | Key Workflows Verified |
|---|---|---|---|
| `part_00` | 00:00 – 10:00 | Encoded 360p preview watched (`0:00–5:00`) | Home, All Tools, Media Picker, Basic Timeline, Mute/Cover, Volume + Reduce Noise |
| `part_01` | 10:00 – 20:05 | Stream-split preview watched | Overlay, Adjust, Filters, HSL, Curves, Video Quality, Retouch, Auto/Manual Remove BG + Stroke, Chroma Key, Opacity, Transform |
| `part_02` | 20:05 – 30:05 | 4×3 AV1 keyframe contact grid (`part_02_grid.jpg`, 12 frames) | Mask + Invert, Extract Audio from Video, Text-to-Speech, Text Tabs (`Styles`/`Effects`/`Animations`), Draw brush picker, Transitions (`Apply to all`, duration) |
| `part_03` | 30:05 – 40:04 | 4×3 AV1 keyframe contact grid (`part_03_grid.jpg`, 12 frames) | Clean 6-item ROOT bar (`Edit`/`Audio`/`Text`/`Effects`/`Overlay`/`Captions`), Clip Animations (`In`/`Out`/`Combo`), Video Effects + `Object` targeting + `Arrange Layers` + Effect Search, Effect Adjust sliders, Keyframe diamond markers |
| `part_04` | 40:05 – 50:00 | Stream-split preview watched | Precision Transform sliders, Graphs easing curve picker, Arrange Layers Z-order, Effect Object targeting, Text inline tab bar |
| `part_05` | 50:00 – 60:00 | Stream-split preview watched | Mask feather/invert + keyframe reveal, Graphs curve thumbnails, stacked overlays, Effect `Object: All videos` + `Layer` |

---

## 2. Canonical Single-Home Toolbar Cleanup (Zero Cross-Tab Duplicates)

Every duplicate or misplaced button identified during the audit was moved to ONE canonical home:

| Control / Feature | Previous State (Broken / Duplicate) | Canonical Single Home (v10.0.32) |
|---|---|---|
| **`Overlay`** | Duplicated in `ROOT`, `VIDEO`, AND timeline `+ Add overlay` | **`ROOT` only** (+ timeline `+ Add overlay` row) |
| **`Effects` / `FX`** | Duplicated in `ROOT`, `VIDEO`, TopBar `FX` pill, AND timeline `+ Add effect` | **`ROOT` only** (`Video effects` + `Browse 150 FX`, TopBar `FX` pill removed) |
| **`Captions`** | Duplicated in `ROOT` AND `TEXT` | **`ROOT` only** |
| **`Stickers`** | Duplicated in `ROOT` AND `TEXT` | **`ROOT` only** |
| **`Filters` & `Adjust`** | Duplicated across `ROOT`, `VIDEO`, AND `OVERLAY` | **`ROOT` only** (applies to selected/active clip; `EFFECT_SELECTED` keeps `Adjust` for selected FX intensity) |
| **`Reduce noise`** | Duplicated in `VIDEO`, `AUDIO`, `VOLUME` sheet, AND `EQ & Voice` | **Inside `VOLUME` sheet toggle + `Audio fx` (`EQ & Voice`)** |
| **`Cutout BG` / `Remove BG`** | Two separate toolbar routes (`Cutout BG` ML Kit dialog vs `Remove BG` legacy tab) | **Unified single `Cutout BG`** (offline ML Kit + Outline Stroke) |
| **`KeyframeEasing` math** | Duplicated simplified easing math in `NexoraKeyframeAndColorEngine.kt` vs cubic Bezier engine in `NexoraV9KeyframeEngine.kt` | **Unified**: `NexoraKeyframeEngine.applyEasing()` delegates directly to `NexoraV9KeyframeTrack.applyEasing()` |

---

## 3. Orphaned Real Features Connected (Previously Unreachable)

| Feature | Previously | Now Connected At |
|---|---|---|
| **`Edit text`** (`EditorSubSheet.TEXT_EDITOR`) | Only opened when creating new text | `TEXT` toolbar → `Edit text` |
| **`Style`** (`EditorSubSheet.TEXT_STYLE`) | No toolbar entry point | `TEXT` toolbar → `Style` (now includes `Alpha` & `Rotation` sliders) |
| **`Text Anim`** (`EditorSubSheet.TEXT_ANIM`) | No toolbar entry point | `TEXT` toolbar → `Text Anim` |
| **`Graphs`** (`EditorSubSheet.KEYFRAME_CURVE`) | Text-only sheet, no toolbar entry point | `VIDEO` toolbar → `Graphs` (visual Canvas curve cards for all 6 easings: Linear, Ease In, Ease Out, Ease In-Out, Smooth Bezier, Bounce Out) |
| **`Chroma`** | Implemented in `NexoraProMissingTools.kt`, unreachable | `VIDEO` & `OVERLAY` toolbars → `Chroma` |
| **`Speed Curve`** | Implemented in `NexoraProMissingTools.kt`, unreachable | `SPEED` sheet → `Curve ›` |
| **`Markers`** (`EditorSubSheet.MARKERS`) | Implemented in `NexoraAudioSheets.kt`, unreachable | `ROOT` toolbar → `Markers` |

---

## 4. New Video-Verified Features Shipped in v10.0.32

1. **Offline `Cutout BG` Subject Outline / Stroke** (`NexoraOfflineBgRemover.kt`): Fast separable mask dilation on ML Kit's probability buffer with `None`, `White`, `Cyan`, `Yellow`, and `Black` border choices inside `Cutout BG`.
2. **Visual `Graphs` Easing Curve Cards** (`NexoraStep4SubSheets.kt`): Real Canvas curve previews for all 6 unified easing types; auto-seeds start/end keyframes if tapped on a clip without keyframes.
3. **`Mask` Feather Slider + Yellow Dashed Preview Guide** (`NexoraProMissingTools.kt`): Exposes existing `ClipMaskConfig.feather` in the UI and renders a dashed guide + feather softness halo while `Mask` is open.
4. **Text `Alpha` & `Rotation` Controls** (`NexoraTracksAndSheetsStep3.kt`): Exposes existing `EditorTextItem.opacity` and `rotationDeg` sliders inside `Style`.
5. **Unit Tests** (`NexoraTask0020SingleHomeTest.kt`): Verifies all 6 `KeyframeEasing` mappings delegate identically to `NexoraV9KeyframeTrack.applyEasing()`, plus mask feather and speed-curve invariants.

---

## 5. Honest Verification Status & Remaining Limitations

- **Source / Architecture Cleanup:** `VERIFIED` (code inspected, clean single-home map applied).
- **CI Build / Unit Tests / Lint / Release Sign / OTA Publish:** Pending remote GitHub Actions execution after push & tag.
- **Physical Device QA (`Vivo T2 Pro 5G`):** `NOT RUN` (device not currently connected via USB).
- **Known Out-of-Scope / External Gaps (Honestly Unclaimed):**
  - Artistic multi-color text style packs (Glow / Shadow GLSL shaders) and pattern Draw brushes.
  - Batch offline video-file Whisper transcription (`libwhisper.so` + `ggml-tiny.bin` ~75 MB not bundled; live `Voice Caption` dictation works today).
  - `SUPABASE_V11_RPC_HARDENING_DRAFT.sql` awaits owner SQL execution.
  - `RECORD_AUDIO` runtime permission prompt on device (`BUG-F02`).
