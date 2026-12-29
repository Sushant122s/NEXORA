# TASK-0016 — Remaining Work & Blockers

1. **Physical Device Validation (`NOT RUN`):** Install `v10.0.27-production` on Vivo T2 Pro 5G and verify touch gestures (`Roll` seam drag, `Slip`/`Slide` body drag, `Lift`/`Extract`, `Expand ▴`, `In/Out Loop`, and disposable-clip MP4 export with gap playback).
2. **Instrumentation UI Tests (`NOT RUN`):** Pure-JVM tests cover the engine & math; Compose UI gesture tests require an Android device/emulator runner.
3. **Production Supabase RPC Hardening (`BUG-F04`):** Awaits owner approval for SQL migration on live DB.
4. **Advanced Backlog:** Compound/nested sequence UI, multi-camera sync, proxy generation, per-frame audio automation UI, and API 24–30 live `ColorMatrix` fallback (`BUG-F12`).
5. **Legacy Java `VideoTimelineController.java`:** Still present solely for legacy `recovery_autosave.json` recovery; can be deleted once a Kotlin migration reader replaces it.
