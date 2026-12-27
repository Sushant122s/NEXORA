# NEXORA `TASK-0014` Performance Report

- **Device Measurements (`V2321`):** **`Not verified`** *(zero fabricated numbers).*
- **Hardening Verified in Code (`1b49c7d`):**
  - `activeTempFiles` cleanup prevents leaked `nexora_ab_gap_<jobId>.png` and `sfxMixWav` files across cancel, stale listener, completion, and error paths.
  - Trailing gap PNG reuses the same tiny `4×4` file (`< 1 KB` on disk, zero extra hardware video decoders).
  - Dual-sequence A/B mode strictly caps concurrent hardware video decoders at `<= 2` (disabled when a video PIP is present).
