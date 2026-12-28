# 01 â€” Device & APK Verification

**Audit Date:** 2026-12-28 (`+05:30`)  
**Mode:** Strictly read-only diagnosis (no uninstall, no data clear, no source edits)

## Connected Physical Device (`adb devices -l`)

| Field | Verified Value |
|---|---|
| Serial | `<REDACTED_DEVICE_SERIAL>` (`device`, authorized) |
| Manufacturer / Model | `vivo` / `V2321` (`V2321T`, Vivo T2 Pro 5G) |
| Android Version / SDK | Android **`15`** / API **`35`** |
| CPU ABI | `arm64-v8a` |
| Screen | `1080Ã—2400`, physical density `440`, override density `396` |
| RAM (`/proc/meminfo`) | `MemTotal: 7,601,440 kB` (~`7.25 GB`), `MemAvailable: 1,612,524 kB` (~`1.54 GB`), `Cached: 1,721,224 kB` |
| Storage (`df -h /data`) | `226G` total, `142G` used, **`84G` free** (`63%`) |

## Hardware Media Codecs Verified (`dumpsys media.player`)

- **Decoders:** `c2.mtk.avc.decoder`, `c2.mtk.hevc.decoder`, `c2.mtk.vp9.decoder` (+ `.secure` variants), SW fallbacks `c2.android.{avc,hevc,vorbis,amrnb,amrwb,flac}.decoder`, Vivo audio decoders (`adpcm`, `alac`, `ape`, `dsd`, `flac`, `alaw`).
- **Encoders:** `c2.mtk.avc.encoder`, `c2.mtk.hevc.encoder`, `c2.mtk.heif.encoder`, SW fallbacks `c2.android.{avc,hevc,av1,aac,opus,flac,amrnb,amrwb,h263}.encoder`.

## Installed APK vs. Repository Baseline

| Field | Installed on Phone (`dumpsys package`) | Repo `main` (`app/build.gradle`) | Match? |
|---|---|---|---|
| Package Name | `com.nexora.standalone.v6` | `com.nexora.standalone.v6` | **MATCH** |
| `versionCode` | **`1025`** | **`1025`** | **MATCH** |
| `versionName` | **`10.0.25-production`** | **`10.0.25-production`** | **MATCH** |
| Build Type | **Release** (`flags=[ HAS_CODE ALLOW_CLEAR_USER_DATA LARGE_HEAP ]`, NO `DEBUGGABLE`) | Release (GitHub Actions `52178048031`) | **MATCH** |
| `minSdk` / `targetSdk` | `24` / `34` | `24` / `34` (compileSdk `34`) | **MATCH** |
| First Install / Last Update | `2026-12-25 20:55:14` / `2026-12-28 03:44:10` | OTA published `2026-12-27T22:13:05Z` | **MATCH** |
| Git Branch / HEAD | â€” | `main` @ `5d22e28b8cc1e735b5dfe30675d84748b27decdb` | **Verified** |

## Runtime Permissions State (`User 0`)

| Permission | Declared in Manifest | Granted on Device | Impact |
|---|---|---|---|
| `INTERNET` | Yes | **`granted=true`** | Network/Supabase/Updater OK |
| `ACCESS_NETWORK_STATE` | Yes | **`granted=true`** | OK |
| `REQUEST_INSTALL_PACKAGES` | Yes | App-op managed | Prompted on first OTA install |
| `CAMERA` | Yes (`L5`) | **`granted=false`** | **ROOT CAUSE of `"No camera app found"` bug** (`ACTION_VIDEO_CAPTURE` throws `SecurityException`!) |
| `RECORD_AUDIO` | Yes (`L6`) | **`granted=false`** | Blocks voice-over until granted at runtime |
| `READ_MEDIA_VIDEO` / `IMAGES` / `AUDIO` / `VISUAL_USER_SELECTED` | Yes (`L7â€“10`) | **`granted=false`** | SAF `OpenDocument` still works; direct MediaStore queries need runtime grant |

## Camera Intent Handler Check

`adb shell cmd package resolve-activity -a android.media.action.VIDEO_CAPTURE` â†’ **RESOLVES** to **`com.android.camera/com.android.camera.VideoCamera`** (`enabled=true`, `exported=true`). The camera app IS present!

## Live Home Screen UI Evidence (`uiautomator dump`)

Confirmed live on `v10.0.25-production`: `âœ¦ NEXORA ADMIN â€¢ LIFETIME â€¢ Active`, `Hello, @<owner_handle>`, `Credits: 0 â€¢ 83.77 GB Free`, **`App Version & Updates â€” v10.0.25-production (1025) â€¢ Tap to check updates`** (TASK-0015 global updater live!).

**Confidence:** High (100% live ADB output).
