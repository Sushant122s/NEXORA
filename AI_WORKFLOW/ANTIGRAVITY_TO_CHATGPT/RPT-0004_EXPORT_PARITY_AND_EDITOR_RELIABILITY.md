# RPT-0004: Export Parity, Editor Reliability & `v10.0.15-production` OTA Release

- **Report ID:** `RPT-0004`
- **Linked Task ID:** `TASK-0003` (`origin/task-0003-uploader`, PR #3)
- **Executed By:** Antigravity
- **Date:** `2026-12-26`
- **Final Status:** `COMPLETED`
- **Branch:** `main`
- **Implementation Commit:** `e8403fe` (`fix(editor,export): resolve BUG-002, BUG-008, BUG-009, BUG-011, BUG-012, BUG-014, BUG-015 with regression tests`)
- **Release Bump Commit / Tag:** `fabd899` / `v10.0.15-production` (`versionCode 1015`)
- **Implementation CI Run:** https://github.com/Sushant122s/NEXORA/actions/runs/51938998359 (`success`)
- **Release CI Run:** https://github.com/Sushant122s/NEXORA/actions/runs/51939370582 (`success` — all 3 jobs passed)
- **Published OTA Release:** https://github.com/Sushant122s/NEXORA-Releases/releases/tag/v10.0.15-production

---

## 1. Verified Bugs, Root Causes & Before/After Fixes

### A. Multi-Clip Export Effects — `BUG-002`
- **Root Cause:** `NexoraV9ExportEngine.kt` built a single global `videoEffects` list from `snap` / `primary` (`validClips.first()`) and applied it to every clip in `editedItems`. Filters, color adjustments, masks, chroma key, rotation/flip, opacity, EQ, pitch, and animations on clips 2+ were silently dropped.
- **After:**
  - Added `V9ClipExportOverrides` and refactored effect construction into `buildVideoEffectsFor(...)` + extended `buildMainAudioProcessors(...)` with per-clip `clipEq` and `clipPitch` in `NexoraV9ExportEngine.kt` (optional `clipOverrides` param keeps existing callers 100% compatible).
  - Updated `NexoraEditorExportEngine.kt` to extract `mapAudioEq`, `mapMaskType`, `mapChromaColor`, `mapProGradeId` helpers and populate `clipOverrides[c.id]` for **every active clip** in `validClips`.
  - Animations now evaluate against `scaledClipDurMs` so slow-mo/fast-mo clips keep synced animation timing.

### B. Speed & Duration Calculation — `BUG-012`
- **Root Cause:** `NexoraV9ExportEngine.kt:242` summed `(trimOutMs - trimInMs)` without dividing by `clip.speed`, causing wrong `probedDurationMs` / SFX mix duration on slow-mo or fast-mo clips.
- **After:** Added pure testable `NexoraV9ExportEngine.computeTimelineDurationMs(clips)` clamping speed to `[0.25f, 4f]` and enforcing a `200ms` floor per clip. Replaced the raw sum with `computeTimelineDurationMs(clips)`.

### C. `MediaMetadataRetriever` Resource Leaks — `BUG-014`
- **Root Cause:** `NexoraEditorScreen.kt:1304` (TTS `onDone`) and `NexoraEditorExportEngine.kt:166` (freeze-frame extraction) called `mmr.release()` outside a `finally` block, risking native handle leaks on exceptions. *(Verified: `extractFilmstripThumbs` and `extractSingleFrame` already had proper `finally { release() }` blocks.)*
- **After:** Wrapped both sites in `try { ... } finally { runCatching { mmr.release() } }`.

### D. Optical Flow UX — `BUG-008`
- **Root Cause:** `opticalFlow` only multiplies export bitrate by `1.1f` (`NexoraEditorExportEngine.kt:256`); no frame interpolation pipeline exists.
- **After:** Replaced misleading UI labels with honest wording while preserving internal identifiers/tests:
  - `NexoraCapCutParityBatchE.kt`: `"High-bitrate motion boost (+10%)"` / `"Optical flow interpolation pending · Est: ~$estMb MB..."`
  - `NexoraCapCutAdjustSheet.kt`: `"Bitrate+ ON"` / `"Bitrate+"`

### E. Editor Cover Frame Persistence — `BUG-009`
- **Root Cause:** `NexoraEditorDialogs` `"Set Cover"` button (`NexoraEditorScreen.kt:1623`) only dismissed the dialog and showed a Toast without saving the bitmap.
- **After:**
  - Added `NexoraProjectPersistence.saveProjectCoverBitmap(context, projectKey, bmp)` (MediaStore `Pictures/NEXORA/` on API 29+ with cleanup on failure, legacy `Pictures/NEXORA/` dir on API <29) and atomic `loadProjectCoverRef(context, projectKey)`.
  - Wired `"Save Cover"` in `NexoraEditorScreen.kt` to persist the PNG and project association, showing real success/error Toasts.
  - Updated `NexoraProjectPersistence.delete(...)` to also remove the cover ref file.

### F. Audio Waveform Fallback — `BUG-011`
- **Root Cause:** `NexoraAudioTrackEngine.extractWaveform(...)` caught decode exceptions and silently synthesized fake peaks from `uri.toString().hashCode()`, polluting beat detection / AutoCut.
- **After:**
  - Added `extractWaveformResult(...)` returning `Result.failure(...)` on missing audio tracks, undecodable streams, or silent data; removed fake hash fallback and never caches invalid waveforms.
  - `extractWaveform(...)` now returns `emptyList()` on failure (backward-compatible).
  - `runOfflineAutoCut` and `onRunAutoBeats` in `NexoraEditorScreen.kt` display clear `"Waveform unavailable..."` messages instead of cutting on fake peaks.

### G. Password Policy — `BUG-015`
- **Root Cause:** `AuthRepository.isValidStrongPassword` allowed 6-character passwords.
- **After:** Upgraded minimum length to **8 characters** (letter + digit + symbol) for new signups and password resets only, with updated error messages. Existing accounts sign in via `signIn()` (unchanged, non-breaking).

---

## 2. Exact Changed Files & Methods

**Implementation commit (`e8403fe`):**
| Action | Path | Key Changes |
|---|---|---|
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/engine/NexoraV9ExportEngine.kt` | `V9ClipExportOverrides`, `computeTimelineDurationMs`, `buildVideoEffectsFor`, `buildMainAudioProcessors`, `editedItems` |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/ui/NexoraEditorExportEngine.kt` | Per-clip `mapAudioEq`/`mapMaskType`/`mapChromaColor`/`mapProGradeId`, `clipOverrides`, `finally { mmr.release() }` |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/ui/NexoraAudioTrackEngine.kt` | `extractWaveformResult`, removed fake hash fallback, `extractWaveform` returns `emptyList()` on error |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/ui/NexoraProjectPersistence.kt` | `coverRefFile`, `saveProjectCoverBitmap`, `loadProjectCoverRef`, `delete` cleanup |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/ui/NexoraEditorScreen.kt` | `runOfflineAutoCut`, `onRunAutoBeats`, TTS `mmr.release()`, `NexoraEditorDialogs` `"Save Cover"` persistence |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/ui/NexoraCapCutParityBatchE.kt` | Honest `"High-bitrate motion boost (+10%)"` label |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/ui/NexoraCapCutAdjustSheet.kt` | Honest `"Bitrate+"` chip label |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/auth/AuthRepository.java` | `isValidStrongPassword` 8+ char rule + error messages |
| `ADDED` | `app/src/test/java/com/acf/standalone/v9/engine/NexoraTask0003RegressionTest.kt` | 4 regression tests (`speed duration`, `per-clip overrides`, `empty waveform beats`, `8-char password`) |

**Release bump commit (`fabd899`, tag `v10.0.15-production`):**
- `app/build.gradle`: `versionCode 1014 -> 1015`, `versionName '10.0.14-production' -> '10.0.15-production'` (2 lines only).

---

## 3. GitHub Actions CI & Test Evidence

| Check | Run / Job | Result | URL |
|---|---|---|---|
| Static bracket/brace balance (9 files) | Local Python | `PASS` | All 9 files `OK`; zero dangling `videoEffects` |
| Implementation CI (`e8403fe` on `main`) | `51938998359` (`2m43s`) | `success` | https://github.com/Sushant122s/NEXORA/actions/runs/51938998359 |
| Tag `v10.0.15-production` — `Debug Build & Unit Tests` | `160586152707` | `success` | https://github.com/Sushant122s/NEXORA/actions/runs/51939370582/job/160586152707 |
| Tag `v10.0.15-production` — `Signed Release APK & AAB` | `160586612379` | `success` | https://github.com/Sushant122s/NEXORA/actions/runs/51939370582/job/160586612379 |
| Tag `v10.0.15-production` — `Auto Publish to NEXORA-Releases` | `160588261354` | `success` | https://github.com/Sushant122s/NEXORA/actions/runs/51939370582/job/160588261354 |

*(No local Gradle builds or local APK signing were executed.)*

---

## 4. Published Release & OTA Manifest Verification

- **Tag / Release:** `v10.0.15-production` — https://github.com/Sushant122s/NEXORA-Releases/releases/tag/v10.0.15-production
- **Published At:** `2026-12-26T11:18:02Z`
- **APK Asset:** `NEXORA.apk` (`85,270,474` bytes)
- **SHA-256 Asset (`NEXORA-release.sha256`):**
  `b82b00f258af47467b7f6341e680563a025574a62645a87ef87cd22103969970`
- **Live `latest.json` (`https://raw.githubusercontent.com/Sushant122s/NEXORA-Releases/main/latest.json`):**
```json
{
  "versionCode": 1015,
  "versionName": "10.0.15-production",
  "apkUrl": "https://github.com/Sushant122s/NEXORA-Releases/releases/latest/download/NEXORA.apk",
  "sha256": "b82b00f258af47467b7f6341e680563a025574a62645a87ef87cd22103969970",
  "notes": "NEXORA 10.0.15-production release"
}
```
- **Integrity Verification:** `latest.json` `sha256` matches `NEXORA-release.sha256` **bit-for-bit**; `apkUrl` uses HTTPS allowlisted `github.com` host; `versionCode` `1015 > 1014` triggers OTA update cleanly on phones running `v10.0.14-production`.

---

## 5. Remaining Limitations, Unresolved Bugs & Device Testing
- **Real-device testing:** **`NOT RUN`** (user will manually open NEXORA → Check for Update → install `v10.0.15-production` and verify multi-clip export, speed sync, cover save, waveform failure UX, and OTA install).
- **Still open from `RPT-0002`:**
  - `BUG-007`: Reverse-clip export frame pass still pending (exports forward with notice).
  - `BUG-010`: Unwired toolbar actions logged via `NexoraBugDetector`.
  - Real frame-interpolation optical flow (currently honest bitrate+ boost).
  - Multi-overlay/PIP export parity (currently `primaryPip` + `videoOverlay`).
  - Manual execution of `SUPABASE_V10_SECURITY_AND_ADMIN.sql` after live schema check.
  - Native `.so` CVE/SBOM inventory (80 libs / 132 MB).
  - Bump `compileSdk`/`targetSdk` to 35+ and add CI `bundlePlayRelease` check before Play Store upload.

---

## 6. Preservation Confirmation
- [x] OTA updater security logic (`NexoraUpdateManager.kt`), signing identity, `release` & `playRelease` build types, `applicationId` (`com.nexora.standalone.v6`), and CI artifact names (`nexora-release-bundle`, `app-release.apk`, `latest.json`) preserved untouched.
- [x] No credentials, API keys, passwords, keystores, or `local.properties` exposed or committed.
- [x] Production Supabase DB untouched.
- [x] Legacy code not deleted.
- [x] Previous reports (`RPT-0001`–`RPT-0003`) preserved.
