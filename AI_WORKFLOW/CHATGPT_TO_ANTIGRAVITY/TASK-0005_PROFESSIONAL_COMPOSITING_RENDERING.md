TASK-0005 — NEXORA PROFESSIONAL COMPOSITING, MULTI-TRACK & RENDERING ENGINE

Priority: CRITICAL
Project: NEXORA Android Video Editor
Target: Professional CapCut-class editing and compositing capabilities
Previous Release: 10.0.16-production
Next Release Target: 10.0.17-production / versionCode 1017

1. MISSION

Transform NEXORA's existing editing and rendering engine into a reliable professional multi-layer video editing system.

Do not create another disconnected editor or duplicate existing functionality. Audit the complete existing implementation, reuse working systems and improve the actual production code.

This is an implementation task, not merely an audit or UI redesign.

APK size: Up to 500 MB is acceptable if genuinely required for professional functionality, processing libraries, models and assets. Do not sacrifice quality just to keep APK size small. Avoid unnecessary dependencies and support modular delivery wherever practical.

2. MULTI-VIDEO PIP & PROFESSIONAL COMPOSITING

Implement genuine simultaneous multi-video overlays.

Requirements:

- Multiple video PIP layers at the same time.
- Multiple image and video overlays in one composition.
- Independent start/end timing for every layer.
- Independent position, scale, rotation, opacity and crop.
- Layer ordering and foreground/background controls.
- Per-layer audio enable, mute and volume controls.
- Correct synchronization between overlay video and main timeline.
- Overlay trimming and independent duration editing.
- Support different aspect ratios and resolutions.
- Handle transparent images and supported video formats.
- Correct preview and exported output.
- Prevent dropped layers, incorrect timing and memory crashes.

Do not limit the system to a single "overlayVideoUri" or a single overlay stream.

3. ADVANCED TRANSITIONS ENGINE

Implement a proper transition system between clips.

Include:

- Fade in/out.
- Cross dissolve.
- Slide transitions.
- Zoom transitions.
- Wipe transitions.
- Rotation transitions.
- Blur transitions where supported.
- Adjustable transition duration.
- Transition placement and timing controls.
- Correct first-frame and last-frame behavior.
- Transitions between different resolutions and aspect ratios.

Transitions must render in exported video, not just appear in preview.

4. PREVIEW & EXPORT PARITY

This is a critical requirement.

The editor preview and final exported video must represent the same composition.

Audit:

- Effects and filters.
- Video transformations.
- PIP and overlays.
- Text and stickers.
- Clip animations.
- Transitions.
- Speed adjustments.
- Audio mixing.
- Timeline timing.
- Crop, rotation and opacity.

Identify every mismatch and fix it.

Build shared rendering specifications or a common composition model wherever practical so preview and export do not maintain conflicting implementations.

Do not claim parity without meaningful automated tests and documented evidence.

5. REVERSE ENGINE & CANCELLATION HARDENING

Improve TASK-0004 reverse processing.

- Connect reverse-processing cancellation to the actual export coroutine/job cancellation.
- Ensure process termination when the user cancels.
- Prevent abandoned FFmpeg processes.
- Clean temporary files safely.
- Handle timeouts and failed outputs.
- Avoid stale cache collisions.
- Verify audio and video reverse synchronization.
- Handle large source videos and unsupported codecs.
- Never silently export the original forward video when reverse processing fails.
- Improve long-video memory and storage management.

Keep the existing working reverse implementation unless a verified defect requires modification.

6. BITMAP & MEMORY MANAGEMENT

Fix overlay memory risks.

- Downsample oversized overlay images based on output dimensions.
- Avoid loading unnecessary full-resolution bitmaps.
- Recycle or release owned bitmap resources safely.
- Never recycle shared bitmaps still in use.
- Prevent memory leaks during repeated preview and export.
- Handle large transparent PNGs.
- Handle projects with many image and video layers.
- Avoid unnecessary bitmap copies.
- Add stress tests for memory-sensitive scenarios.

Target device profile: Vivo T2 Pro 5G, 8 GB RAM.

Also maintain graceful behavior on devices with lower available memory.

7. PROFESSIONAL TIMELINE IMPROVEMENTS

Audit and improve:

- Multi-track timeline accuracy.
- Drag and reorder behavior.
- Layer selection and editing.
- Timeline zoom and frame-accurate seeking.
- Clip snapping.
- Split, trim and ripple operations.
- Undo/redo reliability.
- Track lock, mute, solo and visibility.
- Overlay timing and duration editing.
- Save/load consistency.
- Large project performance.

Do not break existing project files or editing workflows.

8. RENDERING ENGINE & EXPORT QUALITY

Improve the actual production rendering pipeline.

- Correct rendering of all active tracks and layers.
- Accurate timestamps and duration calculations.
- Correct audio mixing and synchronization.
- Resolution and FPS preservation.
- Proper handling of portrait and landscape compositions.
- Correct color and transformation processing.
- Export cancellation and recovery.
- Storage preflight validation.
- Unsupported codec handling.
- No silent quality downgrade.
- No missing clips, overlays, effects or audio in output.

Test 1080p and supported high-resolution exports. Support 4K only when the device, source and encoder can genuinely handle it.

9. PERFORMANCE & STABILITY

- Prevent ANRs and main-thread blocking.
- Use background processing for expensive rendering.
- Improve large-project loading.
- Optimize repeated preview rendering.
- Avoid unnecessary recomposition and decoding.
- Handle low storage and memory pressure.
- Handle interrupted exports.
- Preserve autosave and crash recovery.
- Ensure temporary cache cleanup does not delete active project data.

10. AUTOMATED TESTING

Add meaningful regression tests for:

- Multiple simultaneous video overlays.
- Image and video overlay combinations.
- Layer ordering.
- Overlay timing boundaries.
- Transition duration and placement.
- Preview/export composition mapping.
- Audio synchronization.
- Reverse cancellation.
- Timeout handling.
- Bitmap lifecycle and memory cleanup.
- Large project persistence.
- Export validation.

Run:

1. All existing unit tests.
2. All new regression tests.
3. Debug APK build.
4. Release APK build.
5. Android Lint if available.
6. Relevant CI workflows.
7. AAB build if the workflow supports it.

Clearly distinguish tests that actually ran from tests that remain unavailable.

11. ARCHITECTURE RULES

- Inspect current architecture before changing it.
- Reuse existing FFmpeg and Media3 infrastructure where appropriate.
- Avoid unnecessary engine replacements.
- Do not create duplicate timeline or rendering systems.
- Modularize only where it improves maintainability.
- Preserve existing project schema compatibility.
- Back up important files before risky changes.
- Document architecture decisions.
- Do not remove working features without evidence and justification.

12. OTA & PRODUCTION RELEASE — PERMANENT RULE

Existing OTA is operational and must be preserved.

Automatically include the existing OTA pipeline whenever this task passes all release gates.

For this task:

- Target "10.0.17-production".
- Target versionCode "1017".
- Increment version correctly.
- Preserve signing identity and existing updater security.
- Preserve update endpoints and manifest compatibility.
- Generate the correct production APK.
- Verify checksum and release metadata.
- Publish update notes and artifact links.
- Verify the published release and latest update manifest.
- Never publish incomplete or untested work.

Do not ask the user repeatedly whether OTA should be included. It is a permanent release requirement.

If release gates fail, do not publish. Report the exact blocker.

13. SAFETY & AUTONOMOUS EXECUTION

- Fetch the latest merged PENDING task from the correct GitHub branch.
- Verify current "main", project status and previous reports before implementation.
- Do not repeat completed TASK-0004 work unnecessarily.
- Do not overwrite newer implementation.
- No force pushes or destructive Git operations.
- Never expose secrets, API keys or signing credentials.
- Do not execute production Supabase migrations.
- Preserve backups and existing working functionality.
- Continue all safe implementation phases autonomously.
- Stop only for genuine blockers, irreversible actions, paid commitments, credentials or required user consent.

14. FINAL REPORT

Create:

"AI_WORKFLOW/ANTIGRAVITY_TO_CHATGPT/RPT-0006_PROFESSIONAL_COMPOSITING_RENDERING.md"

Include:

- Initial audit findings.
- Bugs discovered and fixed.
- Multi-video PIP implementation details.
- Transition implementation details.
- Preview/export parity evidence.
- Reverse cancellation improvements.
- Bitmap and memory improvements.
- Architecture and source files changed.
- Dependencies and APK size impact.
- Automated test results.
- CI links.
- Release and OTA verification evidence.
- Real-device testing status.
- Remaining bugs and limitations.
- Recommended TASK-0006.

Update "AI_WORKFLOW/PROJECT_STATUS.md" accurately.

DEFINITION OF DONE

TASK-0005 is complete only when:

- Multiple video and image overlays work simultaneously.
- Layer ordering and independent timing work.
- Transitions genuinely render.
- Preview and exported composition are demonstrably consistent.
- Reverse cancellation and memory cleanup are reliable.
- Existing editor functionality has no known regressions introduced by this task.
- All available quality gates pass.
- Reports and project status are updated.
- OTA release is published only if all release gates pass.

FINAL PRODUCT VISION: NEXORA must evolve into a genuinely professional, stable, multi-track Android video editing application. Do not substitute UI demonstrations, placeholder controls or fake processing for real functionality.
