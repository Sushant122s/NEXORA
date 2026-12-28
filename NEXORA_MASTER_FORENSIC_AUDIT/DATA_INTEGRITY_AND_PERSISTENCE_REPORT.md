# 12 — Data Integrity & Persistence Report

## Persistence Systems Discovered (Fragmented!)

| System | Storage Location | Schema / Format | Atomic Write? | Used By |
|---|---|---|---|---|
| **V9 Project Main** | `filesDir/nexora_v9_projects/proj_<sha256_8>.json` | JSON `SCHEMA_VERSION = 2` | **Yes** (`NexoraAtomicFile` + `.bak`) | `NexoraProjectPersistence.kt`, `NexoraProjectDraftManager` |
| **V9 Project Extras** | `filesDir/nexora_v9_projects/extras_<hash>.json` | JSON (versioned atomic) | **Yes** (`NexoraAtomicFile` + `.bak`) | `NexoraExtrasPersistence.kt` |
| **V9 Recent Drafts** | `SharedPreferences` `nexora_v9_ai_prefs` (`nexora_recent_drafts`) | Pipe-delimited `uri\|label\|ts` (max `12`) | `apply()` | `NexoraV9AiConfig.kt`, `NexoraV9HomeHub.kt` |
| **V9 Project Manager Index** | `filesDir/nexora_v9_projects_index.json` | JSON index | Separate system | `NexoraV9ProjectManager.kt:155` |
| **Legacy Media Library** | App user `imports/` + `exports/` folders | Filesystem scan | N/A | `MediaLibraryManager.java`, `MainActivity.java:3184` (`Your Files`) |
| **App Settings** | `nexora_v10_prefs` (synced `dark_theme` → `nexora_v8_global`) | `SharedPreferences` | `apply()` | `NexoraV9AppSettings.kt` (unified in `TASK-0015`) |
| **Encrypted AI Keys** | `nexora_v8_global` via AES-256-GCM `KeyVault` | Android Keystore | `commit()` | `NexoraV9AiConfig.kt`, `KeyVault.java` |

## Risks Identified

1. **`P2` — Pipe-delimited `nexora_recent_drafts` format:** If a media display name contains `|`, `line.split("|")` breaks parsing (`NexoraV9AiConfig.kt:129`). Also capped silently at `12` entries!
2. **`P2` — Three overlapping project stores:** Opening/deleting/renaming in one store does not automatically synchronize with `nexora_v9_projects_index.json` or legacy `Your Files`.
3. **`P2` — `NexoraProjectDraftManager.renameDraft` / `duplicateDraft` use direct `file.writeText(...)`** instead of `NexoraAtomicFile` (interrupted write could corrupt that draft JSON — `.bak` protects `NexoraProjectPersistence.save`, not `renameDraft`!).
4. **`P1` (Backend — Owner Approval Pending):** Live Supabase project `zkpcrmrdlliirjjilsxd` has `9` `anon`-executable `SECURITY DEFINER` RPCs (documented in `TASK_0015_BASELINE_AUDIT.md`).

## Automated Recovery & Persistence Tests

- `NexoraSecurityAndAtomicFileTest`: **PASS**
- `NexoraProjectPersistenceKeyTest`: **PASS**
- `NexoraTask0008ForensicsTest` (per-file SHA-256, `.bak` recovery): **PASS**
- `NexoraTask0015RedesignTest` (Project Passport): **PASS**
- Physical kill-mid-save & reopen test on Vivo T2 Pro 5G: **NOT TESTED** (read-only audit; protects user data).
