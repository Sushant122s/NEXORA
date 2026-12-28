# 06 — Preview & Rendering Engine Audit

## Preview Stack Architecture

- **Primary Preview Surface:** `TextureView` inside Compose `AndroidView` (`NexoraEditorScreen.kt:2503`), bound to **Media3 `ExoPlayer` (`1.4.1`)**.
- **Image / Freeze-Frame Routing:** `NexoraMediaSourceRouter` routes still images and freeze frames to Compose `Image` (`alpha = 0f` on `TextureView` when `activeClip?.isImage == true`), avoiding `ExoPlayer` image-decoding crashes.
- **API 31+ Live Color Effects:** `tv.setRenderEffect(RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(m)))` (`NexoraEditorScreen.kt:2505–2513`). **Vivo T2 Pro 5G runs API 35**, so hardware `RenderEffect` works; **API 24–30 devices do NOT get live video ColorMatrix preview** (`P2` gap).
- **GLES Shader Programs:**
  - `NexoraV9CompositeGlEffect` (`557` lines): vignette, RGB split, sharpness, chroma key, highlights/shadows, VHS, mask (`0..5`), film grain, dreamy glow, cinema bars, beat flash, film scratches, invert/X-ray, pixelate, comic, kaleidoscope, shake.
  - `NexoraTransitionShaderEffect` (`261` lines): exposure boost, RGB split, VHS jitter/scanlines, vignette, alpha + **honest fallback telemetry** (`NexoraTransitionShaderDiagnostics.fallbackCount`).
  - `NexoraCubeLutGlEffect`: trilinear 3D `.cube` strip-atlas GLES 2.0 shader.

## Key Rendering & Lifecycle Risks Found

| ID | Severity | Finding | Exact Location |
|---|---|---|---|
| `REN-01` | **P1** | Preview box jumps between portrait & landscape when scrubbing across clips with differing `cropRatio` metadata | `NexoraEditorScreen.kt:2367–2375` |
| `REN-02` | **P2** | API 24–30 devices lack live video `ColorMatrix` preview on `TextureView` (`Build.VERSION.SDK_INT >= S` guard only) | `NexoraEditorScreen.kt:2505` |
| `REN-03` | **P2** | Reversed clips do **not** preview in reverse (export-only FFmpeg pass) | `NexoraReverseClipProcessor.kt` |
| `REN-04` | **P2** | Legacy `TextureView` / `MediaPlayer` preview in `MainActivity.java` still exists alongside Media3 V9 editor | `MainActivity.java:128–133` |
| `REN-05` | **P3** | `dumpsys meminfo` showed `Graphics: 94.2 MB` even on Home screen (`MainActivity`) due to animated gradient + hardware surfaces | Live ADB measurement |

## Physical Playback Checks

- Real multi-clip playback, seek latency, dropped frames, background/foreground Surface lifecycle, and black-frame detection: **NOT TESTED** in this read-only pass (requires opening a test video inside V9 Editor).

**Confidence:** High (code inspection + live `meminfo`/`codec` ADB data).
