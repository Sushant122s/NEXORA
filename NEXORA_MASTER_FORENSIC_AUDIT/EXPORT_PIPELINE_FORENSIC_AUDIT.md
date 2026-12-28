# 07 — Export Pipeline Forensic Audit

**Primary File:** `app/src/main/java/com/acf/standalone/v9/engine/NexoraV9ExportEngine.kt` (`1,486` lines)  
**Caller Bridge:** `app/src/main/java/com/acf/standalone/v9/ui/NexoraEditorExportEngine.kt` (`582` lines)  
**Preflight:** `NexoraExportPreflight.kt`

## Pipeline Architecture

1. **Encoder Selection:** Media3 `Transformer` (`1.4.1`) with `DefaultEncoderFactory` + `VideoEncoderSettings.Builder().setBitrate(safeBitrateBps)` (`2–40 Mbps`).
   - Supports `MimeTypes.VIDEO_H264` and `MimeTypes.VIDEO_H265` (HEVC), audio `MimeTypes.AUDIO_AAC`.
   - **Device hardware support confirmed on Vivo T2 Pro 5G (`V2321`):** `c2.mtk.avc.encoder`, `c2.mtk.hevc.encoder`!
2. **Multi-Track Composition:** `Composition.Builder(sequences)` supports:
   - Main lane (`Track A`) + A/B dual-lane cross-dissolve (`abTopLaneInputId`, `Porter-Duff` alpha via `VideoCompositorSettings`, `suppressAlphaDim` fix from `TASK-0014` to prevent muddy double-dim!)
   - Multi-video PIP (`pipInputMap` sorted by `layerOrder`, safe decoder cap `<= 2`)
   - Multi-image overlays, stickers, subtitles (`OverlayEffect` + `BitmapOverlay`/`TextOverlay`)
   - Extra audio tracks (`V9ExtraAudioSpec`) + synthesized SFX WAV (`sfxMixWav`)
3. **Reverse Pass:** `NexoraReverseClipProcessor.kt` spawns bundled `libacf_ffmpeg.so` with `-vf reverse` (`-af areverse -c:a aac -b:a 192k` if audio present, `-c:v libx264 -preset veryfast -crf 20 -pix_fmt yuv420p -movflags +faststart`), `180s` timeout, SHA-256 URI cache key.
4. **Cancel & Cleanup:** `cancelExport()` cancels `activeTransformer` and calls `cleanupActiveTempFiles()` (`outMp4`, `abGapFile`, `sfxMixWav`) — also guards stale callbacks with `if (activeJobId != jobId)`.
5. **Output Validation & Publishing:** `validateMp4(outMp4)` runs on `exportIoExecutor` before `publishToDownloads()`; appends shader fallback telemetry if `NexoraTransitionShaderDiagnostics.fallbackCount > 0`.

## Defects & Risks Found

| ID | Severity | Finding | Exact Location |
|---|---|---|---|
| `EXP-01` | **P2** | **Misleading `"Optical flow interpolation pending"` switch** silently multiplies bitrate by `1.1x` (`targetBitrateMbps = bitrateMbps * 1.1f`) instead of interpolating frames | `NexoraCapCutParityBatchE.kt:249`, `NexoraEditorExportEngine.kt:400` |
| `EXP-02` | **P2** | Simultaneous **A/B cross-dissolve + active video PIP** falls back to sequential shader transitions (safe decoder cap `<= 2`, but preview/export timing differs slightly) | `NexoraV9ExportEngine.kt` |
| `EXP-03` | **P2** | `NexoraV9ExportEngine.kt` (`1,486` lines) is hard to maintain & has no instrumented Android export test asserting actual decoded MP4 frames/PTS/duration | `app/src/androidTest/` missing |
| `EXP-04` | **P3** | `compileSdk` / `targetSdk` = `34`; Vivo device is Android `15` (API `35`), `PLAY_STORE_READY.md` notes bumping before Play Store upload | `app/build.gradle` |

## Controlled Physical Export Verification

- **Status:** **NOT TESTED** (read-only audit; no test media clip exported/probed on device yet). Hardware codecs (`c2.mtk.avc.encoder`, `c2.mtk.hevc.encoder`) are confirmed available.
