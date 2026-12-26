# RPT-0003: Security and Data Integrity Hardening

- **Report ID:** `RPT-0003`
- **Linked Task ID:** `TASK-0002` (`origin/task-0002-uploader`, PR #2)
- **Executed By:** Antigravity
- **Date:** `2026-12-26`
- **Final Status:** `COMPLETED`
- **Branch:** `main`
- **Base Commit:** `6e18536` (post-`TASK-0001` / `RPT-0002`)
- **Implementation Commit:** `6cab52c09395fc4d6852a1456b0aa46b7d7e024c`
- **CI Run (Verified `success`):** https://github.com/Sushant122s/NEXORA/actions/runs/51937184278

---

## 1. Summary

All 5 security and data-integrity workstreams requested in `TASK-0002` were implemented cleanly on `main` (without blindly cherry-picking `feat/phase0-1-6-local`), covered by focused JVM regression tests, pushed as `6cab52c`, and **verified green on GitHub Actions (`51937184278`)**.

No release tags, APKs, `app/build.gradle`, `AndroidManifest.xml`, signing configs, CI artifact names, or production Supabase database instances were modified.

---

## 2. Vulnerabilities Fixed (Before → After)

### 2.1 APK Updater (`NexoraUpdateManager.kt`)
- **Before (`BUG-004`):**
  - Passed `PackageManager.GET_SIGNING_CERTIFICATES` unconditionally to `getPackageArchiveInfo` even on API 24–27 (`minSdk 24`).
  - Certificate check used `if (installedCerts.isNotEmpty() && downloadedCerts.intersect(installedCerts).isEmpty())`, which **failed open** if `installedCerts` could not be extracted.
  - Used `instanceFollowRedirects = true` and only validated `conn.url` after the final HTTP response.
  - Retained unused stale constant `FILE_PROVIDER_AUTHORITY = "com.nexora.standalone.v6.mediaprovider"`.
- **After:**
  - Guards `GET_SIGNING_CERTIFICATES` behind `Build.VERSION.SDK_INT >= Build.VERSION_CODES.P`, using `GET_SIGNATURES` on API 24–27.
  - **Fail-closed** `hasMatchingSigningCert(installed, candidate)` rejects missing, empty, or mismatched certificate sets and deletes the downloaded APK.
  - Disables `instanceFollowRedirects` and manually follows up to 5 HTTP `301/302/303/307/308` redirects, validating `isAllowedUpdateUrl(nextUrl)` (HTTPS + exact host allowlist) on **every hop**.
  - Removed stale `FILE_PROVIDER_AUTHORITY` constant.

### 2.2 Gemini API Key Security (`NexoraV9AiConfig.kt`, `NexoraGeminiEditorChat.kt`, `NexoraV9HomeHub.kt`)
- **Before (`BUG-005`):**
  - Still wrote the Gemini API key to plaintext `SharedPreferences("nexora_v9_ai_prefs")` when `uid.isEmpty()`.
  - `clear()` encrypted an empty string `""` instead of deleting the KeyVault entry.
- **After:**
  - Eliminates plaintext storage completely: when `uid` is empty (pre-login), encrypts inside `KeyVault` (`AndroidKeyStore` AES-256-GCM) under device-local slot `local_device`.
  - One-time migration moves any legacy plaintext key into `KeyVault` and immediately removes the plaintext copy; if Keystore encryption is unavailable, purges plaintext and disables AI instead of exposing the key.
  - `setApiKey()` throws `IllegalStateException` on Keystore failure (never downgrades to plaintext).
  - `clear()` calls `KeyVault.removeSecret(...)` for both active `uid` and `local_device`.
  - Both UI callers (`NexoraGeminiEditorChat.kt`, `NexoraV9HomeHub.kt`) catch Keystore errors cleanly via `runCatching` and display a Toast instead of crashing.

### 2.3 Supabase Admin Security (`AdminRepository.java`, `SUPABASE_V10_SECURITY_AND_ADMIN.sql`)
- **Before (`BUG-001`, `BUG-006`):**
  - `SUPABASE_V9_SECURITY_HARDENING.sql` RPC signatures/return shapes disagreed with `AdminRepository.java`.
  - `check_and_increment_otp_attempt(text)`, `is_admin()`, and `is_nexora_admin()` were `SECURITY DEFINER` without `REVOKE ALL FROM PUBLIC, anon`.
  - `audit_logs` lacked an immutability trigger (`BEFORE UPDATE OR DELETE`).
  - `admin_update_customer` ignored `p_days`/`p_max_dev`/`p_note` and lacked allowlist validation.
- **After:**
  - `AdminRepository.java`: Added defensive clamping (`limit` 1..100, `offset >= 0`, `maxDevices` 1..20), lowercase status/plan normalization, and non-blank `targetUid` validation.
  - Added additive migration `SUPABASE_V10_SECURITY_AND_ADMIN.sql` (NOT executed on production):
    - Reconciles `admin_list_customers(p_search, p_status, p_limit, p_offset)` (paginated, safe column projection, returns `{total, customers}`), `admin_update_customer(p_target_user_id, p_status, p_plan, p_max_devices, p_expires_at, p_credits, p_cloud_gen, p_note)` (strict allowlists + updates `profiles`, `licenses`, `user_entitlements`, `usage_credits`), and `owner_delete_customer(p_user_id)` (owner-only, blocks self-delete and owner-delete).
    - Adds RBAC helpers (`owner`, `super_admin`, `admin`, `support`, `customer`).
    - Explicitly revokes `PUBLIC`/`anon` execute on all `SECURITY DEFINER` functions (restricts `check_and_increment_otp_attempt` to `service_role`).
    - Installs `trg_audit_logs_immutable` (`BEFORE UPDATE OR DELETE` raises `42501`).
    - Adds RLS-protected tables `user_devices`, `feature_flags` (seeded with `play_billing_enabled = false`), `remote_config`, and `app_versions`.
- **Deployment Requirement:** Review `SUPABASE_V10_SECURITY_AND_ADMIN.sql` against the **live Supabase schema** and take a DB backup before executing manually in Supabase SQL Editor.

### 2.4 Session & Logout Hardening (`SessionManager.java`)
- **Before (`BUG-013`):**
  - `syncProfileAndEntitlements()` kept permissive `true` defaults when `allowed == false` or `user_entitlements` sync failed.
  - `signOut()` performed `/auth/v1/logout` synchronously on the caller thread (risk of `NetworkOnMainThreadException`).
- **After:**
  - Gates all synced entitlements (`ai_chat`, `video_editor`, `photo_editor`, `voice_studio`, `cloud_generation`) on `allowBaseline = allowed || adminFlag`; defaults `ai_text` to `false` when absent.
  - Runs best-effort `/auth/v1/logout?scope=local` on a background daemon thread (`nexora-logout`), skipping offline placeholder tokens.
  - Preserves legitimate `activateOfflineCreatorSession()` local studio mode without granting cloud/server privileges (`ensureValidToken()` still rejects offline sessions).

### 2.5 Project Data Integrity & Crash Recovery (`NexoraAtomicFile.kt`, `NexoraProjectPersistence.kt`)
- **Before (`BUG-003`):**
  - Used `abs(projectKey.hashCode())` (collision risk + `abs(Int.MIN_VALUE)` negative filename bug).
  - Non-fsynced write with no `.bak` backup or recovery fallback.
- **After:**
  - Added pure-JVM `NexoraAtomicFile.kt` with UTF-8 temp write, `flush()`, `fd.sync()`, rolling `.bak` rotation, safe rename, recovery reads (`primary -> .bak -> legacy`, **never reading unfinished `.tmp`**), and full cleanup on delete.
  - Updated `NexoraProjectPersistence.kt` to deterministic SHA-256 hex filenames (`proj_<16-hex>.json`), `SCHEMA_VERSION = 2` (reads `v1` and `v2`), legacy `proj_${abs(hashCode().toLong())}.json` read/delete compatibility, and atomic recovery.

---

## 3. Changed Files (`6cab52c`)
| Action | Path | Methods / Changes |
|---|---|---|
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/engine/NexoraUpdateManager.kt` | `isAllowedUpdateUrl`, `hasMatchingSigningCert`, `extractSigningCertSha256`, `downloadAndVerifyApk` |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/engine/NexoraV9AiConfig.kt` | `resolveVaultUid`, `getApiKey`, `setApiKey`, `clear` |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/ui/NexoraGeminiEditorChat.kt` | Keystore error handling around `setApiKey` |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/ui/NexoraV9HomeHub.kt` | Keystore error handling around `setApiKey` |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/auth/SessionManager.java` | `syncProfileAndEntitlements`, `signOut` |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/admin/AdminRepository.java` | `fetchCustomers`, `updateCustomer`, `deleteCustomerPermanently` |
| `ADDED` | `SUPABASE_V10_SECURITY_AND_ADMIN.sql` | Reconciled RBAC RPCs, `REVOKE`/`GRANT`, immutable `audit_logs`, admin tables |
| `ADDED` | `app/src/main/java/com/acf/standalone/v9/engine/NexoraAtomicFile.kt` | Atomic write, `.bak` rotation, crash-recovery read, cleanup |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/ui/NexoraProjectPersistence.kt` | `safeProjectFileName`, `legacyProjectFileName`, `save`, `load`, `parseProjectJson`, `delete` |
| `ADDED` | `app/src/test/java/com/acf/standalone/v9/engine/NexoraSecurityAndAtomicFileTest.kt` | 4 regression tests (URL allowlist, cert fail-closed, atomic recovery/tmp ignore, legacy fallback) |
| `ADDED` | `app/src/test/java/com/acf/standalone/v9/ui/NexoraProjectPersistenceKeyTest.kt` | 2 regression tests (SHA-256 determinism/collision resistance, `Int.MIN_VALUE` safe legacy key) |

Documentation updates (separate commit immediately after CI verification):
- `AI_WORKFLOW/ANTIGRAVITY_TO_CHATGPT/RPT-0003_SECURITY_AND_DATA_INTEGRITY.md`
- `AI_WORKFLOW/PROJECT_STATUS.md`

---

## 4. Test & CI Evidence (Actual Results)

| Check | Environment | Result | Evidence |
|---|---|---|---|
| Static bracket/brace/paren balance (10 code files) | Local Python check | `PASS` | All 10 files returned `OK` |
| `Run Unit Tests` (`:app:testDebugUnitTest`) | GitHub Actions (`51937184278`) | `PASS` | https://github.com/Sushant122s/NEXORA/actions/runs/51937184278/job/160579307916 |
| `Build Debug APK` (`:app:assembleDebug`) | GitHub Actions (`51937184278`) | `PASS` | Same job (`2m52s` total) |
| `Upload Debug APK Artifact` | GitHub Actions (`51937184278`) | `PASS` | Same job |
| `Signed Release APK & AAB` | GitHub Actions (`51937184278`) | `SKIPPED` | Expected on `main` push (runs on `v*` tags only) |
| Real Android device runtime testing | Device | `NOT RUN` | Per task scope; verify on phone after next tagged release |
| Production Supabase migration execution | Supabase DB | `NOT RUN` | Intentionally skipped per strict safety rule |

CI Warnings (non-blocking):
- Node.js 20 / `actions/setup-java@v4` deprecation annotations on GitHub Actions runners (pre-existing workflow versions).

---

## 5. Unresolved / Follow-Up Items
1. **Supabase live deployment:** Confirm live Supabase schema before manually running `SUPABASE_V10_SECURITY_AND_ADMIN.sql`.
2. **Password policy (`BUG-015`):** `AuthRepository.isValidStrongPassword` still enforces 6+ chars (left untouched to preserve minimal non-breaking scope; recommend bumping to 8+ in a dedicated auth task).
3. **Export parity (`BUG-002`, `BUG-007`, `BUG-008`, `BUG-012`) & resource/UX fixes (`BUG-009`–`BUG-011`, `BUG-014`):** Ready for `TASK-0003`.
4. **Native `.so` CVE/SBOM audit:** 80 prebuilt `.so` libs still pending binary version scan.
5. **PR #2 (`task-0002-uploader`):** Still open; can be merged by repo owner to keep task history on `main`.
6. **Local-only branch `feat/phase0-1-6-local`:** Still preserved locally (unpushed); core security/persistence changes are now cleanly landed on `main` via `6cab52c`.

---

## 6. Security & Release Confirmation
- [x] No credentials, API keys, passwords, keystores, or `local.properties` committed
- [x] No release tags, APKs, `app/build.gradle`, `AndroidManifest.xml`, signing config, or `applicationId` modified
- [x] Production Supabase database was **not** modified
- [x] No local Gradle builds or local APK signing executed
- [x] All unit tests and debug APK build verified green via GitHub Actions (`51937184278`)
