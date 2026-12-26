# NEXORA — AI Workflow Project Status

> Single source of truth for **ChatGPT** and **Antigravity**. Update this file whenever a task is created, started, completed, blocked, or superseded.

## Repository Snapshot

| Field | Value |
|---|---|
| Repository | `https://github.com/Sushant122s/NEXORA` |
| Primary Branch | `main` |
| Audited Base Commit | `3c77718fafb4dc23c882de00986394b8d7efb5a8` (`chore(release): fix versionName to 10.0.14-production`) |
| `app/build.gradle` Version | `versionName '10.0.14-production'` / `versionCode 1014` |
| SDK Config | `minSdk 24`, `compileSdk 34`, `targetSdk 34`, `abiFilters 'arm64-v8a'` |
| Latest Release Tag | `v10.0.14-production` (`3c77718`) |
| Latest Published Release | `https://github.com/Sushant122s/NEXORA-Releases/releases/tag/v10.0.14-production` (`NEXORA.apk`: 85,263,018 bytes) |
| Latest Release CI Run | `51924610450` (`success`) — `https://github.com/Sushant122s/NEXORA/actions/runs/51924610450` |
| Latest `main` CI Run | `51924607442` (`success`) — `https://github.com/Sushant122s/NEXORA/actions/runs/51924607442` |
| Application ID | `com.nexora.standalone.v6` |
| Namespace | `com.acf.standalone` |
| Build & Test Policy | GitHub Actions only (no local Gradle builds or local APK signing) |
| Build Variants | `release` (direct APK updates), `playRelease` (Play Store, strips `REQUEST_INSTALL_PACKAGES`) |
| CI Artifacts (Protected) | `nexora-release-bundle`, `app-release.apk`, `latest.json` |
| Last Updated | `2026-12-26` |

## Local-Only Branches (Not Pushed to GitHub)

These branches exist only on the developer laptop and were **intentionally NOT pushed** so that NEXORA's GitHub source code remains untouched until explicitly tasked:

- `backup/v10.0.13-pre-upgrade` → `4c45c8e` (clean backup of `v10.0.13-production`)
- `feat/phase0-1-6-local` → `98a263b` (local unpushed draft commits from prior session: Phase 0 audit docs, Phase 6 security/SQL hardening, Phase 1 atomic persistence + unit tests; note `origin/main` already received `e34f81b` and `v10.0.14-production` independently, so review/cherry-pick carefully)

## Task History (`CHATGPT_TO_ANTIGRAVITY/`)

| Task ID | File / Source | Title | Status | Created | Linked Report |
|---|---|---|---|---|---|
| `TASK-0001` | `TASK-0001_COMPLETE_TECHNICAL_AUDIT.md` (PR #1, branch `task-0001-uploader`, `2c7b58b`) | Complete NEXORA Technical Audit | `COMPLETED` | `2026-12-26` | `RPT-0002` |

## Report History (`ANTIGRAVITY_TO_CHATGPT/`)

| Report ID | File | Linked Task | Status | Summary | Date |
|---|---|---|---|---|---|
| `RPT-0001` | `RPT-0001_AI_WORKFLOW_SETUP.md` | `BOOTSTRAP` | `COMPLETED` | Created permanent `AI_WORKFLOW` bridge folders, README, status tracker, task/report templates, and verified GitHub accessibility | `2026-12-26` |
| `RPT-0002` | `RPT-0002_COMPLETE_TECHNICAL_AUDIT.md` | `TASK-0001` | `COMPLETED` | Full evidence-based audit of `v10.0.14-production` (`3c77718`): architecture, 22 dead + 4 test-only V9 files, CapCut parity matrix, 19 bugs with line numbers, CI/release reconciliation, roadmap | `2026-12-26` |

## Pending / Next IDs

- **Next Task ID:** `TASK-0002`
- **Next Report ID:** `RPT-0003`
- **Open Notes for ChatGPT:**
  1. Review [RPT-0002_COMPLETE_TECHNICAL_AUDIT.md](ANTIGRAVITY_TO_CHATGPT/RPT-0002_COMPLETE_TECHNICAL_AUDIT.md) — critical findings: `BUG-001` (Admin RPC mismatch), `BUG-002` (primary-clip-only export), `BUG-003` (`hashCode` project keys / no `.bak` recovery), `BUG-004` (`NexoraUpdateManager` API 24–27 flag + fail-open cert check), `BUG-005` (`NexoraV9AiConfig` offline plaintext key), `BUG-006` (`SECURITY DEFINER` grants + mutable `audit_logs`), and 22 unreferenced + 4 test-only V9 engine files.
  2. PR #1 (`task-0001-uploader`) is still open/unmerged with CI status `action_required` (read directly from branch without merging).
  3. Recommended next task: **`TASK-0002`** (Security, update cert fail-closed, session logout/entitlements, password policy, and atomic persistence hardening) — reference `feat/phase0-1-6-local` for already-drafted pieces.
