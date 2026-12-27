# NEXORA `TASK-0014` Device QA Report

- **Target Device:** Vivo T2 Pro 5G (`V2321`), Android 15 (SDK 35), 8 GB RAM
- **`adb devices` Output:** Empty (no physical device connected)
- **Status:** **`NOT RUN` (`NOT VERIFIED`)**

## Exact Owner Checklist (Run on `V2321` after OTA install)
1. **Install Update:** Open NEXORA → `Me` → `Check for Update` → install latest build.
2. **Two-Clip A/B Cross-Dissolve Test:** Import two 5s H.264 clips → apply `fade` transition (600 ms) via `FX` browser → export `1080P · 30fps` → scrub `2.2s / 2.5s / 2.8s / 3.2s` to confirm smooth bright cross-dissolve with **no dark midpoint dip**, **no black frame**, and **full final clip duration**.
3. **Shader Transition Test:** Repeat with `glitch`, `flash`, `vhs_cut`, `iris_vignette`; confirm export succeeds without `(shader fallback xN)` suffix.
4. **Live FX Preview Test:** Apply `fx_noir_cinema`, `fx_vhs_90s`, `fx_cinema_bars`, `fx_rgb_punch` → confirm real-time color/overlay preview matches exported MP4.
5. **`.cube` 3D LUT Test:** Import a real `.cube` LUT via `FX` → `.cube LUT` → save, close, reopen app → export → confirm grade applied & preserved.
6. **Cancel Cleanup Test:** Start export → cancel mid-way → confirm no stray `nexora_ab_gap_*.png` left growing in app cache.
7. **PIP + Audio + Timeline Regression:** Add 1 video PIP + 1 music track → trim/split/undo/redo → verify export completes cleanly (PIP safely uses sequential transition path).
