# 05 — Effects, Animations & Transitions (450-Preset Audit)

## Exact Inventory Verification (Automated Source Scan)

| Category | Base File | Extended File | Base Count | Extended Count | Total | Unique IDs | Duplicates |
|---|---|---|---:|---:|---:|---:|---:|
| **FX Presets** | `NexoraV9AnimAndFxCatalog.kt` | `NexoraV9FxExtended150.kt` | `50` | `100` | **`150`** | **`150`** | **`0`** |
| **Animations** (In/Out/Combo) | `NexoraV9AnimAndFxCatalog.kt` | `NexoraV9AnimExtended150.kt` | `54` | `96` | **`150`** | **`150`** | **`0`** |
| **Transitions** | `NexoraV9TransitionCatalog.kt` | `NexoraV9TransitionExtended150.kt` | `50` | `100` | **`150`** | **`150`** | **`0`** |
| **TOTAL** | — | — | `154` | `296` | **`450`** | **`450`** | **`0`** |

*(Cross-verified by `NexoraTask0011FullCatalogTest`: `4/4` passed in JVM unit tests.)*

## Why the Earlier Video Said "Effects Showed 8" (Confirmed Root Cause)

- **Timeline `EFFECT_PICKER` sheet (`NexoraTracksAndSheetsStep3.kt:664–686`)** iterates over the **legacy enum `EffectPreset.values()`** (`NexoraEditorState.kt:176`), which has ONLY **`10`** presets (`SHAKE`, `GLITCH`, `VHS_RETRO`, `NEON_GLOW`, `VIGNETTE`, `BLUR_SOFT`, `FLASH_PULSE`, `CINEMA_BARS`, `SEPIA_FILM`, `COOL_CYBER`)!
- Only `~8` fit horizontally on screen without scrolling, making it look like the app only had `8` effects.
- The real **150-preset FX / 150-Anim / 150-Transition catalog** lives in `NexoraProCatalogBrowserDialog` (opened from Home/Create → Creative Library or Editor TopBar **FX** button).

## Real Rendering vs. Preview Parity Breakdown

| Pipeline Stage | FX (150) | Animations (150) | Transitions (150) |
|---|---|---|---|
| Exact ID Persistence | Yes (`ClipProExtras` / `NexoraExtrasPersistence`) | Yes (`proInAnimId`/`proOutAnimId`/`proComboAnimId`) | Yes (`proOutTransitionId`) |
| Preview Rendering | **ColorMatrix** (`NexoraLiveFxColorMatrix`) via `RenderEffect` (API 31+, works on Vivo Android 15!) + lightweight `Canvas` overlays (`NexoraLiveFxPreviewOverlay`). **Gap:** API 24–30 `TextureView` lacks `RenderEffect` color filter! | Full transform evaluation (`alpha`, `zoom`, `rotDeg`, `txPx`, `tyPx`) via `evaluateCombinedAnimations` | Live frame evaluation (`NexoraABTransitionPlanner.evaluateOutgoing/Incoming`) |
| Export Rendering | `NexoraV9CompositeGlEffect` (20-channel GLES 2.0 shader) + `NexoraCubeLutGlEffect` | Exported transform/alpha/matrix | Dual-sequence A/B cross-dissolve + `NexoraTransitionShaderEffect` (fallback telemetry tracked!) |
| Thumbnails (`NexoraPresetPreviewThumbnail.kt`) | **Synthetic Compose `Canvas`** computed from real `ColorMatrix` + overlay math (NOT real video-frame thumbnails) | **Synthetic motion-path `Canvas`** from `evaluateAnimation` | **Synthetic A→B `Canvas`** from `evaluate(id, 0.35f)` |

## Duplicate Formula Caveat

- `NexoraProCatalogEngineBridge.isLegacySharedFormulaTransition(id)` explicitly notes `"fade"` and `"dissolve"` share the same math inside `NexoraV9TransitionCatalog`.

**Confidence:** High (source + unit tests). Physical GPU shader visual parity on Vivo T2 Pro 5G pending real export test.
