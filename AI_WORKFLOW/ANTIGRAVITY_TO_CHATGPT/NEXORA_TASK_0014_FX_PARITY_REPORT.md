# NEXORA `TASK-0014` FX Parity Report

| Channel | Preview? | Export? | Persisted? | Restored? | Parity Verified (Device)? | Known Limitation |
|---|---|---|---|---|---|---|
| Brightness / Exposure / Contrast / Saturation | Yes (API 31+ `RenderEffect` + `Image` matrix) | Yes (`NexoraV9CompositeGlEffect`) | Yes (`proFxId`) | Yes | `Not verified` | API 24–30 `TextureView` skips live color matrix |
| Warmth / Tint / Invert X-Ray | Yes (API 31+ `RenderEffect` + `Image` matrix) | Yes | Yes (`proFxId`) | Yes | `Not verified` | API 24–30 `TextureView` skips live color matrix |
| Vignette / Glow / Cinema Bars / VHS / RGB Split | Yes (`NexoraLiveFxPreviewOverlay`) | Yes | Yes (`proFxId`) | Yes | `Not verified` | Overlay is visual approximation of GLSL kernel |
| Film Grain / Scratches / Pixelate / Comic / Kaleidoscope | No (export only) | Yes | Yes (`proFxId`) | Yes | `Not verified` | Pending live GLES preview surface migration |
| Custom 3D `.cube` LUT (`lutPath`, `lutIntensity`) | Scalar / swatch | Yes (`NexoraCubeLutGlEffect` 2D strip-atlas) | Yes (`proj_*.json` v2) | Yes | `Not verified` | Full live 3D LUT playback preview pending |
