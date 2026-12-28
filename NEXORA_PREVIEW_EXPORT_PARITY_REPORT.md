# NEXORA PREVIEW & EXPORT PARITY REPORT

## Root Causes Found & Fixed in v10.0.26

1. **Preview Stretching When Bottom Sheets Open (`BUG-01`)**
   - *Before:* In `ORIGINAL` mode, `NexoraPreviewSection` applied `Modifier.fillMaxSize(0.94f)`. When `Export Settings` opened and reduced height, `TextureView` stretched horizontally.
   - *After:* Added [NexoraPreviewGeometry.kt](file:///c:/Users/susha/Desktop/nexora%20ai/app/src/main/java/com/acf/standalone/v9/ui/NexoraPreviewGeometry.kt) and wrapped `NexoraPreviewSection` in `BoxWithConstraints` so both `width` and `height` scale proportionally inside the available container.

2. **Canvas Aspect Jumping Between Clips (`BUG-F03`)**
   - *Before:* `NexoraPreviewSection` computed `activeCropRatio` from `activeClip` (changes on every cut during scrubbing).
   - *After:* Anchors `ORIGINAL` mode to `clips.firstOrNull()`'s decoded media dimensions (respecting `METADATA_KEY_VIDEO_ROTATION` 90°/270°) or explicit project `aspect.ratio`.

3. **Export Settings Toggle Honesty (`BUG-F05`)**
   - *Before:* `"Optical flow interpolation pending"` toggle boosted bitrate `+10%`.
   - *After:* Honestly labeled `"Bitrate+ (+10% quality)"` — `"Raises target bitrate by 10%"`.

4. **Stabilization Map Missing on Preview (`NexoraEditorScreen.kt`)**
   - *Before:* `NexoraPreviewSection` defined `clipStabilizeMap` param with default `emptyMap()`, and caller didn't pass it.
   - *After:* Caller now passes `clipStabilizeMap = clipStabilizeMap` so preview zoom matches stabilization state.

5. **150-FX Catalog Reachability (`BUG-F06`)**
   - *Before:* Timeline `EFFECT_PICKER` only displayed 10 legacy `EffectPreset` items.
   - *After:* Added `"Browse all 150 FX ›"` button opening `NexoraProCatalogBrowserDialog`.

## Known Preview vs Export Differences (Open)
- **API 24–30 live `ColorMatrix` preview (`BUG-F12`):** `TextureView.setRenderEffect` requires Android 12 (API 31+). On API 24–30, FX render accurately on export via GLES 2.0 shaders, while live preview lacks the `RenderEffect` filter.
- **Reverse clip (`NexoraReverseClipProcessor.kt`):** Reversed playback runs via bundled `libacf_ffmpeg.so` during export pass (not live real-time reverse preview).
- **Physical MP4 export verification:** End-to-end multi-clip export with `ffprobe` A/V sync inspection still needs a controlled disposable-clip run on the Vivo T2 Pro 5G.
