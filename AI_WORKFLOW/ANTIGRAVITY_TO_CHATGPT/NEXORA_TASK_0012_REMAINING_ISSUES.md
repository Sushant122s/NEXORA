# NEXORA `TASK-0012` Remaining Issues & Honest Limitations

| ID | Issue | Status | Honest Details |
|---|---|---|---|
| `T12-R01` | Simultaneous Dual-Decoder H.264 Cross-Dissolve Export | `Partially implemented` | `NexoraABCrossDissolvePlanner` builds exact 2-lane overlap & equal-power audio crossfade schedules; switching `NexoraV9ExportEngine` to concurrent dual video decoder `EditedMediaItemSequence` blending requires hardware decoder-pool stress verification on real devices (e.g. `V2321` + older `minSdk 24` SoCs). |
| `T12-R02` | API 24–30 `TextureView` Live ColorMatrix | `Partially implemented` | API 31+ (`Android 12–15`) uses hardware `RenderEffect.createColorFilterEffect` directly on `TextureView`; API 24–30 shows lightweight overlay effects (`cinemaBars`, `vignette`, `glow`, `vhs`, `rgbSplit`) plus full exact matrix on `Image` clips and final export. |
| `T12-R03` | Live Frame-Sampled Thumbnails | `Not implemented` | Thumbnails render real preset math onto a studio test gradient / trajectory canvas rather than decoding frames from the user's current video clip. |
| `T12-R04` | Legacy `fade` / `dissolve` Shared Formula | `Known limitation` | Pre-existing legacy pair still shares identical alpha curve; explicitly flagged in UI & tests. |
| `T12-R05` | Physical Device QA (`vivo V2321` / SDK 35) | `Device not verified` | **`NOT RUN`** — awaiting owner phone QA. |
| `T12-R06` | External Native CVE DB Scan | `Blocked` | Offline environment; requires `OSV-Scanner` / `Trivy` feed. |
