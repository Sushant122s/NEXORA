# NEXORA Application-Wide UI/UX Blueprint (`TASK-0010` Phase D)

## 1. Unified Brand Identity
- **Product:** `NEXORA` — *Precision Mobile Video Studio*
- **Credit:** `Created by Sushant Pandey`
- **Core Palette (Synchronized Across Compose `NexoraTheme` + Java `UiKit`):**
  - Obsidian Background: `#090B10` · AMOLED: `#000000` · Light: `#F8FAFC`
  - Low Surface / Nav: `#10131C` · Card Surface: `#151924` · Input / Raised: `#1C2230`
  - Primary Accent: Cyan `#22D3EE` (Light: `#0891B2`) · Secondary Accent: Violet `#7C3AED`
  - Text Primary: `#F8FAFC` (Light: `#0F172A`) · Secondary: `#94A3B8` (Light: `#475569`)
- **Touch & Motion Accessibility:** `48dp` min button height, explicit `contentDescription` on auth/action controls, `LocalNexoraReducedMotion` zeroing durations when enabled, `stopLiquidWave()` stopping animations in `onPause()` & `buildShell()`.

## 2. Redesigned Auth Experience (`MainActivity.renderAuthScreen`)
- Live version badge (`✦ NEXORA STUDIO • v<installed>`) from `PackageManager`
- Smooth Obsidian → Violet → Cyan animated hero card
- Segmented 3-tab switcher (`Sign In` · `Sign Up` · `Reset`)
- Consistent cyan-tinted `Show password` toggle across all 3 auth flows
- Inline empty-field validation + aligned `8+ chars, letter + number + symbol` hint + numeric OTP keypad
- Clean `Continue Offline (Free Video & Photo Studio)` path preserved

## 3. Screen Coverage Status
| Area | Theme Aligned | Status |
|---|---|---|
| Login / Signup / Forgot Password | Yes (Obsidian/Cyan + Light) | Redesigned in `67dd58e` |
| Main Home / Studios / AI Chat / Library / Profile / Admin / Billing | Yes (`UiKit` tokens + spinner fix) | Aligned in `67dd58e` |
| V9/V10 Home Hub (`Edit`/`Templates`/`AI Lab`/`Projects`/`Me`) | Yes (Dark / AMOLED / Light) | Active + `FX 450` card |
| Onboarding & Offline Help | Yes (`MaterialTheme.colorScheme`) | Active (`TASK-0009` M1) |
| Video Editor & `FX 450` + `.cube` LUT Dialog | Yes (`MaterialTheme.colorScheme` / Obsidian) | Active + GL shader wired |
| Diagnostics & Safe Recovery | Yes | Active |
