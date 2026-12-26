# NEXORA Release Acceptance Report (`TASK-0010`)

- **Current Live OTA Release:** `v10.0.22-production` (`versionCode 1022`)
  - URL: https://github.com/Sushant122s/NEXORA-Releases/releases/tag/v10.0.22-production
  - CI: https://github.com/Sushant122s/NEXORA/actions/runs/51984120248 (`success`, 3/3 jobs, `9m15s`)
  - `NEXORA.apk`: `85,440,298` bytes
  - SHA-256: `f1f15b0c1da1a1c8977cd6c6289c8b1e6c3fd01e21c24bdb6774775c74bbf606` (`latest.json` + `.sha256` exact match)
- **Next Release Candidate (`v10.0.23-production` / `1023`):** **`PENDING`** *(Phase B+D `67dd58e` + Phase E 3D LUT shader CI verification in progress; do not tag until green!)*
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
