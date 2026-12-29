# TASK-0018 — Remaining High-Impact Polish (`v10.0.30-production`)

## Completed Upgrades
1. **4-Style Offline AI Cutout BG Picker (`NexoraEditorScreen.kt`):**
   - Tapping **`Cutout BG`** opens a clean selector offering all 4 real ML Kit cutout styles: `Transparent PNG`, `Studio Dark`, `Clean White`, and `Green Screen`.
   - Saves real PNG to `Pictures/NEXORA/` and inserts straight onto the timeline as a draggable overlay layer.
2. **One-Tap `Cutout PNG` Cover Thumbnail (`NexoraEditorDialogs.kt`):**
   - Added offline ML Kit Selfie Segmentation button directly inside the `Project Cover` preview dialog for instant transparent YouTube/Reel thumbnail cutouts.
3. **Live `EffectPreset` Visual Overlays on ALL Android APIs 24–35 (`NexoraEditorScreen.kt`):**
   - Added live real-time preview rendering for `CINEMA_BARS` (2.39:1 letterbox), `SEPIA_FILM`, `COOL_CYBER`, `FLASH_PULSE`, `NEON_GLOW`, `GLITCH`, `VHS_RETRO`, and merged `VIGNETTE` (combining clip adjust + FX preset intensity).
4. **Supabase Security Hardening Draft (`SUPABASE_V11_RPC_HARDENING_DRAFT.sql`):**
   - Ready-to-review SQL script addressing `BUG-F04` (`REVOKE EXECUTE FROM PUBLIC, anon` + `SET search_path = public` + HIBP dashboard reminder). **Not executed automatically on production DB.**

## Honest Remaining Notes
- **Physical Device QA (`NOT RUN`):** Vivo T2 Pro 5G was unplugged during this pass. Reconnect via USB or update via OTA to verify live editing & disposable-clip MP4 export.
- **Unbundled Heavy Future Items:** Per-frame 4K video AI matting, native `libwhisper.so` + batch video-file Whisper model, nested compound sequences UI, multi-camera sync, and `gradle.lockfile`.
