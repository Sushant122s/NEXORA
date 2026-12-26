TASK-0010 — NEXORA COMPLETE A–Z MASTER RECOVERY, CODE AUDIT, BUG FIXING & FULL APPLICATION TRANSFORMATION

Priority: P0 — Critical Master Project Task
Repository: https://github.com/Sushant122s/NEXORA
Current production baseline: v10.0.22-production
Current known versionCode: 1022
Latest known code commit: d24393409321fb4ce940ce76b98d219d55ced627
Latest known documentation commit: 305b97734c8b1d5d7a5f0a469a67c47d2f6ae141
Product owner / creator: Sushant Pandey
Primary objective: Complete NEXORA application-wide transformation — not editor-only development.

---

0. READ THIS ENTIRE TASK BEFORE EXECUTION

This task supersedes the previous editor-focused development approach.

NEXORA has received multiple rounds of development, bug fixes, editor upgrades, AI features, security work, diagnostic tools and catalog expansions.

However, the project must now undergo a complete engineering recovery and transformation.

The objective is NOT simply to add more features.

You must:

1. Identify every feature that has not been implemented.
2. Identify every partially implemented feature.
3. Inspect the actual source code of already implemented features.
4. Fix existing features if their code, integration, persistence, UI, preview, export or runtime behaviour is defective.
5. Find and fix old small bugs that previous audits or development phases may have missed.
6. Redesign the complete application, including login, dashboard and every non-editor section.
7. Build a clean, scalable and maintainable architecture.
8. Complete the professional video editing roadmap.
9. Verify all critical functionality through tests and available device validation.
10. Deliver one complete, stable, production-ready application update after acceptance gates pass.

A feature is not considered complete merely because a class, button, catalog entry, method or UI screen exists.

A feature must be connected to the correct application flow, execute its actual operation, handle errors, preserve data, and pass relevant tests.

Do not report a feature as complete without evidence.

---

1. FIRST RECOVER THE COMPLETE PROJECT HISTORY

Before changing anything, read and reconcile:

- AI_WORKFLOW/PROJECT_STATUS.md
- TASK-0001 and RPT-0002
- TASK-0002 and RPT-0003
- TASK-0003 and RPT-0004
- TASK-0004 and RPT-0005
- TASK-0005 and RPT-0006
- TASK-0006 and RPT-0007
- TASK-0007 and RPT-0008
- TASK-0008 and RPT-0009
- TASK-0009 and RPT-0010
- All available Smart Bug Detector reports
- All available project recovery and forensic reports
- Previous architecture documents
- Existing regression tests
- Current open pull requests and release workflows

Use the actual repository paths. Do not assume report filenames or paths without checking.

Reconcile historical findings with the current source. A historical issue may already be fixed, may have regressed, or may have been incorrectly classified.

Maintain historical evidence and explain every changed issue status.

Important historical issues and completed work to re-verify

Earlier project reports documented:

- 22 dead and 4 test-only V9 files in an earlier baseline.
- 19 historical bugs in the initial technical audit.
- Security and data integrity hardening.
- Updater certificate and redirect validation.
- KeyVault-based AI key storage.
- Session and admin hardening.
- Atomic project persistence.
- Export parity and editor reliability fixes.
- Reverse-video FFmpeg pass.
- Multi-image overlays.
- PIP compositing.
- Transition preview/export improvements.
- Image playback and freeze-frame routing fixes.
- MIME-aware image export.
- Crash diagnostics and recovery.
- Smart Bug Detector with issue fingerprints and history.
- Per-file project forensics and schema migration checks.
- Snapshot-backed backup recovery.
- Per-PIP controls.
- Silence detection.
- 150 animation, 150 effect and 150 transition catalog expansion.
- .cube LUT parser and picker.
- Native library hardening and SBOM.

These are historical implementation claims. Re-check their current code and behaviour. Do not assume all remain correct.

---

2. PHASE A — COMPLETE SOURCE-CODE AND APPLICATION FORENSIC AUDIT

Inspect the complete repository, not just recently changed files.

Create a source inventory containing:

- All Java files.
- All Kotlin files.
- All Compose UI files.
- XML layouts and resources.
- Activities and services.
- Navigation destinations.
- Database and persistence code.
- Media3 and FFmpeg integrations.
- Native libraries.
- AI and network modules.
- Authentication and session code.
- Admin and billing modules.
- Tests and CI workflows.
- Assets, templates, fonts and bundled resources.

Identify:

- Oversized classes.
- Duplicate implementations.
- Dead and unreachable code.
- Unused methods.
- Incorrect imports and dependencies.
- Conflicting state-management paths.
- Incorrect lifecycle handling.
- Memory leaks.
- Threading errors.
- Silent exception handling.
- Missing null checks.
- Incorrect permission handling.
- Hardcoded values.
- Stale version metadata.
- Security and privacy problems.
- Broken navigation.
- Inconsistent UI components.
- Missing tests.

Mandatory source-level investigation

Inspect "MainActivity.java" in detail.

The currently inspected source contains a large concentration of application responsibilities and references to authentication, session, AI, admin, billing, media and editor functionality.

Its declared "VERSION_NAME = "8.1.0-production"" and "VERSION_CODE = 810" also appear inconsistent with the current Gradle version "10.0.22-production" / "1022".

Verify all usages and remove stale duplicated version authorities safely. Use a single authoritative version source.

Inspect "NexoraCapabilityRegistry.kt" and verify every capability against its real implementation.

Inspect "app/build.gradle", dependency configuration, signing setup, ABI configuration and release variants.

Inspect all screen entry points to determine which implementation is actually reachable by users.

Deliverable

"RPT-0011_PHASE_A_COMPLETE_FORENSIC_AUDIT.md"

Include file paths, symbols, evidence, risk level, tests and recommended fixes.

---

3. PHASE B — COMPLETE BUG DETECTION AND REPAIR

This phase is not limited to major bugs.

Find and fix both critical and minor problems throughout the complete application.

Categories to audit

Application stability

- Startup crashes.
- Random crashes.
- ANRs.
- Lifecycle issues.
- Background/foreground failures.
- Rotation and recreation problems.
- Memory leaks.
- Native library loading errors.

UI and interaction

- Dead buttons.
- Incorrect click handlers.
- Broken menus.
- Incorrect screen transitions.
- Text clipping.
- Layout overflow.
- Incorrect padding and alignment.
- Inconsistent icons.
- Missing loading indicators.
- Broken dialogs and sheets.
- Incorrect back navigation.
- Unresponsive controls.

Data integrity

- Project corruption.
- Missing project data.
- Incorrect autosave.
- Incorrect recovery.
- Broken undo/redo.
- Duplicate project records.
- Failed serialization.
- Incorrect migration.
- Lost media references.
- Incorrect URI persistence.
- Race conditions during saving.

Media and rendering

- Preview failures.
- Export failures.
- Audio/video desynchronization.
- Incorrect frame timing.
- Incorrect transitions.
- Missing effects in export.
- Memory exhaustion.
- Incorrect aspect ratio.
- Black frames.
- Broken image decoding.
- Incorrect audio mixing.

Security

- Authentication bypass.
- Token leakage.
- Incorrect session handling.
- Unsafe storage.
- Insecure network configuration.
- Missing authorization checks.
- Admin access control.
- Sensitive information in logs.
- Unsafe updater behaviour.

Performance

- Slow startup.
- Slow dashboard.
- Slow project loading.
- Timeline lag.
- Thumbnail decoding overhead.
- Excessive memory usage.
- Unbounded caches.
- Background thread problems.
- Unnecessary repeated rendering.

Issue lifecycle

Use these statuses:

- NEW
- CONFIRMED
- FIXED
- REGRESSION
- PARTIAL
- FALSE_POSITIVE
- BLOCKED
- NOT_VERIFIED

Do not silently close an issue.

For every fixed issue record:

- Root cause.
- Affected files.
- Exact fix.
- Regression test.
- Verification result.

Do not suppress warnings merely to produce a clean report.

---

4. PHASE C — NEW COMPLETE NEXORA ARCHITECTURE

Design and implement a scalable modular architecture.

Separate:

1. Application shell.
2. Navigation.
3. Authentication.
4. User session.
5. Home dashboard.
6. Project management.
7. Media library.
8. Video editor.
9. Photo editor.
10. Voice studio.
11. AI Studio.
12. Gemini integration.
13. Templates.
14. Effects and animations.
15. Audio processing.
16. Preview rendering.
17. Export rendering.
18. Persistence and migrations.
19. Profile and account.
20. Settings.
21. Subscription and billing.
22. Admin dashboard.
23. Security.
24. Diagnostics.
25. OTA and update management.
26. Shared UI and design system.

Architecture requirements

- Single source of truth for project state.
- Clear module boundaries.
- Stable IDs.
- Versioned data models.
- Safe migrations.
- Repository/service separation.
- Lifecycle-safe asynchronous work.
- Consistent error handling.
- Reusable UI components.
- Testable business logic.
- Clear preview/export capability boundaries.

Evaluate existing Java, Kotlin, Compose, Media3 and FFmpeg components before choosing the migration path.

Do not perform a blind rewrite.

Keep proven existing code where it is correct. Refactor defective or overly coupled code incrementally.

Create adapters where needed and remove legacy code only after production route and data compatibility are proven.

Deliver:

"NEXORA_ARCHITECTURE_V2_BLUEPRINT.md"

"NEXORA_MODULE_MIGRATION_MATRIX.md"

"NEXORA_ARCHITECTURE_DECISION_RECORDS.md"

---

5. PHASE D — COMPLETE APPLICATION-WIDE UI/UX REDESIGN

This is a mandatory product-wide redesign. Updating only the Editor is a failure.

Build a unique premium NEXORA design identity.

Visual direction:

- Premium AMOLED dark interface.
- Original futuristic creative-studio identity.
- Modern typography.
- Consistent spacing and sizing.
- High-quality icons.
- Refined surfaces and cards.
- Subtle gradients and depth.
- Smooth but performance-conscious motion.
- Consistent navigation.
- Responsive layouts.
- Accessibility and readable contrast.
- Fully consistent light theme where supported.

Do not copy CapCut branding or exact proprietary layouts.

Every application section must be redesigned

1. Splash screen.
2. Onboarding.
3. Login.
4. Signup.
5. Forgot password.
6. Authentication error states.
7. Home dashboard.
8. Main navigation.
9. New project flow.
10. Media import.
11. Media library.
12. Recent projects.
13. Project manager.
14. Templates.
15. AI Studio.
16. Gemini assistant.
17. Video Editor.
18. Photo Editor.
19. Voice Studio.
20. Effects browser.
21. Animation browser.
22. Transition browser.
23. Audio tools.
24. Text and subtitle tools.
25. Export interface.
26. Profile.
27. Account management.
28. Settings.
29. Storage management.
30. Privacy and AI settings.
31. Subscription interface.
32. Billing architecture.
33. Admin dashboard.
34. Diagnostics.
35. Smart Bug Detector.
36. Update manager.
37. Help and tutorials.
38. About and legal screens.
39. Every dialog, sheet, popup, menu and error state.

Login redesign is particularly important

The existing login experience must not remain boring or visually disconnected.

Create a premium authentication experience with:

- Proper NEXORA identity.
- Modern input fields.
- Clear validation.
- Password visibility.
- Loading and retry states.
- Forgot password.
- Signup if supported.
- Network failure handling.
- Session persistence.
- Accessible controls.

Do not bypass actual authentication to make the UI look functional.

Home dashboard

Create a professional creative-studio dashboard containing:

- New Project.
- Recent Projects.
- Templates.
- AI Studio.
- Media Library.
- Creative Tools.
- Profile.
- Settings.
- Update status.
- Help and support.

Every visible element must perform its actual operation.

No fake cards, fake project counts, dummy templates or decorative-only buttons.

---

6. PHASE E — COMPLETE ALL REMAINING EDITOR FEATURES

Use the original TASK-0009 complete 300-point timeline specification as the authoritative functional backlog.

Read the full Section 12 of TASK-0009 and reconcile every requirement against the current code.

Do not shorten the backlog to a handful of headline features.

At minimum audit and complete the following:

Timeline and clip operations

- Arbitrary multi-video-track creation.
- Track deletion, duplication, reordering and grouping.
- Track locking, muting, solo and visibility.
- Multi-select and batch editing.
- Clip grouping and linking.
- Split, trim, ripple delete and normal delete.
- Copy, paste, duplicate and cut.
- Move, replace and freeze.
- Roll, slip, slide, lift and extract.
- Sync lock and downstream synchronization.
- Snapping and markers.
- In/out points.
- Frame-accurate navigation.
- Undo and redo.
- Autosave and recovery.

Keyframes and animation

- Position.
- Scale.
- Rotation.
- Opacity.
- Audio volume.
- Effect parameters.
- Mask parameters.
- Keyframe copy and paste.
- Multi-keyframe selection.
- Bezier graph editor.
- Easing and interpolation.
- Keyframe serialization.
- Preview/export consistency.

Effects and transitions

- 150 genuinely distinct working animations.
- 150 genuinely distinct working effects.
- 150 genuinely distinct working transitions.
- Real preview and export implementations.
- Independent per-preset behaviour.
- Correct time ranges.
- Correct effect stacks.
- Correct serialization.
- Native thumbnails where appropriate.
- A/B overlap cross-dissolve.
- Full transition timing and blending.

Do not count multiple labels mapped to the same implementation as independent effects or transitions.

LUT and color grading

Current known state: ".cube" parser and picker are wired, but per-pixel 3D LUT shader export is pending.

Implement:

- Actual 3D LUT sampling.
- Correct preview.
- Correct export.
- LUT interpolation.
- File validation.
- Error handling.
- Performance safeguards.
- Tests using known LUT fixtures.

Audio

- Multiple audio tracks.
- Waveforms.
- Gain.
- Pan.
- Fade in/out.
- Ducking.
- Normalization.
- Solo and mute.
- Voiceover.
- Music and sound effects.
- Synchronization.
- Silence detection.
- Correct export mixing.

Text and subtitles

- Editable text.
- Captions.
- SRT import/export.
- ASS subtitle timeline support.
- Timing.
- Style.
- Animation.
- Multi-line editing.
- Position and transform.
- Preview/export parity.

Compositing and masking

- Multi-video PIP.
- Multi-image overlays.
- Blend modes.
- Layer ordering.
- Masks.
- Mask keyframes.
- Crop and transform.
- Opacity.
- Rotation.
- Position.
- Compositing correctness.

Rendering and performance

- Proxy workflow.
- Background render cache.
- Thumbnail cache.
- Waveform cache.
- Dropped-frame telemetry.
- Preview quality levels.
- Memory-aware rendering.
- Export cancellation.
- Export recovery.
- Reliable progress reporting.

Other professional workflow features

- Keyboard shortcuts where applicable.
- Custom workspace layout where practical.
- Resizable panels on supported layouts.
- Better project recovery.
- Missing media relinking.
- Long timeline stability.

---

7. PHASE F — COMPLETE NON-EDITOR MODULES

Do not neglect the other studios and tools.

Audit and improve:

Photo Editor

- Import.
- Crop.
- Resize.
- Filters.
- Adjustments.
- Layers.
- Export.
- Save and recovery.

Voice Studio

- Recording.
- Playback.
- Voice processing.
- Export.
- Permissions.
- Lifecycle safety.

AI Studio and Gemini

- Secure BYOK key management.
- API connection validation.
- Clear model/network status.
- Project-aware assistance.
- Editing suggestions.
- User-approved timeline actions.
- Safe prompt and project-data handling.
- Error and quota handling.

Do not claim AI video generation, optical flow or object tracking until an actual supported model/engine and working implementation exist.

Templates and creative tools

- Real template previews.
- Actual project application.
- Correct media mapping.
- Missing asset handling.
- Download and storage states.
- Search and filtering.
- No dummy template entries.

Project management

- Create.
- Rename.
- Duplicate.
- Delete with confirmation.
- Search.
- Sort.
- Filter.
- Thumbnail.
- Recovery.
- Missing media relinking.
- Storage management.
- Versioned persistence.

---

8. PHASE G — ADMIN, SECURITY, BILLING AND ACCOUNT

Audit all existing admin and account functionality.

Admin

- Role-based access control.
- Authorization enforcement.
- Session validation.
- Audit logs.
- Secure administrative actions.
- Pagination.
- Search and filters.
- Error handling.
- No client-only privilege checks.

Billing and subscriptions

Implement and verify the application architecture, UI and entitlement model.

However:

- Do not activate real payments.
- Do not make paid external commitments.
- Do not publish live billing changes.
- Do not require a Play Store launch now.
- Keep payment activation deferred until the owner is ready.

Security

- Preserve updater certificate validation.
- Preserve APK signature validation.
- Preserve KeyVault security.
- Preserve Supabase RLS.
- Preserve session security.
- Protect credentials.
- Redact sensitive diagnostic output.
- Review network and native library dependencies.
- Run an external vulnerability scan when a trusted feed/tool is available.

Never disable SSL verification.

---

9. PHASE H — OLD SMALL ISSUES AND QUALITY POLISH

This phase must not be skipped.

Inspect every application module for minor defects:

- Inconsistent button sizes.
- Incorrect icon alignment.
- Wrong labels.
- Typographical errors.
- Missing content descriptions.
- Incorrect back button behaviour.
- Broken keyboard handling.
- Incorrect focus order.
- Unexpected screen refresh.
- Incorrect loading indicators.
- Missing confirmation dialogs.
- Incorrect empty states.
- Incorrect timestamps.
- Incorrect sorting.
- Search not clearing.
- Filter not resetting.
- Incorrect progress percentages.
- Incorrect error messages.
- Incorrect version display.
- Theme inconsistencies.
- Poor scrolling performance.
- Excessive animations.
- Small-screen layout overflow.
- Edge-to-edge inset problems.
- Permission-denied recovery.
- Offline handling.
- Stale cache.
- Duplicate requests.
- Background task cancellation.
- File cleanup problems.

Verify the stale version declarations found in MainActivity and every other version display.

Use the Android build configuration as the authoritative version source.

Do not introduce arbitrary cosmetic changes that break established workflows.

---

10. PHASE I — TESTING AND VERIFICATION

Create a comprehensive testing strategy.

Automated tests

- Unit tests.
- Integration tests.
- Persistence tests.
- Migration tests.
- Navigation tests.
- Authentication tests.
- Editor operation tests.
- Rendering tests.
- Export tests.
- AI service tests.
- Security tests.
- Regression tests.

UI testing

Test all major application routes and visible controls.

Create a control inventory with:

- Screen.
- Control.
- Expected action.
- Actual action.
- Test result.
- Evidence.

Device testing

Target known device:

Vivo T2 Pro 5G
Model: V2321
RAM: 8 GB
Storage: 256 GB
Android 15 / SDK 35

Test:

- Installation.
- Startup.
- Login.
- Home navigation.
- Project creation.
- Media import.
- Editor.
- Preview.
- Export.
- Project reopening.
- Recovery.
- Settings.
- Background/foreground.
- Long timeline.
- Low-memory conditions.

If physical device testing is unavailable, explicitly mark it NOT RUN.

Do not fabricate device verification.

---

11. PHASE J — FINAL RELEASE AND OTA

Preserve the existing production release infrastructure.

Before final release:

- Verify the current main branch.
- Verify version code and version name.
- Run all required CI workflows.
- Run Android Lint.
- Run unit and integration tests.
- Validate release signing.
- Validate APK/AAB generation.
- Validate OTA metadata.
- Validate update integrity.
- Verify installation compatibility.
- Check app startup and core workflows.
- Generate SHA-256 checksums.
- Preserve release artifacts.

Do not publish an incomplete milestone as the final transformation.

Create one final production release after all acceptance gates pass.

If a genuine hardware, credential or external dependency blocker remains, complete all independent safe work and report the blocker honestly.

---

12. REQUIRED REPORTS AND PROJECT TRACKING

Create or update:

1. "RPT-0011_COMPLETE_AZ_FORENSIC_AUDIT.md"
2. "NEXORA_ARCHITECTURE_V2_BLUEPRINT.md"
3. "NEXORA_MODULE_MIGRATION_MATRIX.md"
4. "NEXORA_ARCHITECTURE_DECISION_RECORDS.md"
5. "NEXORA_APPLICATION_WIDE_UI_UX_BLUEPRINT.md"
6. "NEXORA_SCREEN_AND_CONTROL_AUDIT.csv"
7. "NEXORA_FEATURE_IMPLEMENTATION_MATRIX.csv"
8. "NEXORA_BUG_AND_REGRESSION_REGISTER.md"
9. "NEXORA_MIGRATION_AND_DATA_SAFETY_PLAN.md"
10. "NEXORA_TEST_AND_DEVICE_QA_REPORT.md"
11. "NEXORA_RELEASE_ACCEPTANCE_REPORT.md"
12. Updated "AI_WORKFLOW/PROJECT_STATUS.md"

Feature implementation matrix

Every feature must have one of these statuses:

- FULLY_IMPLEMENTED_VERIFIED
- IMPLEMENTED_NOT_FULLY_VERIFIED
- PARTIALLY_IMPLEMENTED
- UI_ONLY
- NOT_IMPLEMENTED
- BROKEN
- BLOCKED

Include source file, method/class, test, preview status, export status and evidence.

Application-wide completion matrix

Report completion separately for:

- Authentication.
- Home.
- Projects.
- Media.
- Templates.
- AI Studio.
- Video Editor.
- Photo Editor.
- Voice Studio.
- Profile.
- Settings.
- Admin.
- Billing.
- Security.
- Diagnostics.
- OTA.
- Global UI/UX.
- Testing and reliability.

Do not use editor progress as a substitute for total application progress.

---

13. AUTONOMOUS EXECUTION RULES

Execute the task in phases.

After each phase:

1. Save a report.
2. Update project status.
3. Run relevant tests.
4. Create a recoverable checkpoint.
5. Verify the result.
6. Continue automatically when the phase passes.

Do not stop for routine approvals.

Stop only for:

- Destructive or irreversible operations.
- Production database changes.
- Real payment activation.
- Paid external services.
- Credentials or consent.
- Security-sensitive decisions that require owner approval.
- Genuine blockers that cannot safely be bypassed.

Do not claim a phase passed when its acceptance gate failed.

Do not make the owner repeat requirements already recorded in previous tasks.

---

14. FINAL ACCEPTANCE CRITERIA

TASK-0010 is NOT complete until all of the following are verified:

1. Entire application has been audited.
2. All old issues have been reconciled.
3. Existing implemented code has been inspected and repaired where defective.
4. Unimplemented features have been implemented or honestly documented as blocked.
5. All reachable application screens have a consistent redesigned identity.
6. Login and Home have received a complete redesign.
7. Application architecture has been modularized through safe migration.
8. Editor functionality has passed the applicable feature tests.
9. Preview and export parity is verified for supported features.
10. Project data remains compatible and recoverable.
11. No known critical or high-severity regression remains unresolved.
12. Security and updater protections remain intact.
13. Automated CI passes.
14. Real-device QA is completed or explicitly marked NOT RUN.
15. Release and OTA integrity are verified.

FINAL PRODUCT VISION

NEXORA must become a complete, premium, professional creator platform with a powerful CapCut-level editing experience, a polished application-wide interface, reliable architecture, real AI integration, professional creative tools, secure account management and production-grade reliability.

DO NOT DELIVER AN EDITOR-ONLY UPDATE.

DO NOT IGNORE OLD IMPLEMENTED CODE.

DO NOT LEAVE SMALL BUGS UNCHECKED.

DO NOT CLAIM UNIMPLEMENTED FEATURES AS COMPLETE.

Start by recovering all previous task history and auditing the actual latest source. Then execute the complete transformation autonomously, phase by phase.
