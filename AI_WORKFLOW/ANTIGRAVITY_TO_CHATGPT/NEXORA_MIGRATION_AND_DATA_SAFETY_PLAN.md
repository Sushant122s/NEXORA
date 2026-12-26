# NEXORA Migration & Data Safety Plan (`TASK-0010`)

## 1. Backward Compatibility Guarantees
- **`SavedProjectState` (`proj_<sha256>.json`, schema `v2`):**
  - New fields `lutPath` (default `""`) and `lutIntensity` (default `1f`) inside `adjust` use `optString`/`optDouble` with safe clamps (`0f..1f`).
  - Older V1 and V2 drafts open cleanly without migration loss or null crashes.
- **`SavedExtrasState` (`extras_<sha256>.json`, schema `v1`):**
  - Atomic writes via `NexoraAtomicFile` with `.bak` recovery; legacy `extras_<hash>.json` fallback preserved.
- **Cached `.cube` LUTs (`filesDir/nexora_luts/lut_<sha256>.cube`):**
  - Strict 8 MB byte limit + 300,000-line cap + parse validation BEFORE atomic write.
  - Export pre-parses LUTs on `exportIoExecutor`; missing/deleted cache files degrade safely (skipped, never crash export).
- **Backup & Rollback:**
  - Git backup branches: `backup/v10.0.13-pre-upgrade` (`4c45c8e`), `backup/v10.0.21-pre-task0009` (`a8fc47d`), `backup/v10.0.22-pre-task0010` (`ada2a37`).
  - Runtime restore: `NexoraProjectRecovery` saves `.pre_restore_<ts>.bak` + verifies post-restore SHA-256 before reporting success.
- **Production Database Safety:** Zero production Supabase migrations executed; `SUPABASE_V10_SECURITY_AND_ADMIN.sql` remains draft-only.
