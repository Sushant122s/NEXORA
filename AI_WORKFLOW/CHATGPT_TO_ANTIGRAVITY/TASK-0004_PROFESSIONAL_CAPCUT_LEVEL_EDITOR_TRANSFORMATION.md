TASK-0004 — NEXORA PROFESSIONAL CAPCUT-LEVEL EDITOR TRANSFORMATION

Task ID: TASK-0004
Priority: CRITICAL — PRODUCT QUALITY
Target: Transform NEXORA into a genuinely professional, feature-rich Android video editor comparable in capability and usability to CapCut.

1. PRIMARY OBJECTIVE

NEXORA ko basic video editor se professional mobile editing application mein transform karo.

Target sirf UI ko CapCut jaisa dikhana nahi hai. Actual editing capabilities, timeline, preview, effects, transitions, audio, rendering, export quality aur workflow professional hone chahiye.

APK size constraint: 500 MB tak acceptable hai. Quality aur functionality ko unnecessary small APK size ke liye compromise mat karna. Lekin every library, model, asset aur dependency ka measurable purpose hona chahiye. Modular/dynamic delivery consider karo where practical.

2. COMPLETE EDITOR FEATURE AUDIT & IMPLEMENTATION

Existing code ko deeply inspect karke following capabilities implement/improve karo:

A. Professional Timeline

- Multi-track timeline with independent video, audio, text, image and overlay tracks.
- Smooth horizontal scrolling and frame-accurate seeking.
- Clip split, trim, crop, duplicate, delete, reorder, move and ripple delete.
- Undo/redo with reliable edit history.
- Magnetic snapping, timeline zoom and precise playhead controls.
- Track locking, hiding, muting and solo.
- Drag-and-drop editing and proper selection handles.
- Long timeline and large-project performance optimization.

B. Advanced Video Editing

- Reverse video with actual reversed output, not UI-only functionality.
- Speed control, slow motion and fast motion.
- Speed curve presets and custom speed curves where feasible.
- Freeze frame, rotate, flip, crop, resize and aspect-ratio controls.
- Video stabilization only if genuine processing is available.
- Accurate duration and timestamp handling.
- Frame extraction and cover-frame selection.

C. Professional Effects & Filters

- Color correction: brightness, contrast, saturation, exposure, temperature, tint and highlights/shadows.
- LUT support where technically feasible.
- Blur, sharpen, vignette, grain and other practical effects.
- Adjustable effect intensity and time-range controls.
- Multiple effects with editable ordering.
- Transitions between clips with duration and preview controls.
- No fake filters, fake effects or controls that do nothing.

D. PIP, Overlay & Compositing

- Multiple simultaneous image/video overlays.
- Position, scale, rotation, opacity and crop controls.
- Independent overlay timing and layer ordering.
- Chroma key/green screen if reliable implementation is possible.
- Preview and exported output must match.
- Correct audio handling for video overlays.

E. Text, Captions & Stickers

- Text editor with font, size, color, outline, shadow, alignment and background.
- Text animation and timing controls.
- Multiple text layers.
- Subtitle import/export where practical.
- SRT support and automatic captions only if genuine speech recognition can be implemented.
- Sticker/image overlays with transform controls.

F. Professional Audio Studio

- Multiple audio tracks.
- Import music, sound effects and voice recordings.
- Trim, split, volume, fade-in/fade-out and mute.
- Audio gain and left/right pan where supported.
- Voice-over recording if reliable.
- Audio waveform generated from actual audio samples.
- Audio synchronization with video.
- Audio mixing and export validation.

G. Export Engine

- Resolution presets: 480p, 720p, 1080p and 4K where device and codec support permit.
- Frame rates: 24, 25, 30, 50 and 60 FPS where supported.
- Bitrate controls and quality presets.
- Correct audio encoding and synchronization.
- Export progress, cancellation and error recovery.
- No silent quality downgrade.
- Accurate output dimensions, duration, codec and metadata.
- Multi-clip export must preserve all clip-specific effects, speed and transformations.
- Handle unsupported codecs and insufficient storage safely.

3. ARCHITECTURE & PERFORMANCE

- Audit the complete existing architecture before modifying it.
- Identify duplicate systems, oversized classes, technical debt and fragile dependencies.
- Modularize editor UI, timeline, project state, media processing, effects, audio and export.
- Avoid rewriting stable working systems unnecessarily.
- Use background processing for expensive operations.
- Prevent memory leaks, ANRs and crashes.
- Handle large files, long videos and low-memory devices.
- Implement project autosave, crash recovery and reliable persistence.
- Preserve backward compatibility with existing projects.
- Optimize for Android devices with 8 GB RAM while retaining graceful behavior on lower-memory devices.

4. PROFESSIONAL UI/UX REDESIGN

Redesign the editor with a polished, modern, professional mobile editing interface.

Requirements:

- Premium dark/AMOLED-friendly design.
- Professional preview canvas and timeline layout.
- Consistent icons, spacing, typography and colors.
- Intuitive editing toolbar and contextual controls.
- Smooth animations and responsive touch interactions.
- Proper empty states, loading states and error messages.
- No overlapping buttons, broken layouts or placeholder screens.
- Every visible button must work or be clearly marked unavailable.

Do not blindly copy CapCut branding, copyrighted assets or proprietary interface assets. Build an original NEXORA visual identity with comparable usability.

5. DEVICE & ENGINEERING QUALITY

Use the Vivo T2 Pro 5G (8 GB RAM) as one target device profile, but do not hardcode device-specific behavior.

Test:

- Large video imports.
- Multiple timeline tracks.
- Multiple overlays.
- Long-duration projects.
- Effects and transitions.
- Reverse and speed-adjusted exports.
- Audio/video synchronization.
- Export cancellation and recovery.
- Project save/load and crash recovery.

Add regression tests for every major bug fixed. Clearly distinguish automated tests, emulator tests and real-device tests.

6. QUALITY GATES

Before declaring the task complete:

1. Run all existing and new unit tests.
2. Run Debug APK build.
3. Run Release APK build with existing signing configuration.
4. Run lint and available static analysis.
5. Run relevant export and project-persistence tests.
6. Verify preview/export parity.
7. Check for regressions in existing editor functionality.
8. Verify APK installation compatibility.
9. Run the available CI workflows.
10. Record every failed or blocked test honestly.

Never mark an untested feature as completed.

7. OTA & RELEASE — PERMANENT REQUIREMENT

Preserve the existing working OTA system. Do not redesign or weaken it.

For this task and every future release-ready task:

- Automatically include OTA release preparation after all quality gates pass.
- Increment versionName and versionCode correctly.
- Preserve signing identity, credentials, updater endpoints and compatibility.
- Generate and verify the compatible APK.
- Publish release notes, artifact URL, checksum and required update metadata.
- Verify the published release and update manifest.
- Never publish incomplete or untested internal work.
- Android installation must continue using the existing user-confirmed update flow.

For TASK-0004, prepare/publish "10.0.16-production" with versionCode "1016" only if every release gate passes. Otherwise report the blocker and do not publish.

8. SAFETY RULES

- Create backups before risky modifications.
- Never use force push or destructive Git operations.
- Never expose API keys, signing credentials or secrets.
- Do not execute production Supabase migrations.
- Do not remove working features without a documented reason.
- Do not claim success without evidence.
- Continue implementation autonomously through all safe phases.
- Stop only for genuine blockers, destructive/irreversible actions, paid commitments, credentials or required user consent.

9. REQUIRED FINAL REPORT

Create:

"AI_WORKFLOW/ANTIGRAVITY_TO_CHATGPT/RPT-0005_ADVANCED_EDITOR_PARITY.md"

Include:

- Complete audit findings.
- Features implemented.
- Features improved.
- Features still missing.
- Bugs discovered and fixed.
- Files and architecture changed.
- Dependencies added and APK size impact.
- Test results and CI links.
- Build and release details.
- OTA verification evidence.
- Real-device testing status.
- Known limitations and remaining risks.
- Recommended next task.

Update "AI_WORKFLOW/PROJECT_STATUS.md" with accurate completion status and next task.

FINAL STANDARD: NEXORA should become a genuinely capable professional video editor, not a UI demo. Prioritize real functionality, stability, editing precision and export quality over feature-count claims.
