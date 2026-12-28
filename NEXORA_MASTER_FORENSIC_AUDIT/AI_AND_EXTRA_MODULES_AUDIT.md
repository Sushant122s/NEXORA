# 09 — AI & Extra Modules Audit

| # | Module | Source File(s) | Functional Status | Key Finding |
|---:|---|---|---|---|
| 1 | Home & Studio Hub | `MainActivity.java`, `NexoraV9HomeHub.kt` | **PASS (v10.0.25 live)** | Dual shell remains (legacy Views + Compose 5-tab `Home/Create/Projects/AI Lab/Me`) |
| 2 | Create / New Project | `NexoraV9HomeHub.kt` | **PASS (JVM/CI)** | Includes `9:16`, `1:1`, `16:9`, `4:5` presets |
| 3 | Project Library (`Projects`) | `NexoraV9HomeHub.kt`, `NexoraProjectManagerTools.kt` | **PASS (JVM/CI)** | Wired to `NexoraProjectDraftManager` + `getRecentDrafts`, sort/filter/rename/duplicate/delete |
| 4 | Media Picker | `NexoraMediaSourceRouter.kt` | **PASS (JVM)** | SAF `OpenDocument` bypasses missing `READ_MEDIA_*` grants |
| 5 | Cover Maker | `NexoraV9HomeHub.kt` | **PASS (Source)** | Extracts frame via `MediaMetadataRetriever`, saves PNG via `MediaStore` |
| 6 | **AI Chat (Legacy)** | `MainActivity.java:2678`, `AiChatEngine.java` | **FAIL (`P2`)** | **`bodyTv.setText(m.content)` renders raw Markdown** (no parser/renderer!); `2` empty catches in `AiChatEngine.java` |
| 7 | AI Studio / BYOK | `ByokAiStudioHub.java`, `NexoraV9AiConfig.kt` | **PARTIAL** | Encrypted Android Keystore vault (safe, refuses plaintext); `4` empty catches in `ByokAiStudioHub.java` |
| 8 | AutoCut Offline | `NexoraOfflineAutoCut.kt`, `NexoraAudioSilenceHelper.kt` | **PASS (JVM)** | Local silence detection → undoable markers |
| 9 | Auto Enhance | `NexoraEditorScreen.kt`, `NexoraV9ColorGradingEngine.kt` | **PASS (Source)** | Opens editor with local color grading controls |
| 10 | Neural Voice | `VoiceStudioEngine.java` | **PARTIAL** | `4` empty catches; relies on `libacf_ffmpeg.so` + Android TTS |
| 11 | Photo Editor | `PhotoEditorEngine.java`, `PhotoLayerEngine.java`, `ProPhotoStudioPlus.java` | **PARTIAL** | Legacy View editor intact; `2` empty catches |
| 12 | Extract Audio | `NexoraV9RealMediaTools.kt` | **PASS (Source)** | Real `.m4a` extraction to Downloads |
| 13 | Compress Export | `NexoraEditorExportEngine.kt` | **PASS (Source)** | Routes to exporter with 480P/720P/HEVC options |
| 14 | Creator Toolkit | `CreatorToolkit.java` | **PARTIAL** | `2` empty catches |
| 15 | **Shoot & Record** | `NexoraV9HomeHub.kt:271` | **FAIL (`P1`)** | **`CAMERA` denied (`granted=false`); `SecurityException` misreported as `"No camera app found"`** |
| 16 | **Media Library (`Your Files`)** | `MainActivity.java:3184`, `MediaLibraryManager.java` | **FAIL (`P2`)** | Disconnected from V9 projects (`imports/exports/` only → shows `0` despite V9 drafts!) |
| 17 | Profile & Settings | `MainActivity.java`, `NexoraV9HomeHub.kt` | **PASS (v10.0.25)** | Theme synced, canonical Export Defaults wired, global Updates on Home & Profile |
| 18 | Theme Switching | `NexoraDesignTokens.kt`, `NexoraV9AppSettings.kt` | **PASS (JVM/CI)** | Dark / AMOLED / Light synced across both activities (device visual QA pending) |
| 19 | Project Passport | `NexoraProjectPassport.kt` | **PASS (JVM)** | SHA-256 JSON + Preview–Export Truth Checks (`6/6` tests pass) |
| 20 | Whisper Offline STT | `NexoraWhisperEngine.kt` | **BLOCKED (Binary)** | `libwhisper.so` & `ggml-*.bin` not bundled |
| 21 | Smart Bug Detector | `v9/diagnostics/*` | **PASS (JVM)** | 21 read-only checks + `.bak` recovery |
| 22 | Admin / Billing | `AdminRepository.java`, `BillingManager.java` | **PARTIAL** | Real payments disabled; Supabase live security findings recorded (`9` anon-executable `SECURITY DEFINER` RPCs) |
