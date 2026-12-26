# NEXORA — AI Workflow Project Status

> Single source of truth for **ChatGPT** and **Antigravity**. Update this file whenever a task is created, started, completed, blocked, or superseded.

## Repository Snapshot

| Field | Value |
|---|---|
| Repository | `https://github.com/Sushant122s/NEXORA` |
| Primary Branch | `main` |
| Base Remote Commit (before this setup) | `e34f81b` (`security: verify APK signing cert on update and migrate AI key to KeyVault`) |
| Latest Release Tag | `v10.0.13-production` (`4c45c8e`, `versionCode 1013`) |
| Application ID | `com.nexora.standalone.v6` |
| Namespace | `com.acf.standalone` |
| Build & Test Policy | GitHub Actions only (no local Gradle builds or local APK signing) |
| Build Variants | `release` (direct APK updates), `playRelease` (Play Store, strips `REQUEST_INSTALL_PACKAGES`) |
| CI Artifacts (Protected) | `nexora-release-bundle`, `app-release.apk`, `latest.json` |
| Last Updated | `2026-12-26` |

## Local-Only Branches (Not Pushed to GitHub)

These branches exist only on the developer laptop and were **intentionally NOT pushed** during `AI_WORKFLOW` setup so that NEXORA's GitHub source code remains untouched:

- `backup/v10.0.13-pre-upgrade` → `4c45c8e` (clean backup of `v10.0.13-production`)
- `feat/phase0-1-6-local` → `98a263b` (local unpushed draft commits from prior session: Phase 0 audit docs, Phase 6 security/SQL hardening, Phase 1 atomic persistence + unit tests; note `origin/main` already received `e34f81b` independently, so review/rebase before cherry-picking any commit from this branch)

## Task History (`CHATGPT_TO_ANTIGRAVITY/`)

| Task ID | File | Title | Status | Created | Linked Report |
|---|---|---|---|---|---|
| *(none yet)* | — | Awaiting first task from ChatGPT (`TASK-0001`) | — | — | — |

## Report History (`ANTIGRAVITY_TO_CHATGPT/`)

| Report ID | File | Linked Task | Status | Summary | Date |
|---|---|---|---|---|---|
| `RPT-0001` | `RPT-0001_AI_WORKFLOW_SETUP.md` | `BOOTSTRAP` | `COMPLETED` | Created permanent `AI_WORKFLOW` bridge folders, README, status tracker, task/report templates, and verified GitHub accessibility | `2026-12-26` |

## Pending / Next IDs

- **Next Task ID:** `TASK-0001`
- **Next Report ID:** `RPT-0002`
- **Open Notes for ChatGPT:**
  1. Drop the first task as `AI_WORKFLOW/CHATGPT_TO_ANTIGRAVITY/TASK-0001_<SLUG>.md` using `TASK_TEMPLATE.md`.
  2. Decide whether to review/cherry-pick items from the local-only `feat/phase0-1-6-local` branch (e.g., `NEXORA_MASTER_AUDIT.md`, `SUPABASE_V10_SECURITY_AND_ADMIN.sql`, `NexoraAtomicFile.kt`, `NexoraProjectPersistence.kt` hardening, `SessionManager.java`, `AuthRepository.java`) vs starting fresh from `origin/main` (`e34f81b`).
  3. Remember that `main` pushes trigger GitHub Actions `testDebugUnitTest` + `assembleDebug`.
