# NEXORA In-App Update System Report
- **Metadata Endpoint:** `https://raw.githubusercontent.com/Sushant122s/NEXORA-Releases/main/latest.json`
- **Core Engine:** `app/src/main/java/com/acf/standalone/v9/engine/NexoraUpdateManager.kt`
- **UI Components:** `app/src/main/java/com/acf/standalone/v9/ui/NexoraUpdateSection.kt`
- **Settings Persistence:** `NexoraV9AppSettings.kt` (`autoUpdateCheck` default `true`, `lastUpdateCheckMs`)
- **Home Hub Integration:** `NexoraUpdateBannerHost()` (top banner) & `NexoraUpdateSettingsCard()` (Settings tab)
- **Permissions:** `REQUEST_INSTALL_PACKAGES` added to `AndroidManifest.xml`
- **Security Checks:** HTTPS download, progress tracking, SHA-256 verification, package ID validation, `FileProvider` install prompt (no silent install).
- **Play Store Readiness:** Direct APK updater can be switched off in favor of Play In-App Updates for Play Store flavors.
