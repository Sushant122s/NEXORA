# NEXORA — Google Play Store Upload Checklist

Existing direct APK updates use `release` buildType.
Google Play uploads use the `playRelease` buildType (auto-strips `REQUEST_INSTALL_PACKAGES`).

When ready to publish on Google Play:
1. Switch `Sushant122s/NEXORA` repository visibility back to **Private**.
2. Confirm final `applicationId` in `app/build.gradle` (`com.nexora.standalone.v6`). Do not change it after first upload.
3. Bump `compileSdk` and `targetSdk` to the current Google Play requirement (35+ if required at upload time).
4. Verify `app/proguard-rules.pro` keeps Media3, Chaquopy, and Compose release classes intact.
5. Build signed App Bundle (`.aab`) in CI or with release keystore env vars: `./gradlew :app:bundlePlayRelease`
6. Upload `app/build/outputs/bundle/playRelease/app-playRelease.aab` to Google Play Console (Internal Testing first).
