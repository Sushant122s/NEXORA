# 02 — Complete Source Architecture Audit

**Commit Audited:** `main` @ `5d22e28b8cc1e735b5dfe30675d84748b27decdb` (`v10.0.25-production`)

## Inventory

- **Main Source Files:** **`158`** (`53` Java + `105` Kotlin)
- **Test Files:** **`25`** (`1` Java + `24` Kotlin; `0` `androidTest` instrumented tests)
- **Native Libraries:** `80` `arm64-v8a` `.so` (`131.65 MB`, incl. `libacf_ffmpeg.so`, `libacf_ffprobe.so`)
- **Python / Chaquopy Scripts:** `3` (`bootstrap.py`, `psutil.py`, `runtime_test.py`)
- **Manifest Components (`AndroidManifest.xml`):**
  - Activities (`2`): `.MainActivity` (`exported=true`, `MAIN/LAUNCHER`), `com.acf.standalone.v9.ui.NexoraV9StudioActivity` (`exported=false`, portrait).
  - Providers (`2`): `.core.LocalMediaProvider` (`exported=false`), `androidx.core.content.FileProvider` (`exported=false`).
  - Services / Receivers / Workers: **`0`**.
  - Security flags: `usesCleartextTraffic="false"`, `allowBackup="false"`, `hardwareAccelerated="true"`, `largeHeap="true"`.

## Top Oversized Classes (Architectural Debt Hotspots)

| Lines | File | Risk |
|---:|---|---|
| `3,593` | `MainActivity.java` | God class: Auth, Admin, Legacy Video/Photo/Voice/Cloud/AI Chat/Library/Profile in imperative Views |
| `3,132` | `v9/ui/NexoraEditorScreen.kt` | God composable: timeline, preview, transport, gestures, persistence, dialogs, export launch |
| `2,251` | `media/ProNleWorkspaceBuilder.java` | Legacy V8 View-based editor duplicating V9 Compose editor |
| `1,802` | `media/VideoTimelineController.java` | Legacy V8 timeline controller |
| `1,486` | `v9/engine/NexoraV9ExportEngine.kt` | Complex Media3 Transformer composition, A/B dual-lane, overlays, audio mixing, temp cleanup |
| `1,725+` | `v9/ui/NexoraV9HomeHub.kt` | Canonical 5-tab Compose Studio Hub (improved in `TASK-0015`) |
| `961` | `v9/engine/NexoraV9TimelineEngine.kt` | Pure timeline engine |
| `885` | `v9/diagnostics/NexoraDiagnosticRegistry.kt` | 21 read-only diagnostic checks |
| `828` | `v9/ui/NexoraTracksAndSheetsStep3.kt` | Editor sub-sheets (still uses legacy 10-item `EffectPreset` enum!) |

## Exception-Swallowing Audit (`91` Single-Line Empty `catch {}` Blocks)

| File | Empty Catch Count | Impact |
|---|---:|---|
| `MainActivity.java` | `25` | Hides auth, file I/O, playback & UI errors silently |
| `media/VideoTimelineController.java` | `10` | Masks legacy clip/FFmpeg failures |
| `v9/ui/NexoraEditorScreen.kt` | `9` | Masks preview/persistence/media exceptions |
| `media/ProNleVisualKit.java` | `4` | Silent thumbnail/render errors |
| `v9/ui/NexoraAudioTrackEngine.kt` | `4` | Silent audio probing/playback errors |
| `ai/ByokAiStudioHub.java` | `4` | Silent AI call/parse errors |
| `voice/VoiceStudioEngine.java` | `4` | Silent TTS/WAV failures |
| `v9/ui/NexoraV9HomeHub.kt` | `2` | Includes `cameraLauncher` swallowing `SecurityException` as `"No camera app found"`! |

## Duplicated Systems Identified

1. **Dual App Shells:** `MainActivity.java` (legacy View 5-tab: Home/Studios/AI/Library/Profile) vs `NexoraV9HomeHub.kt` (Compose 5-tab: Home/Create/Projects/AI Lab/Me).
2. **Triple Project Persistence:**
   - `NexoraV9AiConfig.getRecentDrafts` (`SharedPreferences` `nexora_v9_ai_prefs`)
   - `NexoraProjectPersistence` + `NexoraProjectDraftManager` (`filesDir/nexora_v9_projects/proj_*.json`)
   - `NexoraV9ProjectManager` (`filesDir/nexora_v9_projects_index.json`)
   - *Plus* legacy `MediaLibraryManager` (`Your Files` in `MainActivity.java:3184`)!
3. **Dual Effect Catalogs:** Legacy `EffectPreset` enum (`10` items) in `EFFECT_PICKER` vs `150` unique FX presets in `NexoraProCatalogBrowserDialog`.
4. **Dual Transition Models:** Legacy `TransitionType` enum (`7` items) vs `150` unique transitions in `NexoraV9TransitionCatalog`.

**Confidence:** High (direct source inspection).
