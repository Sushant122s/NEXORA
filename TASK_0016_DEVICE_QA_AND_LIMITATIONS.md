# TASK-0016 — Device QA & Limitations

## Verified Baseline Device
- **Vivo T2 Pro 5G (`V2321`, Android 15 / API 35, `arm64-v8a`)**
- Previous baseline (`v10.0.25-production`) verified 0 crashes, 0 ANRs, hardware MediaTek decoding (`c2.mtk.avc.decoder` + `c2.android.aac.decoder`).
- `v10.0.27-production` post-install physical QA: **`NOT RUN`** yet (awaits CI signed APK build & install).

## Honest Known Limitations
1. **Main video track + PIP layers vs arbitrary N-track video compositing:** Primary track is sequential (with explicit `isGap` blocks) plus multi-layer PIP overlays (`overlayItems`). Arbitrary nested compound sequences and multi-camera angle sync are not yet exposed in UI.
2. **Audio pan/volume keyframes:** Audio supports clip-level volume, mute/solo, fade-in/out, speed, and real PCM waveforms; per-frame volume automation curves inside the timeline UI are still future work.
3. **Proxy media workflow & API 24–30 live `ColorMatrix` preview:** Still pending future pass.
4. **Offline AI Whisper / Object Tracking / Optical Flow:** Explicitly disabled / disclosed as unbundled (`NexoraCapabilityRegistry.kt`).
5. **Runtime permissions on test device:** `CAMERA` and `RECORD_AUDIO` require one-time user grant on Vivo T2 Pro 5G.
