# NEXORA `TASK-0013` FX Parity Report

| FX Channel Group | Catalog -> Persistence (`extras_*.json`) | Persistence -> Export (`NexoraV9CompositeGlEffect`) | Live Preview (`NexoraPreviewSection`) | Status |
|---|---|---|---|---|
| Color Matrix (`brightness`, `exposure`, `contrast`, `saturation`, `warmth`, `tint`, `invertXray`) | Preserved via exact `proFxId` | Exact GLSL shader | API 31+ GPU `RenderEffect` on `TextureView` + exact `ColorFilter.colorMatrix` on `Image` | `Implemented` (API 24–30 video preview: `Partially implemented`) |
| Atmospheric Overlays (`vignette`, `dreamyGlow`, `cinemaBars`, `vhsAmount`, `rgbSplit`) | Preserved via exact `proFxId` | Exact GLSL shader | Lightweight real-time Compose `NexoraLiveFxPreviewOverlay` | `Implemented` |
| Spatial / Stylized GL (`filmGrain`, `filmScratches`, `pixelate`, `comicMode`, `kaleidoscope`, `beatFlash`, `proGradeId`, `sharpness`) | Preserved via exact `proFxId` | Exact GLSL shader | Export only *(real-time GLES video surface migration pending)* | `Partially implemented` |
| Custom `.cube` 3D LUT (`lutPath`, `lutIntensity`) | Persisted in `proj_*.json` v2 | Real GLES 2.0 strip-atlas shader (`NexoraCubeLutGlEffect`) | Scalar preview / thumbnail | `Implemented` (export shader); `Partially implemented` (live preview) |
| FX Time Range / Keyframes / Stacking | `editorEffectItems` & clip keyframes | Per-clip `MatrixTransformation` + `NexoraEffectsEngine` | Per-clip `graphicsLayer` + overlays | `Implemented` |
