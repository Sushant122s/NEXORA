# NEXORA AI v11 — Release & Feature Progress Audit

**Latest Build:** `v12.13.0-studio` (`versionCode 12130`)  
**Archive Backup:** `archive/v10-legacy` (`26b7c9b0929f69e951bfd8fe167078819ed857f9`)  
**Package / Name Preserved:** `com.nexora.standalone.v6` / `NEXORA AI`

## Verified Release History (23-for-23 Live Releases & Lint 0 Errors)
| Version | Code | Highlight | CI `main` | CI Release | APK Size |
|---|---:|---|---|---|---|
| `v11.0.0-studio` | 1100 | Clean Obsidian+Cyan shell, brand-new vector icon, App-Open OTA Popup, Haptics ON/OFF, Photo/Voice/AI/Toolkit, Chaquopy removed | `52517147418` (✓) | `52517147753` (✓) | 63.36 MB |
| `v11.1.0-studio` | 1110 | Video Editor Material vector icons + haptics, Photo Text/Frames/Straighten/Exposure/Vignette & Collage Maker | `52527292315` (✓) | `52527293327` (✓) | 63.40 MB |
| `v11.2.0-studio` | 1120 | Photo `.cube` 3D LUT import, Shadows/Highlights/Hue/Tint, Text Stroke, Timeline vector icons | `52532588026` (✓) | `52532588039` (✓) | 63.40 MB |
| `v11.3.1-studio` | 1131 | Photo Stickers/Shapes/CTA badges, Selective Focus Blur, real Luma Histogram, sub-sheet vector icons | `52540491752` (✓) | `52540491081` (✓) | 63.41 MB |
| `v11.4.0-studio` | 1140 | Offline ML Kit Face Retouch (`Skin Smooth`/`Face Blur`/`Eye Brighten`) & Manual Cutout Erase/Restore Brush | `52544627780` (✓) | `52544628247` (✓) | 70.76 MB |
| `v11.5.0-studio` | 1150 | Lossless Video→Audio `.m4a` extractor & Creator Design Templates Studio (`YT Thumb`, `Reel`, `IG`, `Feed`, `Banner`) | `52548719877` (✓) | `52548720806` (✓) | 70.77 MB |
| `v11.6.0-studio` | 1160 | Draw Export 1:1 Parity Fix, `Highlighter`/`Neon` brushes, `Vibrance` & `Grain`, Video `Save & Share Cover` | `52553560574` (✓) | `52553560668` (✓) | 70.78 MB |
| `v11.7.0-studio` | 1170 | Photo Creative FX (`RGB Split`/`Pixelate`/`Posterize`/`Invert`), Export Scale & Settings Export Defaults | `52564411441` (✓) | `52564411535` (✓) | 70.78 MB |
| `v11.8.1-studio` | 1181 | `2K` Export Default Sync Fix, Photo `Undo / Redo` history stack & draggable Split-Screen Before/After Compare | `52574509671` (✓) | `52574509745` (✓) | 70.79 MB |
| `v11.9.0-studio` | 1190 | Home Recent Project Rename/Remove Menu, Photo `Reset`, `0°` Straighten Reset, Sticker `Dup` | `52583019399` (✓) | `52583019873` (✓) | 70.79 MB |
| `v12.0.0-studio` | 1200 | Modular `StudioPhotoRenderer` extraction, `Auto Enhance` 1-tap, Text Layer `Dup` | `52587040615` (✓) | `52587040710` (✓) | 70.79 MB |
| `v12.1.0-studio` | 1210 | Vivo T2 Pro 5G Live QA Fixes: `BackHandler` nav, Settings Back+Cyan chips, Friendly Draft Names, Timeline Ruler & Clip Badge overlap fix | `52591567494` (✓) | `52591568207` (✓) | 70.79 MB |
| `v12.2.0-studio` | 1220 | AI SUSHANT multi-turn memory + persistent history + masked key + Share, Creator Toolkit persistent checklist + Edit/Share Idea, Templates aspect-tight frame, Voice saved audio library, Home hero single-line polish | `52594806360` (✓) | `52594807705` (✓) | 70.80 MB |
| `v12.3.0-studio` | 1230 | OTA Toggle Fix (`autoUpdateCheck` respected), Auto Stale APK Cleanup (~70 MB), Auth `imePadding()` | `52652581667` (✓) | `52652582237` (✓) | 70.80 MB |
| `v12.4.0-studio` | 1240 | Photo Custom Image BG Replacement, Saved Custom Color Recipes (`+ Save Look`), 3-Channel RGB Histogram, `StudioV12PhotoProTest` | `52655554272` (✓) | `52655555090` (✓) | 70.81 MB |
| `v12.5.0-studio` | 1250 | Portrait `Blur BG`, Text `BG Pill` & `Rotate` slider, `Rotate -90°` & `Flip V`, Collage Aspect Ratios (`1:1/4:5/9:16/16:9`) & Slot `Swap` | `52670440363` (✓) | `52670440361` (✓) | 70.81 MB |
| `v12.6.0-studio` | 1260 | Fix Deleted Recent Project Ghost-Restore Bug (wipe `NexoraProjectPersistence` + `NexoraExtrasPersistence` on delete & clear stale orphaned drafts on fresh import) | `52702894958` (✓) | `52702894703` (✓) | 70.81 MB |
| `v12.7.0-studio` | 1270 | Video Preview FX Fix (GPU `RenderEffect` blur, real `SHAKE`, animated `GLITCH`/`VHS`/`FLASH`/`NEON`), 120fps Pinch-Zoom, Seamless `Split` Playback, Merged 150 FX inside `Video effects` | `52710209837` (✓) | `52710210094` (✓) | 70.82 MB |
| `v12.8.0-studio` | 1280 | 6-Bug Effects & Timeline Fix: Rotation/FX reset + `Reset FX`, Cancelable instant Toast, Single FX highlight, Playhead `00:00` guard, Stable bottom toolbar, Effects spacing polish | `52720863975` (✓) | `52720864328` (✓) | 70.82 MB |
| `v12.9.1-studio` | 1291 | 6-Bug Draft/Duration/Zoom/Combo/Toolbar Fix: Clean upright draft restore, Stable `totalDurationMs`, Cap `Shake+Stabilize+Combo` auto-zoom at `1.18x`, Fixed track pill padding, `Combo` default `2.5s`, Scrollable Advanced timeline strip padding | `52734626185` (✓) | `52734627237` (✓) | 70.82 MB |
| `v12.10.0-studio` | 12100 | Full `Main / ROOT -> Effects` Audit Fix (8 Bugs): single-render FX, `hideFxTrack` Pro FX, grain/pixel/comic/kaleido preview, Undo `proFxId`, vector icons, toggle-off, export real `fx.intensity` | `52746719957` (✓) | `52746720357` (✓) | 70.83 MB |
| `v12.11.0-studio` | 12110 | 22-Tool `VIDEO` Toolbar Audit Fix: `Split`/`Freeze`/`Duplicate` copy extras+combo+stabilize, `Duplicate` inserts adjacent, `Replace` preserves clip ID & props, `Unlink` actually unlinks & `Extract` guards dup, `Delete` cleans maps+sheets, `Volume`/`Speed`/`Opacity`/`Transform` drag-scoped Undo, `Crop` scroll, honest `Chroma`/`Reverse` labels | `52764462276` (✓) | `52764461923` (✓) | 70.83 MB |
| `v12.12.0-studio` | 12120 | `AUDIO`/`TEXT`/`OVERLAY`/Persistence Audit Fix: Persist `clipComboAnimMap` & `clipStabilizeMap` (`NexoraExtrasPersistence` v2) + audio `linkedVideoClipId` & `beatMarkersMs` (`NexoraProjectPersistence`), `AUDIO > Split` preserves/shifts beats + edge/lock toast, `OVERLAY > Split` shifts `trimStartMs`/`trimEndMs` + lock guard, `OVERLAY > Maintrack` preserves real source duration/trim/opacity/vol/mute/rot, `TEXT > Duplicate` branch, `AUDIO > Duplicate` clears link + selects, `Text to audio` non-deprecated `Bundle()`, drag-scoped Undo & scroll polish across Audio/Text/Effect/Overlay sub-sheets | `52790184003` (✓) | `52790184765` (✓) | 70.83 MB |
| `v12.13.0-studio` | 12130 | **`CAPTIONS`/Timeline/Export Parity Audit Fix:** `SRT` strips BOM/HTML tags + skips inverted timestamps + empty-safe `formatSrt()`, Timeline safe `coerceIn` trim guards (prevents `<300ms` crash), fixed left-handle trim clamping on Text/Effect/Overlay (+ video overlay `trimStartMs` shift), `Del Sel` clears stale `selectedClipId`, Export `primaryPip` respects `visibleOverlays`, honest `4–40 Mbps` bitrate slider/estimate parity, honest `Stabilize` preview-zoom subtitle | *pending* | *pending* | *pending* |

## Honest Remaining Items (Not Claimed Fixed / External)
- **Physical Device QA (`Vivo T2 Pro 5G`):** `VERIFIED` on `v12.0.0-studio` (Android 15 / API 35, `V2321`, PID `3065`, 0 crashes, `TOTAL PSS: 125.8 MB`; 4 visual/navigation bugs found & fixed in `v12.1.0-studio` — re-verify after OTA install).
- **Offline Batch Audio/Video Whisper (`libwhisper.so` + `ggml-tiny.bin`):** Dedicated NDK/CMake pass required (avoids unverified third-party binaries). Live `Voice Studio` STT/SRT dictation works today.
- **Cloud GPU AI / Paid Integrations:** Text-to-video, AI avatars, lip sync, direct OAuth auto-publish (Android Share Sheet used instead).
- **Legacy Supabase SQL:** `SUPABASE_V11_RPC_HARDENING_DRAFT.sql` awaits owner SQL execution.
