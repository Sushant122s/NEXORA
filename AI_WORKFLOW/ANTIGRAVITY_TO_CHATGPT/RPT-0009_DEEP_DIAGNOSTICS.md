# RPT-0009: Deep Diagnostics, Forensic Project Analysis & Recovery Audit (`v10.0.21-production`)

- **Report ID:** `RPT-0009`
- **Linked Task ID:** `TASK-0008` (PR #9 — **MERGED** at `ea9b288`)
- **Executed By:** Antigravity
- **Date:** `2026-12-26`
- **Final Status:** `COMPLETED` *(Device-side inspection of the user's actual `nexora_v9_projects/` files is `NOT RUN`; see Section 1 & 7)*
- **Branch:** `main`
- **Implementation Commits:** `cf4ceb9` (forensics engine, per-file checks, reports, UI, atomic versioned extras, draft filter, tests), `b9318da` (`org.json` `at N [character C line L]` parser fix)
- **Release Bump Commit / Tag:** `84071eb` / `v10.0.21-production` (`versionCode 1021`)
- **Failed First CI Attempt (Fixed):** https://github.com/Sushant122s/NEXORA/actions/runs/51960716956 (`org.json:20240303` error-format mismatch caught by unit test, fixed in `b9318da`)
- **Green Implementation CI Run:** https://github.com/Sushant122s/NEXORA/actions/runs/51961019361 (`success`, `4m56s`)
- **Release CI Run:** https://github.com/Sushant122s/NEXORA/actions/runs/51961661478 (`success`, all 3 jobs)
- **Published OTA Release:** https://github.com/Sushant122s/NEXORA-Releases/releases/tag/v10.0.21-production

---

## 1. Investigation of `SCN-29FC13CF` (`10 total / 5 corrupt / 8 legacy V1`)

### Confirmed Code-Level Root Cause (Misclassification + Real Persistence Hardening Gaps)
1. **Shared Directory, Different Schemas (`NexoraExtrasPersistence.kt:19-20`):**
   - Both `NexoraProjectPersistence` (`proj_<hash>.json`, schema `v2`, has `"clips"`) **and** `NexoraExtrasPersistence` (`extras_<hash>.json`, has `"clipExtras"`, `"tracks"`, `"stickers"`, `"strokes"` — **no `"version"` and no `"clips"`**) write into `filesDir/nexora_v9_projects/`.
2. **Coarse Scanner Bug in `v10.0.20` (`NexoraDiagnosticRegistry.kt:397-405`):**
   - The previous `H_PROJECT_JSON_INTEGRITY` check scanned **every** `*.json` file in `nexora_v9_projects/` and required `obj.has("clips")`, while defaulting missing `"version"` to `1`.
   - Therefore, **every companion `extras_*.json` file was falsely flagged as BOTH "corrupt" AND "legacy V1"!** (A directory with 5 `proj_*.json` + 5 `extras_*.json`, where 3 `proj_*.json` are v1, produces the exact counts `total=10, corrupt=5, legacyV1=8`!)
3. **Additional Real Bugs Found & Fixed:**
   - `NexoraExtrasPersistence.kt:20` used `extras_${abs(projectKey.hashCode())}.json` (collision + `Int.MIN_VALUE` risk) and `writeText(...)` (non-atomic, no `.bak` backup, no `"version"` field).
   - `NexoraProjectManagerTools.kt:55` (`NexoraProjectDraftManager.listDrafts`) listed `extras_*.json` files as 0-clip drafts alongside real `proj_*.json` drafts.

### Honest Device Verification Note
- Because the actual `filesDir/nexora_v9_projects/` files reside only on the user's phone (`vivo V2321`, SDK 35), we **did NOT inspect the phone's 10 files directly** and do **NOT** claim all 5 flagged files are guaranteed clean. Updating to **`v10.0.21-production`** and running **RUN FULL SYSTEM SCAN** will produce an **exact per-file forensic report** (filename, relative path, SHA-256, schema, parse line/col/offset, `.bak` recovery status, and missing media refs) for every single file on the device!

---

## 2. Exact Files Modified (`cf4ceb9`, `b9318da`, `84071eb`)
| Action | Path | Notes |
|---|---|---|
| `ADDED` | `app/src/main/java/com/acf/standalone/v9/diagnostics/NexoraProjectForensics.kt` | Pure-JVM read-only forensic analyzer: classifies `proj_*` vs `extras_*` vs `unknown`, SHA-256 hashing, exact JSON parse error (`line`, `column`, `charOffset`, `likelyTruncated` for both Android & JVM `org.json` formats), missing/invalid/empty/duplicate ID checks, media ref readability, independent `.bak` recovery report, in-memory V1→V2 migration simulator (never modifies original files!) |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/diagnostics/NexoraDiagnosticModels.kt` | Added `relativePath`, `limitation`, `userImpact`, `details` map to `NexoraDiagnosticResult`; added `forensicAudit` to `NexoraScanSummary` |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/diagnostics/NexoraDiagnosticCoordinator.kt` | Added optional `forensicProvider` attaching `ProjectDirectoryForensicAudit` directly into every scan summary |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/diagnostics/NexoraDiagnosticRegistry.kt` | Replaced coarse `H_PROJECT_JSON_INTEGRITY` with `H_PROJECT_MIGRATION_AUDIT` + individual per-file `H_FILE_<name>` checks (capped at 50 files) with full forensic details |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/diagnostics/NexoraDiagnosticReportExporter.kt` | Added Project Files & V1→V2 Migration Forensic Audit, per-file details, Risk Ranking & Recommended Fix Sequence, `relativePath`/`limitation`/`userImpact`/`details` to both redacted MD/TXT and JSON exports |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/diagnostics/NexoraDiagnosticScreen.kt` | Added **Project Files & Recovery Audit** summary card + expanded in-app detail rows showing `Path`, `Impact`, `Limitation`, and all forensic `details` key-value fields |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/ui/NexoraExtrasPersistence.kt` | Upgraded to `NexoraAtomicFile` (`fsync` + `.bak` recovery), SHA-256 filename with legacy fallback, and `"version": 1` |
| `MODIFIED` | `app/src/main/java/com/acf/standalone/v9/ui/NexoraProjectManagerTools.kt` | Filtered `listDrafts()` to `proj_*.json` so `extras_*.json` no longer appear as 0-clip drafts |
| `ADDED` | `app/src/test/java/com/acf/standalone/v9/diagnostics/NexoraTask0008ForensicsTest.kt` | 6 unit tests using synthetic temp dirs: `proj_*` vs `extras_*`, exact line/col/offset & truncation, missing/invalid/empty/duplicate/missing-media, non-mutating V1→V2 migration sim, `.bak` valid/corrupt/unsupported statuses, redacted MD/JSON forensic reports |
| `MODIFIED` | `app/build.gradle` (`84071eb`) | Bumped `versionCode 1020 -> 1021`, `versionName '10.0.20-production' -> '10.0.21-production'` |

---

## 3. Verification, CI, Lint & OTA Release (`v10.0.21-production`)
| Check | Run / Job | Result | Evidence |
|---|---|---|---|
| Static brace/paren balance (9 files, char-literal aware) | Local Python | `PASS` | All 9 files `brace=0 paren=0` |
| First CI attempt (`cf4ceb9`) | `51960716956` (`1m55s`) | `failure` | Caught `org.json:20240303` `'at N [character C line L]'` format mismatch in `NexoraTask0008ForensicsTest` |
| Green Implementation CI (`b9318da`) | `51961019361` (`4m56s`) | `success` | https://github.com/Sushant122s/NEXORA/actions/runs/51961019361 |
| CI Diagnostics (`nexora-ci-diagnostics.json`) | `51961019361` | `PASS` | **`279 errors (0 NewApi!), 253 warnings`** (zero new errors/warnings!) |
| `v10.0.21-production` — `Debug Build & Unit Tests` | `160656077616` (`3m38s`) | `success` | https://github.com/Sushant122s/NEXORA/actions/runs/51961661478/job/160656077616 |
| `v10.0.21-production` — `Signed Release APK & AAB` | `160657457908` (`4m45s`) | `success` | https://github.com/Sushant122s/NEXORA/actions/runs/51961661478/job/160657457908 |
| `v10.0.21-production` — `Auto Publish to NEXORA-Releases` | `160659205468` (`34s`) | `success` | https://github.com/Sushant122s/NEXORA/actions/runs/51961661478/job/160659205468 |
| Real Android device testing (`vivo V2321`, SDK 35) | Device | **`NOT RUN`** | Update via **Check for Update**, run **Smart Bug Detector → RUN FULL SYSTEM SCAN**, and share report to confirm all 10 files |

- **Published Release URL:** https://github.com/Sushant122s/NEXORA-Releases/releases/tag/v10.0.21-production (`2026-12-26T14:41:22Z`)
- **APK Asset:** `NEXORA.apk` (`85,365,214` bytes; **+21.1 KB** vs `v10.0.20-production`)
- **SHA-256 (`latest.json` === `NEXORA-release.sha256`):** `0b2893df6f9a5092b634a54917ecae8ab853ed53d7411287bbe4c6fb4c17eae2`
- **Live `latest.json`:**
```json
{
  "versionCode": 1021,
  "versionName": "10.0.21-production",
  "apkUrl": "https://github.com/Sushant122s/NEXORA-Releases/releases/latest/download/NEXORA.apk",
  "sha256": "0b2893df6f9a5092b634a54917ecae8ab853ed53d7411287bbe4c6fb4c17eae2",
  "notes": "NEXORA 10.0.21-production release"
}
```

---

## 4. Safety Guarantees & Next Recommended `TASK-0009`
- **Non-destructive:** Forensic scanner & V1→V2 migration simulator are strictly read-only on original files; `.bak` recovery is report-only and never auto-overwrites projects.
- **No secrets / no DB changes:** All reports redact keys, tokens, emails, and private URI paths; no Supabase migrations executed.
- **Recommended `TASK-0009`:**
  1. Triage the **actual** `v10.0.21-production` on-device forensic report from `vivo V2321` (confirm whether all 5 flagged files were `extras_*.json` or if any real `proj_*.json` file needs user-confirmed `.bak` recovery).
  2. Add user-confirmed **Safe Restore from Backup** dialog (only when `BACKUP_VALID_RECOVERABLE`) with pre-restore snapshot copy.
  3. Complete remaining pro-editor UI hookups (independent per-PIP sheet controls, silence-removal UI, `.cube` LUT picker) and address `UnsafeOptInUsageError` / `targetSdk 35` readiness.
