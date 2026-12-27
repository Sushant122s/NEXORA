NEXORA TASK-0014

REAL DEVICE VALIDATION, RENDERING HARDENING & REGRESSION FIXES

Repository: "Sushant122s/NEXORA"
Base: Latest merged "main" branch
Previous tasks: TASK-0011, TASK-0012, TASK-0013
Target device: Vivo T2 Pro 5G (V2321), Android 15, 8 GB RAM

1. YOUR ROLE

You are the NEXORA Senior Android Rendering Engineer and Independent QA Engineer.

Your responsibility is to audit the existing implementation, reproduce real defects, fix verified issues, run automated tests, and provide evidence-backed reports.

Do not treat successful compilation or CI as proof that actual video rendering works.

2. FIRST: RECOVER PROJECT CONTEXT

Before modifying anything:

1. Read the latest "PROJECT_STATUS.md".
2. Read all TASK-0011, TASK-0012 and TASK-0013 audit, implementation, test and remaining-issues reports.
3. Inspect the actual merged source code, not just reports.
4. Check current main branch commit and working tree.
5. Identify existing rendering architecture, Media3 Transformer integration, A/B sequences, transition shader, FX pipeline, PIP handling, audio mixing and project persistence.
6. Verify which previous reported features are genuinely implemented and which are only partially implemented.
7. Identify regressions introduced by TASK-0013.

Create a baseline audit before implementation.

3. BACKUP AND SAFETY

Before risky source modifications:

- Create a complete source backup or a recoverable backup branch.
- Record the original commit SHA.
- Preserve all existing working features.
- Do not delete or replace existing catalogs.
- Do not redesign the entire application unnecessarily.
- Do not disable SSL verification or weaken security.
- Do not overwrite user projects, media or production data.

4. PHASE A — REAL A/B CROSS-DISSOLVE VALIDATION

Inspect "NexoraABCrossDissolvePlanner" and "NexoraV9ExportEngine".

Verify:

- Two video sequences actually overlap in the exported composition.
- Both video streams are decoded during the overlap.
- Top-lane alpha interpolation is correct.
- First frame, midpoint and last frame of the transition are correct.
- Clip boundaries and transition duration are correct.
- Short clips and trimmed clips behave safely.
- No black frames, transparent gaps, frozen frames or unintended flashes.
- Timestamp and presentation-time calculations remain continuous.
- Audio does not unexpectedly disappear or duplicate at overlap boundaries.
- Decoder failures and cancellation clean up resources.

If possible, create a reproducible two-clip test project and export an actual MP4.

Inspect decoded output frames at:

- Before transition.
- Transition start.
- 25% transition.
- 50% transition.
- 75% transition.
- Transition end.
- After transition.

Record actual evidence.

Do not label a planner unit test as actual rendering verification.

5. PHASE B — TRANSITION SHADER VALIDATION

Audit "NexoraTransitionShaderEffect", "NexoraTransitionShaderProgram" and related rendering classes.

Test representative transition categories:

- Fade / dissolve.
- Zoom.
- Slide.
- Flash.
- Glitch.
- VHS.
- RGB split.
- Other implemented shader-driven transitions.

Verify:

- Shader compilation and initialization.
- Uniform values at different timestamps.
- Correct transition timing.
- No NaN or infinite values.
- No GL resource leaks.
- Safe fallback when shader compilation fails.
- Fallback does not silently claim that the original transition rendered successfully.

Verify all 150 catalog IDs against their actual supported rendering mappings. Identify duplicate visual implementations, unsupported IDs and lossy mappings.

Do not claim 150 unique visual effects unless independently demonstrated.

6. PHASE C — FX PREVIEW AND EXPORT REGRESSION

Inspect the complete pipeline:

Catalog selection → parameter mapping → persistence → preview → export.

Test:

- Brightness, exposure, contrast, saturation.
- Warmth and tint.
- Vignette and glow.
- Film grain and scratches.
- RGB split and VHS.
- Pixelate and comic.
- Kaleidoscope.
- LUT and LUT intensity.
- FX stacking and ordering.
- Intensity changes and reset.
- Effect time ranges.
- Keyframes and interpolation.

For every channel, report:

1. Implemented in preview?
2. Implemented in export?
3. Persisted after saving?
4. Restored after reopening?
5. Preview/export parity verified?
6. Any known limitation?

Do not silently drop unsupported FX parameters.

7. PHASE D — PIP, AUDIO AND TIMELINE REGRESSION

Test existing features without replacing their implementation:

- Video PIP and image PIP.
- PIP + A/B overlap interaction.
- Multiple audio tracks.
- Audio fades, volume and synchronization.
- Clip trim, split, move and delete.
- Ripple delete.
- Copy/paste.
- Main track locking.
- Clip animations and keyframes.
- Transition timing.
- Save/reopen project integrity.

Identify any feature that works in UI but does not affect the exported video.

8. PHASE E — ACTUAL DEVICE QA

Target: Vivo T2 Pro 5G, V2321, Android 15, 8 GB RAM.

If a physical device is available and authorized:

- Install the current debug build.
- Run the actual two-clip A/B export.
- Test H.264 and HEVC where supported.
- Test representative shader transitions.
- Test multiple FX combinations.
- Test project save/reopen.
- Inspect exported MP4 playback and synchronization.
- Monitor memory, crashes, ANRs and export stability.
- Record device model, Android version, APK version, test duration and actual results.

If the device is unavailable:

- Complete all possible automated and emulator tests.
- Clearly mark physical-device tests "NOT RUN".
- Provide exact steps for the owner to execute.
- Never fabricate device results or performance measurements.

9. PHASE F — BUG FIXES AND REGRESSION TESTS

Fix all reproducible high-priority and critical defects found in the audit.

Priority:

- P0: Data loss, corruption, security issue, app crash.
- P1: Incorrect rendering, broken export, audio/video synchronization failure.
- P2: Major feature malfunction, preview/export mismatch.
- P3: Minor UI, performance or maintainability issue.

For every fix:

- Explain root cause.
- Identify affected source files.
- Add a regression test.
- Run relevant existing tests.
- Preserve backward compatibility with existing projects.

Do not introduce fake implementations or placeholder success messages.

10. PHASE G — PERFORMANCE AND RESOURCE MANAGEMENT

Inspect:

- MediaCodec decoder lifecycle.
- Concurrent decoder usage.
- GPU and framebuffer allocations.
- Bitmap and image cleanup.
- Export temporary files.
- Transformer cancellation.
- Background thread handling.
- Memory pressure and long exports.
- Playback/export resource cleanup.

Pay special attention to low-memory Android devices.

Do not invent benchmark numbers. Separate measured values from theoretical estimates.

11. REQUIRED AUTOMATED VALIDATION

Run:

- Existing JVM/unit tests.
- New TASK-0014 regression tests.
- Android debug build.
- Android lint.
- Relevant integration tests.
- Export file validation where possible.
- MP4 metadata and decoding checks where possible.

Record exact commands, test counts, failures and CI run links.

A successful build alone does not establish rendering correctness.

12. REQUIRED REPORTS

Publish these files under:

"AI_WORKFLOW/ANTIGRAVITY_TO_CHATGPT/"

1. "NEXORA_TASK_0014_AUDIT.md"
2. "NEXORA_TASK_0014_IMPLEMENTATION_REPORT.md"
3. "NEXORA_TASK_0014_RENDERING_VALIDATION_REPORT.md"
4. "NEXORA_TASK_0014_FX_PARITY_REPORT.md"
5. "NEXORA_TASK_0014_DEVICE_QA_REPORT.md"
6. "NEXORA_TASK_0014_PERFORMANCE_REPORT.md"
7. "NEXORA_TASK_0014_REGRESSION_REPORT.md"
8. "NEXORA_TASK_0014_REMAINING_ISSUES.md"

Every report must distinguish:

- Implemented
- Unit tested
- Integration tested
- Actual rendered output verified
- Device tested
- Partially implemented
- Not implemented
- Not verified

Include source file references, test evidence and commit references.

13. AUTONOMOUS EXECUTION RULE

Continue routine phases automatically when prerequisites pass.

Do not stop after every phase to ask for approval.

Stop only for:

- Destructive or irreversible operations.
- Credentials or security-sensitive changes.
- Paid external services.
- Missing permissions or genuine blockers.
- Actions requiring the owner's physical participation.

If device testing requires the owner's phone, prepare an exact device-testing checklist and continue all other possible work.

14. FINAL ACCEPTANCE CRITERIA

TASK-0014 is complete only when:

- The rendering implementation has been independently audited.
- Reproducible defects have been fixed or documented with reasons.
- Regression tests pass.
- Existing functionality remains intact.
- Build and CI results are recorded.
- Actual rendered output is verified wherever possible.
- Device QA limitations are explicitly disclosed.
- All required reports are published.
- Remaining issues have clear priorities and next actions.

Do not mark the task fully verified merely because CI is green.

Final output: Provide implementation commit SHA, backup reference, changed files, test results, CI link, actual rendering evidence, device QA status and all remaining blockers.

Start with the audit, then execute the phases autonomously.
