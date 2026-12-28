# 15 — Prioritized Repair Master Roadmap

*Diagnosis only — no repairs started yet. Execute phase-by-phase with focused branches, unit tests, CI green, and physical Vivo T2 Pro 5G verification.*

## Sprint 1 — High-Impact P1 Fixes (Small, Safe, Huge UX Win)
1. **`BUG-F01` Camera Permission Fix:** Request `Manifest.permission.CAMERA` properly before launching `ACTION_VIDEO_CAPTURE` in `NexoraV9HomeHub.kt`; separate `SecurityException` vs `ActivityNotFoundException` toast messages.
2. **`BUG-F02` Microphone Permission Fix:** Request `RECORD_AUDIO` cleanly before voice-over recording with clear retry / Settings flow.
3. **`BUG-F03` Preview Aspect Lock:** Keep editor preview container locked to project `aspect.ratio` instead of jumping per clip `cropRatio`.
4. **`BUG-F04` Supabase Security Hardening (Owner Approval Required):** Review and apply SQL migration revoking `anon` `EXECUTE` on admin/privileged `SECURITY DEFINER` RPCs, setting explicit `search_path = public`, enabling HaveIBeenPwned protection, and wrapping `auth.uid()` in `(select auth.uid())`.

## Sprint 2 — P2 Consistency, Honesty & Data Safety
5. **`BUG-F05` Rename `"Optical flow interpolation pending"` → `"Bitrate+ (+10% quality)"`** in `NexoraCapCutParityBatchE.kt`.
6. **`BUG-F06` Connect `EFFECT_PICKER` → 150-FX `NexoraProCatalogBrowserDialog`.**
7. **`BUG-F07` Zero-Dependency Markdown Renderer** in `MainActivity.java:renderAiChatScreen()`.
8. **`BUG-F08` Unify `Your Files` Library** with V9 drafts (`NexoraProjectDraftManager`) + exports.
9. **`BUG-F09` + `BUG-F10` Atomic Draft Rename/Duplicate & JSON `recentDrafts`** (eliminating `|`-delimiter fragility & silent 12-item cap).
10. **`BUG-F11` Replace top silent `catch {}` blocks** in `NexoraV9HomeHub.kt`, `NexoraEditorScreen.kt`, and `NexoraAudioTrackEngine.kt` with redacted `NexoraBugDetector.crumb`.

## Sprint 3 — Physical Export QA & Performance Polish (P3)
11. **Controlled Physical Test Suite on Vivo T2 Pro 5G:** Import portrait + landscape + VFR test clips → verify split, trim, ripple, undo/redo, 150 FX/Anim/Tr, `.cube` LUT, A/B cross-dissolve, PIP, audio sync → export H.264 & HEVC → probe via `ffprobe` / `MediaMetadataRetriever` & play on phone.
12. **`BUG-F13` Trim Home Graphics PSS (`92 MB`) & p99 jank (`93 ms`)** by respecting reduced motion & stopping redundant gradient frames.
13. **`BUG-F14` Active-clip frame thumbnails** inside Editor FX catalog browser.
14. **`BUG-F15` Gradle lockfile** so `osv-scanner` audits JVM/Android dependencies automatically.
15. **Incremental god-class decomposition** (`NexoraEditorScreen.kt`, `MainActivity.java`) + `targetSdk 35` readiness.
