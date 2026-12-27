# TASK-0015 — Architecture & Risk Report

**Date:** 2026-12-28  
**Branch:** `feat/task-0015-redesign` (from `773aa31d145617ee73e9757969af198dbedcb009`)

---

## 1. Architecture Weaknesses Identified

1. **Dual UI Stack & Competing Navigation:**
   - Legacy imperative Android View shell in `MainActivity.java` (`3,535` lines) manages Auth, Admin, Billing, Legacy AI Chat, Photo Pro, Voice Studio, Cloud Gen, Legacy Video Editor, and Legacy Profile.
   - Modern Jetpack Compose shell in `NexoraV9StudioActivity.kt` → `NexoraV9HomeHub.kt` (`1,222` lines) → `NexoraEditorScreen.kt` (`3,131` lines) manages the real V9 video studio, diagnostics, catalog, and updater.
   - **Risk:** Big-bang rewriting `MainActivity.java` into Compose in one task risks breaking working Auth, Admin RBAC, KeyVault, and legacy studios without a real device attached.
   - **Pragmatic Safe Strategy:** Keep `MainActivity.java`'s working Auth/Admin/Photo/Voice/AI/Cloud modules intact, **sync theme + global OTA updater into `MainActivity.java`**, and upgrade `NexoraV9HomeHub.kt` into the **polished, theme-aware, canonical `Home / Create / Projects / AI Lab / Me` Compose Studio Hub** wired directly to real `NexoraProjectDraftManager`, `NexoraProjectPassport` (new!), `NexoraAppPrefs` export/storage settings, and honest AI Lab categorization — zero broken legacy code, maximum immediate UX and functional gain!

2. **Split Preference Stores (`nexora_v8_global` vs `nexora_v10_prefs`):**
   - Theme was stored separately as boolean `dark_theme` in `nexora_v8_global` and enum `themeMode` in `nexora_v10_prefs`.
   - **Fix in `TASK-0015`:** Sync `NexoraV9AppSettings.save()` ↔ `nexora_v8_global.dark_theme` and read `NexoraThemeMode` consistently across both activities and updater UI (replacing hardcoded dark hex values with `MaterialTheme.colorScheme.*`).

3. **Oversized God Classes (Do Not Rewrite Blindly):**
   - `MainActivity.java` (`3,535` lines), `NexoraEditorScreen.kt` (`3,131` lines), `NexoraV9ExportEngine.kt` (`1,486` lines).
   - **Mitigation:** Place new pure-JVM logic (Project Passport, Project Health summary, Export Format Presets, Project Sort/Filter, AI Tool Capability Classifier) into clean, small, unit-tested Kotlin files under `v9/engine/` and `v9/ui/`!

4. **Backend / Supabase Security Risks (Read-Only Finding):**
   - `9` `SECURITY DEFINER` RPCs executable by `anon` (including `admin_list_customers`, `admin_update_customer`, `owner_delete_customer`), `3` functions with mutable `search_path`, leaked password protection disabled, `17` RLS policies missing `(select auth.uid())`, `7` overlapping permissive policies.
   - **Action:** Documented for owner SQL review; **NOT modified** in production without explicit owner authorization.

---

## 2. Key Risks & Guardrails

| Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|
| Breaking existing Auth/KeyVault/Admin/Editor features | Medium | High | Keep working backend classes untouched; add focused tests; branch `feat/task-0015-redesign` |
| No physical Vivo T2 Pro 5G connected for QA | Certain | Medium | Mark device QA honestly as `NOT RUN`; verify everything possible via JVM unit tests, Android Lint, and Debug APK build |
| 4 GB RAM / 2-core host laptop OOM during Gradle | Medium | Medium | Run `gradle --no-daemon` with existing `gradle.properties` (`-Xmx1280m`, `workers.max=1`); batch changes before building once |
| Hardcoded colors breaking Light/AMOLED themes | High | Medium | Migrate `NexoraV9HomeHub.kt` and `NexoraUpdateSection.kt` surfaces/text to `MaterialTheme.colorScheme.*` |
| False claims of unsupported AI tools | Low | High | Drive AI Lab cards directly from `NexoraCapabilityRegistry` so every card accurately reflects `WORKING` / `BYOK` / `PARTIAL` / `UNSUPPORTED` |
| Silent billing / paid API calls | Zero | High | Strict zero-dollar policy; zero paid SDKs or external API calls added |
