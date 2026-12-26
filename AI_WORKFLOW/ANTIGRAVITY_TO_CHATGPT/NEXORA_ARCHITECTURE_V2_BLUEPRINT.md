# NEXORA Architecture V2 Blueprint (`TASK-0010` Phase C)

## 1. Guiding Principles
- **Incremental, zero-rewrite migration:** Preserve working Media3/FFmpeg/KeyVault/OTA engines while decoupling oversized UI classes.
- **Single Source of Truth:**
  - App version → `app/build.gradle` (`PackageManager` via `NexoraUpdateManager`).
  - Project state → `SavedProjectState` (`proj_<sha256>.json` v2) + `SavedExtrasState` (`extras_<sha256>.json` v1).
  - Design tokens → `NexoraTheme` (Compose) + mirrored `UiKit` (Java views).
- **Zero blind AI execution:** All Gemini tool calls pass `NexoraGeminiActionValidator` + explicit user approval.

## 2. Target Modular Layer Diagram
```mermaid
flowchart TD
    Shell["App Shell & Navigation (NexoraV9StudioActivity / MainActivity adapter)"]
    Shell --> Auth["Auth & Session (AuthRepository, SessionManager, KeyVault)"]
    Shell --> Home["Home & Projects (NexoraV9HomeHub, ProjectPersistence, Forensics, Recovery)"]
    Shell --> Studios["Creative Studios (Video Editor, Photo Editor, Voice Studio, AI Studio, Templates)"]
    Shell --> Admin["Account, Billing Stub & Admin (BillingManager, AdminRepository)"]
    Shell --> Diag["Diagnostics & OTA (BugDetector, DiagnosticRegistry, UpdateManager)"]
    Studios --> Engines["Media & GPU Engines (Media3, NexoraV9ExportEngine, NexoraCubeLutGlEffect, FFmpeg Reverse)"]
    Home --> Persist["Atomic Persistence (NexoraAtomicFile, SHA-256 LUT Cache)"]
    Engines --> Native["80 Hardened arm64-v8a .so Libraries (FULL RELRO, NX, 16KB Aligned)"]
```

## 3. 26 Subsystem Boundaries
1. App Shell (`NexoraV9StudioActivity`, `MainActivity` legacy host)
2. Navigation (tab state + explicit route guards; recovery routes fixed to matching editor)
3. Authentication (`AuthRepository` — email/username, 8+ strong password, OTP reset)
4. User Session (`SessionManager` — UID isolation, encrypted tokens, offline creator mode)
5. Home Dashboard (`NexoraV9HomeHub` + legacy bento dashboard)
6. Project Management (`NexoraProjectPersistence`, `NexoraExtrasPersistence`, `NexoraProjectManagerTools`)
7. Media Library (`NexoraV9MediaLibrary`, `MediaLibraryManager`, `NexoraMediaSourceRouter`)
8. Video Editor (`NexoraEditorScreen`, `NexoraTracksAndSheetsStep3`, `NexoraEditorDialogs`)
9. Photo Editor (`PhotoEditorEngine`, `PhotoLayerEngine`, `ProPhotoStudioPlus`, `OfflinePhotoProProcessor`)
10. Voice Studio (`VoiceStudioEngine`, `NexoraAudioTrackEngine`, `NexoraAudioSheets`)
11. AI Studio (`ByokAiStudioHub`, `AiChatEngine`, `NexoraV9LocalAiEngine`)
12. Gemini Integration (`NexoraGeminiEditorChat`, `NexoraGeminiActionValidator`)
13. Templates (`NexoraV9HomeHub` Templates tab, `NexoraProCatalogBrowserDialog`)
14. Effects & Animations (`NexoraV9AnimAndFxCatalog`, `NexoraV9TransitionCatalog`, 150/150/150 extended packs)
15. Audio Processing (`NexoraAudioSilenceHelper`, `NexoraV9AudioStudioEngine`, `NexoraV9SfxAndEqEngine`)
16. Preview Rendering (`ExoPreviewPlayer`, `NexoraGlShaderView`, Compose image bypass)
17. Export Rendering (`NexoraEditorExportEngine`, `NexoraV9ExportEngine`, `NexoraCubeLutGlEffect`, `NexoraReverseClipProcessor`)
18. Persistence & Migrations (`NexoraAtomicFile`, `NexoraProjectForensics`, `NexoraProjectRecovery`)
19. Profile & Account (`MainActivity` Profile tab, `AppLockManager`)
20. Settings (`NexoraV9AppSettings` — Dark/AMOLED/Light, reduced motion, haptics, tips)
21. Subscription & Billing (`BillingManager` — **real payments disabled**)
22. Admin Dashboard (`AdminRepository` — server-enforced RBAC RPCs, pagination)
23. Security (`KeyVault`, `NexoraUpdateManager` cert pinning, `SafeLog`)
24. Diagnostics (`NexoraDiagnosticCoordinator`, `NexoraDiagnosticRegistry` 21 checks A–R)
25. OTA & Update (`NexoraUpdateManager`, `NexoraUpdateSection`, `publish-release.yml`)
26. Shared UI & Design System (`NexoraDesignTokens`, `UiKit` Obsidian/Cyan)
