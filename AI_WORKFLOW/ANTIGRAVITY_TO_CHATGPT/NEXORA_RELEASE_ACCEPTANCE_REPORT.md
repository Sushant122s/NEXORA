# NEXORA Release Acceptance Report (`TASK-0010`)

- **Current Live OTA Release:** `v10.0.23-production` (`versionCode 1023`)
  - URL: https://github.com/Sushant122s/NEXORA-Releases/releases/tag/v10.0.23-production
  - CI: https://github.com/Sushant122s/NEXORA/actions/runs/51989667098 (`success`, **3/3 jobs**, `9m03s`, **`errorCount: 0`**, **`newApiErrors: 0`**, `warningCount: 255`)
  - `NEXORA.apk`: `85,443,598` bytes
  - SHA-256: `4f31d0bf0890133b4755e8945bf043016745e28a67f2d7d7b09ec4b1c302fad6` (`latest.json` + `.sha256` exact match)
- **Prior Baseline:** `v10.0.22-production` (`versionCode 1022`, `85,440,298` bytes, SHA-256 `f1f15b0c1da1a1c8977cd6c6289c8b1e6c3fd01e21c24bdb6774775c74bbf606`)
- **Protected Infrastructure:**
  - `release` (direct APK OTA) & `playRelease` (Play Store) variants: **INTACT**
  - `applicationId` (`com.nexora.standalone.v6`) & `namespace` (`com.acf.standalone`): **UNCHANGED**
  - CI artifact names (`nexora-release-bundle`, `app-release.apk`, `latest.json`): **UNCHANGED**
  - Signing keystore & credentials: **PROTECTED (never committed)**
  - Unrelated open PRs #2 & #4: **UNTOUCHED**
- **Explicit Acceptance Exceptions:**
  - Physical device QA (`vivo V2321` / SDK 35): **`NOT RUN`**
  - External native CVE feed match: **`NOT RUN`**
  - Production Supabase migration & real billing activation: **INTENTIONALLY DEFERRED**
  - Remaining feature backlog: A/B overlap cross-dissolve, Roll/Slip/Slide/Lift/Extract edits, full Bezier graph editor UI, ASS subtitles, proxy/render cache, 91 empty-catch cleanups.
