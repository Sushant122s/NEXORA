# RPT-0006: Professional Compositing, Transitions & `v10.0.17-production` OTA Release

- **Report ID:** `RPT-0006`
- **Linked Task ID:** `TASK-0005` (PR #5 — **MERGED** at `a11a1fa`)
- **Executed By:** Antigravity
- **Date:** `2026-12-26`
- **Final Status:** `COMPLETED` *(Verified incremental milestone — see Section 6 for remaining CapCut Pro roadmap items)*
- **Branch:** `main`
- **Implementation Commit:** `211de22` (`feat(compositing): multi-video PIP layers, exported clip transitions, reverse cancellation/hash cache, and two-pass bitmap downsampling`)
- **Release Bump Commit / Tag:** `20bbce5` / `v10.0.17-production` (`versionCode 1017`)
- **Implementation CI Run:** https://github.com/Sushant122s/NEXORA/actions/runs/51943372230 (`success`, `2m41s`)
- **Release CI Run:** https://github.com/Sushant122s/NEXORA/actions/runs/51943731337 (`success`, all 3 jobs in `5m58s`)
- **Published OTA Release:** https://github.com/Sushant122s/NEXORA-Releases/releases/tag/v10.0.17-production

---

## 1. Initial Audit Findings
1. **Single Video PIP Limitation (`NexoraV9ExportEngine.kt:842-960`):** Only one `overlayVideoUri` could be added as `sequences[1]`, and `VideoCompositorSettings.getOverlaySettings` hardcoded `if (inputId == 1)` with no layer ordering, no rotation, and no per-layer volume processor.
2. **Unexported Clip Transitions (`NexoraEditorExportEngine.kt`):** `EditorClip.outTransition` (`BLACK_FADE`, `WHITE_FLASH`, `ZOOM_IN`, `SLIDE_LEFT`, `SHAKE`, `GLITCH`) was never passed into `NexoraV9ExportEngine`.
3. **Full-Resolution Bitmap OOM Risk (`NexoraTracksAndSheetsStep3.kt:54`):** `loadOverlayBitmap` decoded entire source images (e.g., 48MP photos) into RAM via `BitmapFactory.decodeStream(stream)` before scaling down to `720px`.
4. **Reverse Cancellation & Stale Cache (`NexoraReverseClipProcessor.kt` & `NexoraEditorExportEngine.kt:202`):** `reverseClipToCache` supported `isCancelled`, but `NexoraEditorExportEngine` never wired coroutine `Job.isActive` to it. Also cache filenames excluded a hash of `sourceUri`, risking stale reversed output after media relink/replace.

---

## 2. Implemented Features & Fixes (`211de22`)

### 2.1 Multi-Video PIP Compositing (`NexoraV9ExportEngine.kt`, `NexoraEditorExportEngine.kt`)
- Added `V9VideoOverlaySpec(uri, startMs, endMs, trimStartMs, trimEndMs, xNorm, yNorm, scale, rotationDeg, opacity, muted, volume, layerOrder)` + `sortVideoOverlays(...)` + optional `extraVideoOverlays: List<V9VideoOverlaySpec>` parameter on `exportAsync`.
- Loops over **all** video overlays sorted by `layerOrder` ascending, creating an independent `EditedMediaItemSequence` per layer with per-layer trimming, rotation (`ScaleAndRotateTransformation`), mute, and volume (`FadeVolumeAudioProcessor`).
- Dynamic `pipInputMap: Map<Int, V9VideoOverlaySpec>` inside `VideoCompositorSettings.getOverlaySettings(inputId, presentationTimeUs)` drives exact per-layer timing (`isOverlayVisibleAt`), position, scale, and opacity across `inputId = 1..N`.
- Updated `NexoraEditorExportEngine.kt` to pass all video overlays (`overlayItems.filter { !it.isImage }.sortedBy { it.rowIndex }`) and all image overlays (`sortedBy { it.rowIndex }`) simultaneously.

### 2.2 Shared Exported Transitions Engine (`NexoraTransitionMath.kt`, `NexoraV9ExportEngine.kt`, `NexoraEditorExportEngine.kt`)
- Added pure-JVM `NexoraTransitionMath` with `calculateTransitionProgress(...)` (clamped safely to `<= clipDuration / 2`) and `evaluateOutTransition(type, progress)` returning `V9TransitionFrame(scale, txNorm, tyNorm, rotDeg, blackAlpha, whiteAlpha)` for `BLACK_FADE`, `WHITE_FLASH`, `ZOOM_IN`, `SLIDE_LEFT`, `SHAKE`, `GLITCH`, and `NONE`.
- Added `outTransitionType` + `outTransitionDurationMs` to `V9ClipExportOverrides`.
- Applied transition transforms inside each clip's `MatrixTransformation` AND rendered real timed `BitmapOverlay` fade/flash passes for `BLACK_FADE`, `WHITE_FLASH`, and `GLITCH` in Media3 export.

### 2.3 Reverse Cancellation & Collision-Free Cache (`NexoraReverseClipProcessor.kt`, `NexoraEditorExportEngine.kt`)
- Added SHA-256 URI hash into `reverseCacheKey(clipId, sourceUri, trimStartMs, trimEndMs)` (`rev_<id>_<hash12>_<start>_<end>.mp4`) — eliminates stale reversed cache collisions after media relink/replace.
- Wired `isCancelled = { activeJob?.isActive == false }` straight from `coroutineContext[Job]` in `NexoraEditorExportEngine.kt` into `reverseClipToCache(...)` so cancelling an export immediately terminates `libacf_ffmpeg.so` via `destroyForcibly()` and deletes partial files.

### 2.4 Two-Pass Bitmap Downsampling (`NexoraTracksAndSheetsStep3.kt`)
- Added pure-JVM `calculateOverlayInSampleSize(rawWidth, rawHeight, maxSide)`.
- Rewrote `loadOverlayBitmap(context, uri, isImage, maxSide = 720)` with **Pass 1 (`inJustDecodeBounds = true`)** + **Pass 2 (power-of-two `inSampleSize` decode)** + safe `if (scaled !== decoded && !decoded.isRecycled) decoded.recycle()`, eliminating full-res OOM spikes on 48MP/4K overlays.

---

## 3. Architecture & Exact Files Changed
| Action | Path | Notes |
|---|---|---|
| `ADDED` | `app/src/main/java/com/acf/standalone/v9/engine/NexoraTransitionMath.kt` | Shared pure-JVM transition progress & frame evaluator |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/engine/NexoraReverseClipProcessor.kt` | Added SHA-256 URI hash `reverseCacheKey` |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/engine/NexoraV9ExportEngine.kt` | `V9VideoOverlaySpec`, `sortVideoOverlays`, dynamic multi-video `VideoCompositorSettings`, exported clip transitions |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/ui/NexoraEditorExportEngine.kt` | All video/image overlays sorted by `rowIndex`, transition overrides, coroutine `Job` reverse cancellation wiring |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/ui/NexoraTracksAndSheetsStep3.kt` | `calculateOverlayInSampleSize` + two-pass `loadOverlayBitmap` |
| `ADDED` | `app/src/test/java/com/acf/standalone/v9/engine/NexoraTask0005CompositingTest.kt` | 4 tests: transition progress/clamping, all 6 transition types, reverse cache key relink safety, video overlay sorting |
| `ADDED` | `app/src/test/java/com/acf/standalone/v9/ui/NexoraOverlayDownsampleTest.kt` | 1 test: 48MP/4K/small/invalid `inSampleSize` math |
| `MODIFIED` | `app/build.gradle` (`20bbce5`) | Bumped `versionCode 1016 -> 1017`, `versionName '10.0.16-production' -> '10.0.17-production'` |

- **New Dependencies Added:** **NONE**.
- **APK Size Impact:** `85,276,302` bytes (`v10.0.16`) → **`85,281,722` bytes (`v10.0.17`)** (**+5,420 bytes** / ~5.3 KB, well under the 500 MB budget).

---

## 4. Test, CI & OTA Verification Evidence

| Check | Run / Job | Result | URL / Evidence |
|---|---|---|---|
| Static bracket/brace balance (7 files) | Local Python | `PASS` | All 7 files `OK` |
| Implementation CI (`211de22` on `main`) | `51943372230` (`2m41s`) | `success` | https://github.com/Sushant122s/NEXORA/actions/runs/51943372230 |
| Tag `v10.0.17-production` — `Debug Build & Unit Tests` | `160599903097` | `success` | https://github.com/Sushant122s/NEXORA/actions/runs/51943731337/job/160599903097 |
| Tag `v10.0.17-production` — `Signed Release APK & AAB` | `160600277530` | `success` | https://github.com/Sushant122s/NEXORA/actions/runs/51943731337/job/160600277530 |
| Tag `v10.0.17-production` — `Auto Publish to NEXORA-Releases` | `160601594616` | `success` | https://github.com/Sushant122s/NEXORA/actions/runs/51943731337/job/160601594616 |
| Real Android device testing (Vivo T2 Pro 5G / 8 GB) | Device | **`NOT RUN`** | User will update via Check for Update and test multi-video PIP, transitions, cancel, and large PNG overlays on phone |
| Emulator / Android Lint | CI / Local | **`NOT RUN`** | Not configured in current CI workflow |

### Live OTA Verification (`v10.0.17-production`)
- **Release URL:** https://github.com/Sushant122s/NEXORA-Releases/releases/tag/v10.0.17-production
- **Published At:** `2026-12-26T11:57:45Z`
- **APK Size:** `85,281,722` bytes
- **SHA-256 (`NEXORA-release.sha256`):** `dc02d1933d6a8090981dffd0dc4e88b6826ab3bcc728c832fa8fca58b03ea755`
- **Live `latest.json`:**
```json
{
  "versionCode": 1017,
  "versionName": "10.0.17-production",
  "apkUrl": "https://github.com/Sushant122s/NEXORA-Releases/releases/latest/download/NEXORA.apk",
  "sha256": "dc02d1933d6a8090981dffd0dc4e88b6826ab3bcc728c832fa8fca58b03ea755",
  "notes": "NEXORA 10.0.17-production release"
}
```
- **Bit-for-bit verification:** `latest.json` `sha256` matches `NEXORA-release.sha256` identically.

---

## 5. Preview / Export Parity Notes
- Multi-video and multi-image overlays now both sort by `rowIndex` ascending and evaluate exact `startMs..endMs` visibility in both `NexoraPreviewLayersOverlay` and `NexoraV9ExportEngine`.
- `NexoraTransitionMath` provides a shared pure-JVM specification so export and preview can converge onto identical math (next task: wire `NexoraTransitionMath` into `NexoraPreviewLayersOverlay` too so zero formula divergence exists).
- **Honest gap:** Live preview still renders via `ExoPlayer` + `TextureView` + Compose overlays rather than a unified OpenGL shader graph (`NexoraGlShaderView.kt` has 0 production refs).

---

## 6. Remaining Limitations & Recommended `TASK-0006`
- **Remaining:** Cross-dissolve / blur transitions using Media3 dual-clip overlap composition (current exported transitions are per-clip tail zoom/slide/shake/glitch/black-fade/white-flash), per-overlay UI controls for video PIP mute/volume/trim/crop, live preview consuming `NexoraTransitionMath`, `.cube` LUT picker/export wiring, silence removal UI, offline Whisper STT, `NexoraEditorScreen.kt` modularization, Android Lint + `bundlePlayRelease` CI gate, and `compileSdk`/`targetSdk` 35+.
- **Recommended `TASK-0006`:**
  1. Wire `NexoraTransitionMath` into `NexoraPreviewLayersOverlay` for exact preview/export transition parity.
  2. Add per-overlay trim/mute/volume fields to `EditorOverlayItem` (with backward-compatible JSON persistence) + UI controls.
  3. Wire `.cube` LUT loader (`NexoraV9LutLoader.kt`) + silence removal (`NexoraV9LocalAiEngine.kt`) into editor UI.
  4. Add CI Lint + `bundlePlayRelease` verification job and begin splitting `NexoraEditorScreen.kt`.

---

## 7. Safety & Preservation Confirmation
- [x] OTA updater security, signing identity, `release` & `playRelease` build types, `applicationId`, and CI artifact names untouched.
- [x] No credentials, API keys, passwords, keystores, or `local.properties` exposed or committed.
- [x] No production Supabase migrations executed.
- [x] No local Gradle builds or local APK signing executed.
- [x] Previous reports (`RPT-0001`–`RPT-0005`) preserved.
