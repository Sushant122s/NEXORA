# 08 — Audio & Video Sync Audit

## Architecture Inspected

- **Audio Clips & Tracks:** `NexoraAudioTrackEngine.kt` (`probeDurationMs`), `NexoraAudioSheets.kt`, `NexoraV9AudioStudioEngine.kt`, `NexoraV9EqPresets.kt`, `NexoraV9WaveformExtractor.kt`.
- **Silence Detection:** `NexoraAudioSilenceHelper.kt` (unit-tested in `NexoraTask0009Milestone2Test`).
- **Audio Extraction:** `NexoraV9RealMediaTools.extractAudioToDownloads(uri)` (outputs real `.m4a`).
- **Audio Export Processors (`NexoraV9ExportEngine.kt`):**
  - `SonicAudioProcessor` for speed/pitch (`audioPitch` clamped `0.5f..2.0f`)
  - `FadeVolumeAudioProcessor` for scaled fade-in/out & volume on extra audio (`L1240–1242`)
  - Equal-power cosine crossfade in `NexoraABCrossDissolvePlanner.ABLaneClipPlacement.audioGainAt()` (preserves perceived loudness across A/B overlap!)
- **Reverse Audio:** `NexoraReverseClipProcessor.kt` detects audio presence via `MediaExtractor` and applies `-af areverse -c:a aac -b:a 192k` (or `-an` if silent).

## Risks & Findings

| ID | Severity | Finding | Status |
|---|---|---|---|
| `AUD-01` | **P1** | **`RECORD_AUDIO` runtime permission is `granted=false`** on Vivo T2 Pro 5G — voice-over recording cannot start until permission prompt is granted | **BLOCKED (Perm)** |
| `AUD-02` | **P2** | `NexoraAudioTrackEngine.kt` contains **`4` empty `catch {}` blocks**, masking duration-probe/decode errors silently | Source Defect |
| `AUD-03` | **P2** | `NexoraV9AudioEngine.kt:63` contains `buildPlaceholderWaveform(barCount = 48)` — confirm UI never shows fake waveform when real extraction fails | Audit Note |
| `AUD-04` | **P2** | Physical **A/V drift & lip-sync** check on exported MP4 (esp. VFR phone clips, speed changes, multi-clip A/B overlap) is **NOT TESTED** | Pending Device QA |
| `AUD-05` | **P3** | Full live preview audio ducking parity is partial | Backlog |

**Confidence:** High (source audit); Physical A/V sync measurement pending real export test.
