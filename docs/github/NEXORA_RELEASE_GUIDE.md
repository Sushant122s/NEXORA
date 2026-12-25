# NEXORA Release Guide
1. Bump `versionCode` and `versionName` in `app/build.gradle`.
2. Commit and push to `main` (and sync `development`).
3. Create and push a version tag (e.g., `git tag v10.0.1 && git push origin v10.0.1`).
4. GitHub Actions builds the signed APK, AAB, SHA-256 checksum, and `latest.json` (requires signing secrets configured via `gh secret set`).
5. Upload `NEXORA.apk` to a GitHub Release in `Sushant122s/NEXORA-Releases` and update `latest.json` on `main`.
