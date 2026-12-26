TASK-0006 — NEXORA PROFESSIONAL EDITOR COMPLETION & RELIABILITY

Task ID: TASK-0006
Priority: CRITICAL / HIGH
Target: Professional CapCut-class Android Video Editor
Task File: "AI_WORKFLOW/CHATGPT_TO_ANTIGRAVITY/TASK-0006_PRO_EDITOR_COMPLETION.md"
Report File: "AI_WORKFLOW/ANTIGRAVITY_TO_CHATGPT/RPT-0007_PRO_EDITOR_COMPLETION.md"

1. MISSION

Continue NEXORA development from the latest merged main branch.

First inspect the actual source code, latest project status, previous reports, CI and release history. Do not blindly trust previous reports or assume that a feature is complete merely because a class or method exists.

The objective is to improve the real editing experience, rendering accuracy, stability and maintainability.

2. PREVIEW AND EXPORT PARITY — TOP PRIORITY

Audit and improve the shared composition/rendering pipeline.

Ensure preview and exported video produce matching results for:

- Video and image overlays.
- Multiple simultaneous PIP layers.
- Layer ordering and visibility.
- Position, scale, rotation, crop and opacity.
- Text, stickers and timed overlays.
- Transitions and animation timing.
- Speed changes and reverse playback.
- Audio tracks, volume, mute and synchronization.
- Aspect ratio, resolution and frame rate.

Do not implement separate inconsistent rendering logic for preview and export.

Create regression tests comparing composition specifications and rendered output wherever technically feasible.

Document any unavoidable differences.

3. PROFESSIONAL PIP EDITING

Implement or complete independent controls for every PIP layer:

- Add, delete, duplicate and reorder.
- Independent trim and duration.
- Position, scale, rotation and crop.
- Opacity and audio volume.
- Mute and visibility.
- Timeline selection and timing.
- Persistent save/load.

Multiple PIP layers must work simultaneously without overwriting each other's configuration.

4. PROFESSIONAL TRANSITIONS

Audit all existing transitions.

Complete genuine export rendering for supported transitions, especially:

- Cross dissolve.
- Fade in/out.
- Blur transition.
- Slide.
- Zoom.
- Wipe.
- Rotation.

Ensure duration, direction, timing and frame boundaries work correctly.

Do not display transitions as functional if they are only UI placeholders.

5. LUT AND COLOR GRADING

Audit existing color correction architecture.

Where feasible, implement:

- ".cube" LUT import and validation.
- LUT application to preview and export.
- LUT intensity.
- Brightness, contrast, saturation and temperature.
- Persistent color adjustment settings.

Do not introduce unsafe file parsing or unnecessary dependencies.

6. AUDIO WORKFLOW

Audit silence removal and audio editing.

Implement reliable silence detection with configurable threshold and minimum duration if supported by the existing architecture.

Also verify:

- Audio waveform accuracy.
- Independent track volume.
- Mute and solo.
- Fade in/out.
- Audio synchronization.
- Export audio encoding.
- Large audio file handling.

Do not fabricate waveform data or claim silence detection works without actual signal analysis.

7. EDITOR ARCHITECTURE

Audit "NexoraEditorScreen.kt" and other oversized editor classes.

Refactor into logical modules such as:

- Timeline.
- Preview.
- Inspector/properties.
- Layer management.
- Media management.
- Export.
- Project state.
- Editor controls.

Preserve existing functionality and public interfaces where necessary.

Avoid duplicate rendering engines and unnecessary rewrites.

8. ANDROID COMPATIBILITY AND RELEASE READINESS

Audit:

- Current compile SDK and target SDK.
- Android 15/16 compatibility requirements.
- Runtime permissions.
- Scoped storage.
- Media access.
- Background processing.
- Memory and lifecycle handling.
- Accessibility and UI responsiveness.

Assess migration to target SDK 35+ or newer applicable requirements. Implement only after checking dependency and platform compatibility.

Add Android Lint and Play Store AAB validation to CI where practical.

Do not claim Play Store readiness without actual validation.

9. TESTING AND PERFORMANCE

Add meaningful tests for:

- Multiple simultaneous PIP layers.
- Independent PIP settings.
- Preview/export parity.
- Transition timing.
- LUT processing.
- Audio synchronization.
- Silence detection.
- Project save/load.
- Cancellation and cleanup.
- Low-memory and large-project scenarios.

Run applicable unit tests, debug build, release build, lint and AAB checks.

Record exact results. Do not hide failed or skipped tests.

10. OTA RELEASE — PERMANENT REQUIREMENT

Preserve the existing working OTA architecture.

Every release-ready task must automatically include the existing OTA release process without requiring another instruction from the user.

Target release:

- Version: "10.0.18-production"
- Version Code: "1018"

Before publishing:

- All applicable quality gates must pass.
- Verify APK generation.
- Preserve existing signing identity and updater security.
- Update release manifest and metadata.
- Publish checksum and release notes.
- Verify the actual published release and downloadable artifact.

Never publish an incomplete or untested internal phase.

If a genuine release blocker exists, report it instead of bypassing safeguards.

11. SAFETY AND AUTONOMOUS EXECUTION

- Fetch the latest merged PENDING task.
- Verify main branch and previous reports.
- Do not execute completed tasks again.
- Maintain backups before risky modifications.
- Never force-push.
- Never expose credentials or signing secrets.
- Do not execute production Supabase migrations.
- Do not disable security checks.
- Continue planned phases autonomously.
- Stop only for genuine blockers, destructive/irreversible actions, paid commitments, security-sensitive changes or decisions requiring credentials/consent.

Keep existing working features operational.

12. REQUIRED FINAL REPORT

Create:

"AI_WORKFLOW/ANTIGRAVITY_TO_CHATGPT/RPT-0007_PRO_EDITOR_COMPLETION.md"

Include:

1. Initial audit findings.
2. Exact files modified.
3. Features completed.
4. Features partially completed.
5. Features not implemented and reasons.
6. Before/after architecture.
7. Test results with exact counts.
8. CI run links.
9. APK/AAB build details.
10. OTA release details and verification.
11. Known bugs and remaining limitations.
12. Device testing status.
13. Recommended next development task.

Update "AI_WORKFLOW/PROJECT_STATUS.md" with the verified final status.

DEFINITION OF DONE

TASK-0006 is complete only when:

- Preview/export parity is demonstrably improved.
- PIP layers have independent editing controls.
- Supported transitions render correctly.
- LUT and color workflow is genuinely functional where implemented.
- Audio workflow is verified.
- Editor architecture is improved without regressions.
- Automated tests and applicable CI checks pass.
- Final report and project status are updated.
- OTA release is published only if all release gates pass.

Final objective: Build a genuinely professional, stable and reliable Android video editor—not a UI full of non-functional buttons.

13. CRITICAL DEVICE BUG — PLAYER SOURCE PARSING FAILURE

Investigate this actual NEXORA v10.0.18-production device report.

Device: vivo V2321, Android SDK 35
Clip: IMG-20261226-WA0002.jpg
Playhead: 0
Duration: 8000 ms
Action: exoPlayer.onPlayerError

Error:
ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED

Extractor failure:
None of the available extractors could read the stream.

Additional diagnostic:
contentIsMalformed=false, dataType=1

Last 40 user actions were unavailable, so the reproduction sequence is currently unknown.

MANDATORY INVESTIGATION:

1. Trace the complete source creation and playback path for this clip.
2. Inspect media classification, MIME detection, URI resolution, ContentResolver access and stream handling.
3. Verify whether image clips are incorrectly routed into ExoPlayer's video extraction pipeline.
4. If image routing is incorrect, implement the appropriate image-frame renderer while preserving configured timeline duration.
5. If the image URI or stream is invalid, fix the actual access/resolution issue instead of masking it.
6. Test JPG, JPEG, PNG and WEBP, including content:// URIs.
7. Test seeking, trimming, transitions, multiple image clips, mixed image/video timelines and export.
8. Ensure unsupported media produces a recoverable error rather than breaking the editor.
9. Add regression tests for source routing and playback.
10. Improve crash diagnostics so the next report captures recent user actions, media MIME type, URI scheme, renderer type and underlying cause without exposing private media contents or credentials.

Do not assume the root cause before tracing the source code.

Include exact root cause, evidence, modified files, regression tests and device verification status in RPT-0007.
