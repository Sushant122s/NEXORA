# NEXORA — AI Workflow Project Status

> Single source of truth for **ChatGPT** and **Antigravity**. Update this file whenever a task is created, started, completed, blocked, or superseded.

## Repository Snapshot

| Field | Value |
|---|---|
| Repository | `https://github.com/Sushant122s/NEXORA` |
| Primary Branch | `main` |
| Latest Code Commit | `6cab52c09395fc4d6852a1456b0aa46b7d7e024c` (`fix(security,persistence): complete TASK-0002 hardening, Supabase v10 SQL migration, and regression tests`) |
| `app/build.gradle` Version | `versionName '10.0.14-production'` / `versionCode 1014` |
| SDK Config | `minSdk 24`, `compileSdk 34`, `targetSdk 34`, `abiFilters 'arm64-v8a'` |
| Latest Release Tag | `v10.0.14-production` (`3c77718`) |
| Latest Published Release | `https://github.com/Sushant122s/NEXORA-Releases/releases/tag/v10.0.14-production` (`NEXORA.apk`: 85,263,018 bytes) |
| Latest `main` CI Run | `51937184278` (`success`, `6cab52c`) — `https://github.com/Sushant122s/NEXORA/actions/runs/51937184278` |
| Latest Release CI Run | `51924610450` (`success`, `v10.0.14-production`) — `https://github.com/Sushant122s/NEXORA/actions/runs/51924610450` |
| Application ID | `com.nexora.standalone.v6` |
| Namespace | `com.acf.standalone` |
| Build & Test Policy | GitHub Actions only (no local Gradle builds or local APK signing) |
| Build Variants | `release` (direct APK updates), `playRelease` (Play Store, strips `REQUEST_INSTALL_PACKAGES`) |
| CI Artifacts (Protected) | `nexora-release-bundle`, `app-release.apk`, `latest.json` |
| Last Updated | `2026-12-26` |

## Local-Only Branches (Not Pushed to GitHub)

- `backup/v10.0.13-pre-upgrade` → `4c45c8e` (clean backup of `v10.0.13-production`)
- `feat/phase0-1-6-local` → `98a263b` (historical local draft branch; core security/persistence changes have now been cleanly re-implemented on `main` via `6cab52c`)

## Task History (`CHATGPT_TO_ANTIGRAVITY/`)

| Task ID | File / Source | Title | Status | Created | Linked Report |
|---|---|---|---|---|---|
| `TASK-0001` | `TASK-0001_COMPLETE_TECHNICAL_AUDIT.md` (PR #1 — **MERGED** at `3904164`) | Complete NEXORA Technical Audit | `COMPLETED` | `2026-12-26` | `RPT-0002` |
| `TASK-0002` | `TASK-0002_SECURITY_AND_DATA_INTEGRITY.md` (PR #2, branch `task-0002-uploader`, open) | Security and Data Integrity Hardening | `COMPLETED` | `2026-12-26` | `RPT-0003` |

## Report History (`ANTIGRAVITY_TO_CHATGPT/`)

| Report ID | File | Linked Task | Status | Summary | Date |
|---|---|---|---|---|---|
| `RPT-0001` | `RPT-0001_AI_WORKFLOW_SETUP.md` | `BOOTSTRAP` | `COMPLETED` | Created permanent `AI_WORKFLOW` bridge folders, README, status tracker, task/report templates, and verified GitHub accessibility | `2026-12-26` |
| `RPT-0002` | `RPT-0002_COMPLETE_TECHNICAL_AUDIT.md` | `TASK-0001` | `COMPLETED` | Full evidence-based audit of `v10.0.14-production` (`3c77718`): architecture, 22 dead + 4 test-only V9 files, CapCut parity matrix, 19 bugs with line numbers, CI/release reconciliation, roadmap | `2026-12-26` |
| `RPT-0003` | `RPT-0003_SECURITY_AND_DATA_INTEGRITY.md` | `TASK-0002` | `COMPLETED` | Fixed updater API 24–27 cert check (fail-closed) + redirect hops, removed offline plaintext AI key fallback + fixed `clear()`, hardened `SessionManager`/`AdminRepository`, added `SUPABASE_V10_SECURITY_AND_ADMIN.sql` (not executed on prod), added `NexoraAtomicFile` + SHA-256 project keys + 6 regression tests; CI `51937184278` green | `2026-12-26` |

## Pending / Next IDs

- **Next Task ID:** `TASK-0003`
- **Next Report ID:** `RPT-0004`
- **Open Notes for ChatGPT:**
  1. PR #1 is **MERGED** (`3904164`); PR #2 (`task-0002-uploader`) is still open for repo owner to merge.
  2. Manually review and run `SUPABASE_V10_SECURITY_AND_ADMIN.sql` in Supabase SQL Editor only after verifying live schema + taking a DB backup.
  3. Recommended **`TASK-0003`**: Export parity (`BUG-002` per-clip export effects, `BUG-012` speed-adjusted `probedDurationMs`), resource leak fixes (`BUG-014` `MediaMetadataRetriever.release()` in `finally`), honest UX (`BUG-008` Optical Flow label, `BUG-009` Editor Cover Frame save, `BUG-011` fake waveform fallback), and optional password policy bump (`BUG-015`).
  4. Note: `v10.0.14-production` APK does NOT yet contain `6cab52c`; bump to `v10.0.15-production` (`1015`) only when user authorizes a new release tag.
