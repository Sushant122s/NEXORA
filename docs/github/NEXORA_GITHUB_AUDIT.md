# NEXORA GitHub Environment Audit
- **Project Path:** `~/NEXORA_BUILD`
- **Host:** Termux on Android (`aarch64`), ~83 GB free storage
- **Tools:** Git `2.54.0`, GitHub CLI `gh 2.95.0`, OpenSSH, OpenJDK `21.0.11`, Gradle `8.9`, AGP `8.7.3`, Kotlin `2.0.21`, `aapt2`
- **App Identity:** `com.nexora.standalone.v6` | `versionCode 1000` | `versionName 10.0.0-production`
- **SDK:** `minSdk 24`, `compileSdk 34`, `targetSdk 34`
- **Signing:** `~/.nexora_keys/nexora_v81_release.jks` (alias `nexora_release`, env vars `NEXORA_STORE_FILE`, `NEXORA_STORE_PASS`, `NEXORA_KEY_PASS`)
- **Existing FileProvider:** `com.nexora.standalone.v6.mediaprovider` (`res/xml/file_paths.xml`)
