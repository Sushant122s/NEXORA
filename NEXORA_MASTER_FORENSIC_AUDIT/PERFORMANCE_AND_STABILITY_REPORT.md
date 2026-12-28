# 11 — Performance & Stability Report

**Device:** Vivo T2 Pro 5G (`V2321`, Android `15`, `7.25 GB` RAM, `84 GB` free)  
**App:** `com.nexora.standalone.v6` `v10.0.25-production` (`1025`, Release build)

## Real ADB Measurements

| Metric | Measured Value | Assessment |
|---|---|---|
| **Cold Start** (`am start -W -S`) | **`TotalTime: 572 ms`**, `WaitTime: 590 ms` | **GOOD** (sub-600ms; far faster than the ~6s black screen observed in earlier video on older build) |
| **Hot/Warm Start** (`HOME → Resume`) | **`TotalTime: 122 ms`**, `WaitTime: 135 ms` | **EXCELLENT** |
| **Memory — TOTAL PSS** | **`149,520 KB` (`146.0 MB`)** | Reasonable for Chromium-free Media3/Chaquopy app |
| **Memory — TOTAL RSS** | **`277,496 KB` (`271.0 MB`)** | Normal |
| **Memory — Native Heap** | `19,672 KB` (`19.2 MB` dirty) | Low |
| **Memory — Dalvik Heap** | `5,960 KB` (`5.8 MB` dirty) | Very low |
| **Memory — Graphics** | **`94,232 KB` (`92.0 MB`)** | **High for Home screen!** Likely animated cosmic hero gradient (`startLiquidWave` `ValueAnimator` in `UiKit.java`) + HW surfaces |
| **View Count (`MainActivity`)** | `39` Views, `1` Activity, `6` AppContexts, `0` WebViews | Clean |
| **Frame Timing (`gfxinfo`)** | `247` frames, **`5` janky (`2.02%`)**, p50=`22ms`, p90=`27ms`, p95=`29ms`, **p99=`93ms`**, missed vsync=`3` | Minor p99 spike (worth trimming `ValueAnimator` redraws on Home) |
| **Host Laptop RAM (Audit)** | `3.92 GB` total, **`0.37 GB` free** | Audit kept strictly read-only (no heavy Gradle builds) |

## Architectural Performance Risks

1. **Continuous `ValueAnimator` gradient redraws** on `MainActivity` Home (`UiKit.startLiquidWave`).
2. **Decoder concurrency cap (`<= 2`)** properly respected when PIP + A/B overlap occur (prevents MediaCodec exhaustion on mid-range SoCs).
3. **`NexoraV9ExportEngine.kt`** & **`MainActivity.java`** size makes profiling/maintenance harder.
4. **Measurement Limitations:** Export duration, thermal throttling, seek latency under 4K/VFR clips, and long-timeline Compose recomposition counts were **NOT TESTED** in this read-only pass.
