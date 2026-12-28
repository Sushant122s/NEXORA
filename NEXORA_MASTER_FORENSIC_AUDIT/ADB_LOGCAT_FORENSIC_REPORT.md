# 10 â€” ADB & Logcat Forensic Report

**Device:** Vivo T2 Pro 5G (`V2321`, Android `15` / API `35`, serial `<REDACTED_DEVICE_SERIAL>`)  
**App Tested:** `com.nexora.standalone.v6` `v10.0.25-production` (`versionCode=1025`)

## Live Logcat Capture (Around Cold Start + Warm Resume)

- `10:36:47.153 I/a.standalone.v6(25010): Duplicate interns in the .data.img.rel.ro section ... base.odex` *(normal ART warning)*
- `10:36:47.194 E/a.standalone.v6(25010): BBinder_init Processname com.nexora.standalone.v6` *(harmless Vivo framework log)*
- `10:36:47.597 I/ActivityTaskManager(1566): Displayed com.nexora.standalone.v6/com.acf.standalone.MainActivity for user 0: +572ms`
- **`0` fatal exceptions (`FATAL EXCEPTION`), `0` ANRs (`ANR in`), `0` `MediaCodec` errors, `0` `SecurityException` during launch/resume.**

## Android Dropbox Historical Crash Audit (`dumpsys dropbox`)

- **Total `Package: com.nexora.standalone.v6` entries:** **`14`** â€” **ALL `14` are from old `v1000 (10.0.0-production)`** (`2026-12-24` to `2026-12-25`!).
- **Dropbox timestamps:**
  - `2026-12-24 11:37:26`, `11:37:34`, `11:37:41` (`data_app_crash`)
  - `2026-12-24 17:56:46`, `17:56:54`, `17:57:25`, `18:08:04` (`data_app_crash`)
  - `2026-12-25 06:28:07` (`data_app_crash`)
- **`v10.0.25-production` (`versionCode=1025`) crashes / ANRs:** **`0` recorded.**

## Package Manager / Permission Diagnostics

- `CAMERA`: **`granted=false`** (declared in Manifest) while `cmd package resolve-activity -a android.media.action.VIDEO_CAPTURE` resolves `com.android.camera/com.android.camera.VideoCamera`.
- `RECORD_AUDIO`: **`granted=false`**
- `READ_MEDIA_VIDEO` / `IMAGES` / `AUDIO` / `VISUAL_USER_SELECTED`: **`granted=false`**

## Limitations

- Interactive logcat during multi-clip editing, FFmpeg reverse, transition shader export, and camera tap was **not** captured (no destructive taps / personal media touched).
