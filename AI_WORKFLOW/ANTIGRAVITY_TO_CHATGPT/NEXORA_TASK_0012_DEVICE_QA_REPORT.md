# NEXORA `TASK-0012` Device QA Report

- **Target Device:** Vivo T2 Pro 5G (`V2321`, 8 GB RAM, 256 GB storage, Android 15 / SDK 35)
- **Overall Device Verification Status:** **`DEVICE NOT VERIFIED` (`NOT RUN`)**

*(No physical Android device is connected to the CI runner or workstation. No device metrics or visual test results are fabricated.)*

| Verification Area | Status | Notes |
|---|---|---|
| Live FX Preview (`RenderEffect` API 31+ on `TextureView` + overlays) | `NOT RUN` | Verify on SDK 35 `V2321` |
| Per-Frame Transition GLES 2.0 Shader Export | `NOT RUN` | Export clip pair with `glitch`, `flash`, `vhs_cut`, `iris_vignette` |
| Visual Preset Thumbnails (450 items scrolling perf) | `NOT RUN` | Check smoothness in `FX` browser |
| Decoder Resource Cleanup & Memory Pressure | `NOT RUN` | Long multi-clip + PIP timeline |
| Project Save → Close → Reopen → Export Parity | `NOT RUN` | Confirm exact IDs persist & match |
| Crash / ANR / Thermal Stability | `NOT RUN` | Requires real-device run |
