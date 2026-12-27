# NEXORA `TASK-0013` Remaining Issues & Honest Limitations

| ID | Issue | Status | Details |
|---|---|---|---|
| `T13-R01` | Decoded MP4 Pixel-Diff Verification | `Not verified` | Real Media3 dual-sequence A/B code path is wired & CI-compiled, but actual H.264/HEVC output frames require device/emulator decoding. |
| `T13-R02` | Simultaneous A/B Overlap + Active Video PIP | `Partially implemented` | Safely falls back to sequential `NexoraTransitionShaderEffect` when a video PIP occupies decoder #2 to avoid codec exhaustion on constrained phones. |
| `T13-R03` | Full 20-Channel Live GLES Video Preview | `Partially implemented` | Export renders all 20 FX shader channels; live playback covers color matrix (API 31+ `RenderEffect`) + atmospheric overlays, while `filmGrain`/`pixelate`/`comicMode`/`kaleidoscope` await migrating ExoPlayer `TextureView` to a shared GL surface. |
| `T13-R04` | Remaining Lint Warnings (`SetTextI18n`, `ExifInterface`, `ApplySharedPref`, etc.) | `Partially implemented` | **`DefaultLocale` wiped `23 → 0` (`warningCount: 255 → 232`)**; `SetTextI18n` (153) requires full `strings.xml` i18n pass; `ApplySharedPref` `.commit()` intentionally retained in `KeyVault`/`SessionManager`/`CloudGenEngine` for synchronous durability. |
| `T13-R05` | Physical Device QA (`vivo V2321` / SDK 35) | `Not verified` | **`NOT RUN`** — awaiting owner phone QA. |
| `T13-R06` | External Native CVE DB Scan | `Not implemented` | Offline environment; requires `OSV-Scanner` / `Trivy` feed. |
