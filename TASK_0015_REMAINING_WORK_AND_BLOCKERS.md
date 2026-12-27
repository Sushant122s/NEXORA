# TASK-0015 — Remaining Work & Blockers

**Date:** 2026-12-28 (`+05:30`)  
**Branch:** `feat/task-0015-redesign`

---

## 1. High-Priority Verification / Blockers

| ID | Priority | Status | Item & Next Step |
|---|---|---|---|
| `T15-R01` | **P1** | **BLOCKED (Device Offline)** | Physical QA on **Vivo T2 Pro 5G (Android 15, 8 GB RAM)** — connect device via USB, approve ADB prompt, install Debug APK, verify Home/Create/Projects/AI Lab/Me, Light/AMOLED/Dark themes, Passport, global update flow, export & MP4 playback. |
| `T15-R02` | **P1** | **NOT RUN (CI Pending)** | Push `feat/task-0015-redesign` to GitHub (after owner approval) and confirm GitHub Actions CI passes `testDebugUnitTest`, `assembleDebug`, and `lintDebug` with **`0` errors** post-`LaunchedEffect` fix (and generate fresh Debug APK SHA-256). |
| `T15-R03` | **P1** | **OWNER APPROVAL REQUIRED** | **Live Supabase Security Advisor findings (`zkpcrmrdlliirjjilsxd`):** `9` `SECURITY DEFINER` RPCs executable by `anon` (incl. admin RPCs), `3` mutable `search_path` functions, leaked password protection disabled, `17` `auth_rls_initplan` policies, `7` overlapping permissive policies, `5` unindexed FKs. Review & apply hardened migration only after explicit owner approval. |

## 2. Architecture & Feature Backlog

| ID | Priority | Status | Item & Notes |
|---|---|---|---|
| `T15-R04` | **P2** | **PARTIAL** | Full `MainActivity.java` (`3,535` lines) Compose migration: Auth, Admin, AI Chat, Photo Pro, Voice Studio, Cloud Gen remain in legacy View shell (deliberately kept intact for stability while syncing theme & global updates). |
| `T15-R05` | **P2** | **PARTIAL** | Live GLES preview parity for `filmGrain`, `filmScratches`, `pixelate`, `comicMode`, `kaleidoscope`, and API 24–30 `TextureView` color matrix (`TASK-0014` `T14-R03`). |
| `T15-R06` | **P2** | **PARTIAL** | Simultaneous A/B overlap while a video PIP is active (safely falls back to sequential shader transitions to cap decoders `<= 2`). |
| `T15-R07` | **P2** | **PARTIAL** | Full draggable Bezier keyframe curve graph editor in V9 Compose (`NexoraKeyframeEngine` currently exposes 4 easing modes + 150 catalog IDs). |
| `T15-R08` | **P3** | **MISSING** | Roll / Slip / Slide / Lift / Extract edits, nested/compound clips, ASS timeline subtitles, proxy workflow/render cache. |
| `T15-R09` | **P3** | **BLOCKED (Native Binary)** | Offline Whisper auto-captions (`libwhisper.so` + `ggml-tiny.bin`/`ggml-base.bin` not bundled). |
| `T15-R10` | **P3** | **PARTIAL** | Remaining `227` Android Lint warnings (mostly `SetTextI18n` pending `strings.xml` i18n migration). |
| `T15-R11` | **P3** | **PARTIAL** | Enable Gradle dependency lockfile (`gradle.lockfile`) so `osv-scanner` can scan JVM/Android dependencies automatically (currently reports `No package sources found`). |
| `T15-R12` | **P3** | **NOT IMPLEMENTED** | AI Video Generation, AI Object Tracking, True AI Optical Flow (honestly labeled `Not Yet Supported` in `AI Lab` & `NexoraCapabilityRegistry`). |
| `T15-R13` | Info | **OPEN** | Release signing keystore (`nexora_v81_release.jks`) absent locally; signed releases continue via GitHub Actions CI/CD only after all gates pass. |
| `T15-R14` | Info | **OPEN** | Pre-existing open PRs #2 (`task-0002-uploader`) and #4 (`task-0004-uploader`) on GitHub left untouched. |
