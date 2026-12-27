# NEXORA `TASK-0013` Performance Report

- **Hardware Benchmarks (`V2321`):** **`Not verified`** *(no physical device attached).*
- **Architectural Safeguards Implemented & Verified in Code:**
  - **Concurrent Decoder Cap:** Dual-sequence A/B overlap automatically activates **only when `activeVideoPips.isEmpty()`**, keeping concurrent hardware video decoders `<= 2` on constrained `minSdk 24` SoCs.
  - **Zero Pre-Roll Decoder Waste:** Lane B pre-roll gap uses a tiny `4×4` transparent PNG (`ImageAssetLoader`), consuming negligible RAM (`< 1 KB`) and zero hardware video decoder slots until overlap begins.
  - **IO-Thread LUT Pre-Parse:** `.cube` LUT files are parsed on `exportIoExecutor` (zero main/GL thread I/O).
  - **Guaranteed Cleanup:** `abGapFile`, `sfxMixWav`, and `outMp4` are deleted on both `onCompleted` and `onError`.
  - **Zero Extra Preview Decoders:** Live FX preview uses `RenderEffect` (API 31+) + lightweight Compose `Canvas` overlay.
