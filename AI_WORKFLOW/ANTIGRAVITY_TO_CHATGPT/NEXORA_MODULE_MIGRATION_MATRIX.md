# NEXORA Module Migration Matrix (`TASK-0010` Phase C)

| Domain | Current Implementation | Target Owner | Migration Strategy | Status |
|---|---|---|---|---|
| Entry / Auth | `MainActivity.java` + `AuthRepository.java` + `SessionManager.java` | Dedicated `auth/` Compose screen + existing `AuthRepository`/`SessionManager` | Reskinned via `UiKit` Obsidian/Cyan; fixed `8+` rule, version source & wave leak; Compose Auth migration next | `ADAPTED` |
| Home Dashboard | `NexoraV9HomeHub.kt` + `MainActivity.renderHome()` | `NexoraV9HomeHub.kt` (split into per-tab files) | Canonical V9/V10 hub active; legacy bento aligned to Obsidian/Cyan & live version | `CANONICAL_ACTIVE` |
| Video Editor | `NexoraEditorScreen.kt` (Compose) + legacy `MainActivity` screen 10 | `v9/ui/*` + `v9/engine/*` | Recovery bug fixed (`screen = 10`); new features target V9/V10 only | `CANONICAL_ACTIVE` |
| 3D `.cube` LUT | `NexoraV9LutLoader.kt` (parser only) | `NexoraCubeLutAtlasBuilder` + `NexoraCubeLutGlEffect` | **Upgraded to real GLES 2.0 strip-atlas trilinear shader export + SHA-256 atomic cache** | `MIGRATED` |
| Photo Editor | `PhotoEditorEngine.java` + `ProPhotoStudioPlus.java` | Keep Java engine; add Compose wrapper later | Retained working engine, styled via updated `UiKit` | `RETAINED_LEGACY` |
| Voice Studio | `VoiceStudioEngine.java` + `NexoraAudioTrackEngine.kt` | `NexoraAudioTrackEngine` + `NexoraAudioSheets` | Kept both working; unify recorder API in future sprint | `HYBRID` |
| AI / Gemini | `NexoraGeminiEditorChat.kt` + `NexoraGeminiActionValidator.kt` | Typed allowlist + BYOK `KeyVault` | Strict approval-gated action plan active | `CANONICAL_ACTIVE` |
| Persistence | `NexoraProjectPersistence.kt` + `NexoraExtrasPersistence.kt` | Atomic V2/V1 JSON + `.bak` recovery | Added optional `lutPath`/`lutIntensity` (backward compatible) | `CANONICAL_ACTIVE` |
| Billing | `BillingManager.java` | Server-verified entitlements (**payments disabled**) | Fixed `Locale.US` + `URLEncoder` query safety | `HARDENED_DEFERRED` |
| Admin | `AdminRepository.java` | Server RPCs + Supabase RLS | Unchanged; prod SQL intentionally held | `HARDENED_DEFERRED` |
| OTA & Updates | `NexoraUpdateManager.kt` + `NexoraUpdateSection.kt` | Fail-closed cert + SHA-256 updater | Single version authority wired to `MainActivity` | `CANONICAL_ACTIVE` |
| Diagnostics | `v9/diagnostics/*` (9 files) | Canonical A–Z Bug Detector & Forensics | Verified `0` lint errors / `0` `NewApi` | `CANONICAL_ACTIVE` |
