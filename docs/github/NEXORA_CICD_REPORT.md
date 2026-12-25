# NEXORA CI/CD Report
- **Workflow File:** `.github/workflows/android-ci.yml`
- **Triggers:** Push (`main`, `development`, tags `v*`), Pull Requests (`main`, `development`), Manual (`workflow_dispatch`)
- **Environment:** `ubuntu-latest`, JDK 21 (Temurin), Python 3.13 (required by Chaquopy), Gradle 8.9
- **Jobs:**
  1. `build-and-test`: Runs `:app:testDebugUnitTest` and `:app:assembleDebug`, uploads `nexora-debug-apk` artifact (14 days retention).
  2. `release-build`: Runs on `v*` tags or manual trigger when signing secrets (`NEXORA_KEYSTORE_BASE64`, `NEXORA_STORE_PASS`, `NEXORA_KEY_PASS`) are present. Generates signed APK, AAB, `NEXORA-release.sha256`, and `latest.json`.
- **Verified Green Run:** Commit `9bc05f4` passed on both `development` (4m14s) and `main` (5m30s).
