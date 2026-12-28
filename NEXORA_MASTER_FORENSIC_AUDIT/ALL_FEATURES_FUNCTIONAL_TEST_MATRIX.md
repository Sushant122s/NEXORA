# 04 â€” All Features Functional Test Matrix

| Feature | Source File(s) | Entry Point | Expected | Actual (Verified) | Evidence | Status |
|---|---|---|---|---|---|---|
| App Launch & Session | `MainActivity.java` | Launcher | Fast launch into active session | Cold start `572 ms`, Hot `122 ms`, signed in as `@<owner_handle>` | Live ADB `am start -W` + `uiautomator` | **PASS** |
| Global Update Row | `MainActivity.java`, `NexoraUpdateSection.kt` | Home & Profile | Show `v10.0.25-production (1025)` & check OTA | Live on device Home screen; HTTPS + SHA-256 + cert check | Live ADB `uiautomator` + OTA install `03:44:10` | **PASS** |
| 5-Tab Studio Hub | `NexoraV9HomeHub.kt` | `Launch Video Editor â†’` | Home / Create / Projects / AI Lab / Me, theme-aware | Compiled, `124/124` unit tests pass, CI `52178048031` green | CI + `NexoraTask0015RedesignTest` | **PASS (JVM/CI)** |
| Shoot & Record (Camera) | `NexoraV9HomeHub.kt:271` | Create â†’ Shoot Video | Request `CAMERA` perm & open camera | **`CAMERA` denied (`granted=false`); `SecurityException` caught & misreported as `"No camera app found"`** | ADB `dumpsys package` + `resolve-activity` | **FAIL (`P1`)** |
| Video Import & Playback | `NexoraMediaSourceRouter.kt`, `NexoraEditorScreen.kt` | Create â†’ New Video | Open SAF video & play | Unit-tested routing; physical playback untested in this pass | `NexoraTask0006ImageRoutingTest` | **PARTIAL** |
| Image Clips / Freeze Frame | `NexoraMediaSourceRouter.kt`, `NexoraV9ExportEngine.kt` | Edit Photo / Freeze | Bypass ExoPlayer via Image + `ImageAssetLoader` | Unit-tested; physical export untested in this pass | `NexoraTask0006ImageRoutingTest` | **PARTIAL** |
| 450 Pro Catalog (FX/Anim/Tr) | `NexoraV9*Extended150.kt`, `NexoraProCatalogEngineBridge.kt` | TopBar FX / Creative Library | 150 FX + 150 Anim + 150 Tr unique IDs | Exact **`150 / 150 / 150` unique (`0` dups)**; legacy `EFFECT_PICKER` sheet still shows `10` enum items | Regex audit + `NexoraTask0011FullCatalogTest` | **PARTIAL (`P2`)** |
| Optical Flow Toggle | `NexoraCapCutParityBatchE.kt:249`, `NexoraEditorExportEngine.kt:400` | Export Settings | Frame interpolation OR honest label | Says `"Optical flow interpolation pending"` yet Switch boosts bitrate `1.1x`! | Direct source inspection | **FAIL (`P2`)** |
| AI Chat Markdown Rendering | `MainActivity.java:2739` | Home â†’ AI Chat | Formatted Markdown | Raw Markdown text rendered in plain `TextView` | Direct source inspection | **FAIL (`P2`)** |
| Media Library (`Your Files`) | `MainActivity.java:3184`, `MediaLibraryManager.java` | Main Library tab | Show user projects/media | Reads legacy `imports/exports/` only; disconnected from V9 drafts (`proj_*.json` & `SharedPreferences`) | Direct source inspection | **FAIL (`P2`)** |
| 3D `.cube` LUT Export | `NexoraCubeLutAtlasBuilder.kt`, `NexoraCubeLutGlEffect.kt` | Adjust â†’ LUT | Trilinear GLES 2.0 export | `3/3` unit tests pass; physical MP4 QA untested | `NexoraTask0010LutShaderTest` | **PARTIAL** |
| A/B Cross-Dissolve | `NexoraABCrossDissolvePlanner.kt`, `NexoraTransitionShaderEffect.kt` | Transition Picker | Dual-sequence overlap dissolve | Unit-tested (`TASK-0013/0014`); PIP+A/B falls back to sequential | `NexoraTask0013IntegrationTest` | **PARTIAL** |
| Reverse Video Pass | `NexoraReverseClipProcessor.kt` | Clip â†’ Reverse | Real FFmpeg reverse MP4 | Export-only via `libacf_ffmpeg.so`; no live reversed preview | Unit test + source trace | **PARTIAL** |
| Multi-Video PIP | `NexoraV9ExportEngine.kt` | Overlay / PIP | Multi-layer compositing | Implemented & unit-tested; physical export QA untested | `NexoraTask0005CompositingTest` | **PARTIAL** |
| Extract Audio (.m4a) | `NexoraV9RealMediaTools.kt` | Create â†’ Extract Audio | Save `.m4a` to Downloads | Source verified; physical run untested | Source inspection | **NOT TESTED** |
| Voice-Over Recording | `NexoraEditorScreen.kt` | Audio â†’ Record | Record mic audio | `RECORD_AUDIO` `granted=false` on device | ADB `dumpsys package` | **BLOCKED (Perm)** |
| Offline Whisper Captions | `NexoraWhisperEngine.kt` | AI Lab | On-device STT | `libwhisper.so` & `ggml-*.bin` absent; honest failure | File check + source | **BLOCKED (Binary)** |
| Project Passport & Truth | `NexoraProjectPassport.kt` | Projects â†’ Passport | SHA-256 JSON + checks | `6/6` tests pass | `NexoraTask0015RedesignTest` | **PASS (JVM)** |
| Smart Bug Detector (Aâ€“Z) | `v9/diagnostics/*` | Me â†’ Smart Bug Detector | 21 read-only checks + `.bak` restore | `12/12` tests pass | `NexoraSmartBugDetectorTest` / `Task0008` | **PASS (JVM)** |
| Export MP4 (Physical) | `NexoraV9ExportEngine.kt` | Editor â†’ Export | Valid MP4, audio sync, duration | Not executed in this read-only audit (no test clip provided) | Code inspected | **NOT TESTED** |
| AI Video Gen / Object Tracking | `NexoraCapabilityRegistry.kt` | AI Lab | Honest unavailable label | Marked `Not Yet Supported` (no fake action) | `NexoraTask0015RedesignTest` | **PASS (Honest)** |
