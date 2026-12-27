# TASK-0015 — Baseline Audit Report

**Date:** 2026-12-28 (`+05:30`)  
**Repository:** `https://github.com/Sushant122s/NEXORA.git`  
**Base Commit:** `773aa31d145617ee73e9757969af198dbedcb009` (`v10.0.24-production`, `versionCode 1024`)  
**Working Branch:** `feat/task-0015-redesign` (branched cleanly from `main`; `main` untouched)  
**Target Test Device (`adb devices -l`):** **None connected** (`List of devices attached` empty — physical device QA on Vivo T2 Pro 5G / Android 15 is `NOT RUN` until connected)

---

## 1. Repository & Build Baseline

| Metric | Value |
|---|---|
| Java/Kotlin files (`app/src/main/java`) | `157` (`48,331` total lines, `~44,554` est. LoC) |
| Unit tests (`app/src/test/java`) | `24` test files (`118/118` passed in recovery run) |
| Native `arm64-v8a` `.so` libraries | `80` (`131.65 MB`, incl. `libacf_ffmpeg.so`, `libacf_ffprobe.so`) |
| `compileSdk` / `targetSdk` / `minSdk` | `34` / `34` / `24` |
| `applicationId` / `namespace` | `com.nexora.standalone.v6` / `com.acf.standalone` |
| Largest files (technical debt hotspots) | `MainActivity.java` (`3,535` lines), `NexoraEditorScreen.kt` (`3,131` lines), `ProNleWorkspaceBuilder.java` (`2,251` lines), `VideoTimelineController.java` (`1,802` lines), `NexoraV9ExportEngine.kt` (`1,486` lines), `NexoraV9HomeHub.kt` (`1,222` lines) |

---

## 2. Critical Baseline Defects Found (Real Code Trace)

| ID | Severity | Location | Exact Finding |
|---|---|---|---|
| `T15-B01` | **P0** | `MainActivity.java` vs `NexoraV9HomeHub.kt` | **Global Update System is trapped inside V9 Studio.** `NexoraUpdateBannerHost`, `NexoraUpdateSettingsCard`, and `NexoraUpdateManager.checkForUpdate` are only called inside `NexoraV9HomeHub.kt` (`L224`, `L694`). Users on `MainActivity` Home (`screen = 0`), Studios (`screen = 1`), or Profile (`screen = 4`) never see update banners or update checks. |
| `T15-B02` | **P1** | `MainActivity.java` & `NexoraV9HomeHub.kt` | **Two competing 5-tab app shells & duplicate Profile/Settings.** `MainActivity.java` has View-based `0=Home / 1=Studios / 2=AI Chat / 3=Library / 4=Profile` (`dark_theme` in `nexora_v8_global`). `NexoraV9HomeHub.kt` has Compose-based `EDIT / TEMPLATES / AI_LAB / PROJECTS / ME` (`themeMode` in `nexora_v10_prefs`). Neither shares theme, profile, sign-out, or storage state cleanly. |
| `T15-B03` | **P1** | `NexoraV9HomeHub.kt` & `NexoraUpdateSection.kt` | **Theme mode (`DARK` / `AMOLED` / `LIGHT`) is largely broken in HomeHub & Updater.** Both hardcode `Color.White`, `NexoraTheme.BgObsidian`, `NexoraTheme.SurfaceCard`, `Color(0xFF141821)`, and `Color(0xFF1A2233)` instead of `MaterialTheme.colorScheme.*`. Selecting `Light` or `AMOLED` barely changes any surface! |
| `T15-B04` | **P1** | `NexoraV9HomeHub.kt` (`PROJECTS` tab) | **Existing `NexoraProjectDraftManager` is unused in HomeHub.** `NexoraProjectManagerTools.kt` already implements `listDrafts`, `renameDraft`, `duplicateDraft`, `deleteDraft`, and `detectMissingMedia`, but HomeHub's `PROJECTS` tab only lists `NexoraV9AiConfig.getRecentDrafts` with Search + Open + Delete (no rename, duplicate, sort, filter, thumbnails, or missing-media health indicator!). |
| `T15-B05` | **P1** | `NexoraV9HomeHub.kt` (`ME` tab) | **Missing settings controls despite backing prefs existing.** `NexoraAppPrefs` already persists `defaultExportHeight`, `defaultExportFps`, `defaultExportHevc`, `autosaveEnabled`, and `hapticsEnabled`, yet the `ME` tab exposes NONE of them, nor cache size/clear button, nor About/version details, nor account/sign-out integration. |
| `T15-B06` | **P1** | `NexoraV9HomeHub.kt` (`AI_LAB` tab) | **AI Lab doesn't separate working vs. BYOK vs. unsupported tools.** `ai_gen` just shows a stub toast `"Prompt ready for AI Studio: ..."` instead of routing to real AI functionality or marking capability honestly per `NexoraCapabilityRegistry`. |
| `T15-B07` | **P2** | `NexoraV9HomeHub.kt` | **Mixed Hinglish/English copy & raw emoji icons** (`"Frame extract nahi hua"`, `"Koi project nahi hai abhi"`), inconsistent with a cohesive professional studio UI. |
| `T15-B08` | **P2** | `NexoraV9HomeHub.kt` (`EDIT` tab) | **Home & Create are merged** (`EDIT` tab mixes hero, quick tools, recent drafts, and 15 tools) instead of clear `Home` / `Create` / `Projects` / `AI Lab` / `Me` separation. |

---

## 3. Supabase Backend Read-Only Audit (`zkpcrmrdlliirjjilsxd`, `NEXORA-AI`)

**Status:** **Connected & Healthy** (`ap-southeast-1`, Postgres `17.12.0.002`, `0` Edge Functions). **Zero mutations performed.**

### Schema Summary (`16` tables, `100%` RLS enabled)
- `public.profiles` (`4` rows), `public.user_roles` (`4` rows), `public.licenses` (`4` rows), `public.devices` (`13` rows), `public.feature_flags` (`9` rows), `public.audit_logs` (`17` rows), `public.user_entitlements` (`1` row), `public.usage_credits` (`1` row), `public.customer_notes` (`1` row).
- Empty tables (`0` rows): `app_versions`, `payments`, `chat_sessions`, `chat_messages`, `media_assets`, `generation_jobs`, `support_tickets`.

### Live Security Advisor Findings (Read-Only — Remediation Needs Owner SQL Approval)
- **`WARN` `anon_security_definer_function_executable` (`9` functions):** `admin_list_customers`, `admin_update_customer`, `check_nexora_signup_availability`, `check_nexora_username`, `handle_new_nexora_user`, `is_nexora_admin`, `owner_delete_customer`, `resolve_nexora_login`, `rls_auto_enable`. *(Action recommended: `REVOKE EXECUTE ... FROM anon` for all non-pre-auth functions.)*
- **`WARN` `authenticated_security_definer_function_executable` (`13` functions):** Same 9 + `nexora_client_access`, `nexora_manage_license`, `nexora_owner_users`, `nexora_set_feature`. *(Verify each validates `auth.uid()` / `is_nexora_admin()` internally and revoke unnecessary grants.)*
- **`WARN` `function_search_path_mutable` (`3` functions):** `check_nexora_username`, `resolve_nexora_login`, `prevent_audit_log_mutation`. *(Set explicit `SET search_path = public`.)*
- **`WARN` `auth_leaked_password_protection`:** HaveIBeenPwned check disabled in Supabase Auth settings.
- **`INFO` `rls_enabled_no_policy` (`1` table):** `public.audit_logs` has RLS enabled with 0 policies (fail-closed for clients; verify admin read path).

### Live Performance Advisor Findings
- **`WARN` `auth_rls_initplan` (`17` policies):** Wrap `auth.uid()` in `(select auth.uid())` across `profiles`, `user_roles`, `licenses`, `devices`, `payments`, `user_entitlements`, `usage_credits`, `chat_sessions`, `chat_messages`, `media_assets`, `generation_jobs`, `support_tickets`.
- **`WARN` `multiple_permissive_policies` (`7` findings):** Overlapping owner/user permissive policies on `devices`, `licenses`, `profiles`, `usage_credits`, `user_entitlements`.
- **`INFO` `unindexed_foreign_keys` (`5`):** `audit_logs.actor_id`, `chat_messages.user_id`, `customer_notes.updated_by`, `payments.user_id`, `support_tickets.user_id`.
- **`INFO` `unused_index` (`1`):** `idx_chat_messages_session`.
- **Remediation link:** `https://supabase.com/docs/guides/database/database-linter`

> **Note:** `app_versions` table has `0` rows; production OTA updates currently source from `https://raw.githubusercontent.com/Sushant122s/NEXORA-Releases/main/latest.json` via `NexoraUpdateManager.kt`.
