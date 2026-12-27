NEXORA TASK-0013

REAL VIDEO RENDERING, A/B TRANSITIONS & COMPLETE FX PIPELINE

ROLE: GitHub Task Publisher ONLY

Publish this exact development task to the designated NEXORA GitHub task folder using the existing task-only PR workflow.

Repository: "Sushant122s/NEXORA"

Do not modify application source code. Do not implement anything. Do not rewrite or simplify the requirements.

---

1. PRIMARY OBJECTIVE

Complete the actual rendering and integration gaps remaining after TASK-0011 and TASK-0012.

The goal is not to add another planner, catalog or UI demonstration.

The goal is to make supported effects and transitions work in actual video playback and exported video.

First inspect the latest repository state and existing TASK-0011/TASK-0012 implementations. Reuse existing architecture wherever appropriate.

2. PHASE A — REAL A/B VIDEO RENDERING

Implement actual simultaneous A/B video rendering.

Requirements:

- Connect the existing A/B overlap planner to the real rendering/export pipeline.
- Decode and render outgoing and incoming clips during the overlap.
- Implement actual pixel-level cross-dissolve.
- Support transition duration, clip boundaries and timeline timestamps.
- Handle short clips, missing frames, decoder failures and timestamp discontinuities.
- Preserve correct audio continuity and synchronization.
- Handle H.264 and HEVC where supported by the existing pipeline.
- Manage decoder lifecycle, buffers, surfaces and memory safely.
- Handle cancellation, export failure and resource cleanup.

Do not consider the transition complete merely because the planner calculates overlap correctly.

Acceptance requires actual rendered output evidence.

3. PHASE B — REAL TRANSITION RENDERING

Connect supported transition presets to actual per-frame rendering.

Requirements:

- Integrate the existing GLES transition shader.
- Implement actual frame-to-frame transition interpolation.
- Connect preset parameters and timing.
- Support the existing transition catalog without silently mapping unrelated presets.
- Handle shader compilation failures and device-specific GLES limitations.
- Provide a safe fallback only where technically valid.
- Verify output frames using framebuffer or decoded-frame comparisons.

4. PHASE C — COMPLETE FX PREVIEW AND EXPORT PARITY

Audit every supported FX parameter in the existing catalog and engine.

Requirements:

- Trace each parameter from preset selection to project persistence.
- Trace each parameter from project state to live preview.
- Trace each parameter from project state to final export.
- Implement missing rendering paths.
- Preserve effect stacking, order, intensity and time ranges.
- Preserve keyframes and parameter interpolation.
- Ensure unsupported parameters are explicitly reported.
- Avoid silently dropping parameters during export.
- Keep preview and export interpretation consistent.

Do not claim all 150 FX presets work simply because a resolver or color matrix test passes.

5. PHASE D — ANDROID COMPATIBILITY

Audit and verify supported Android API levels, particularly API 24–35.

Requirements:

- Verify the RenderEffect path on compatible Android versions.
- Provide a real rendering path for older Android versions.
- Verify TextureView/GLES integration.
- Handle device-specific decoder and GPU limitations.
- Avoid excessive frame allocation and memory leaks.
- Verify playback stability and export reliability.

Target device for physical testing:

Vivo T2 Pro 5G, 8 GB RAM.

If the device is unavailable, mark physical device testing NOT VERIFIED.

6. PHASE E — END-TO-END PROJECT TESTING

Test the following complete workflow:

1. Open a project.
2. Add two video clips.
3. Create an overlap.
4. Apply a cross-dissolve.
5. Apply another supported transition.
6. Apply multiple FX presets.
7. Change intensity and keyframes.
8. Preview the timeline.
9. Save the project.
10. Close and reopen the project.
11. Verify transition and FX identities and parameters.
12. Preview again.
13. Export the video.
14. Decode the exported file.
15. Inspect actual frames around transition boundaries.
16. Verify audio/video synchronization.
17. Compare preview and export results.

Add automated regression tests for the above workflows wherever feasible.

7. PHASE F — PERFORMANCE AND STABILITY

Investigate:

- Decoder resource exhaustion.
- GPU memory pressure.
- Frame drops.
- Export memory consumption.
- Long-duration rendering.
- Cancellation and cleanup.
- Playback/export synchronization.
- Crash and ANR risks.

Use measured results rather than assumptions.

8. PHASE G — LINT AND CODE QUALITY

Review the existing 255 lint warnings reported after TASK-0012.

- Categorize warnings by severity.
- Fix important correctness, lifecycle, performance and security warnings.
- Avoid unrelated risky refactoring.
- Document any intentionally retained warnings.

9. REQUIRED REPORTS

Create:

1. "NEXORA_TASK_0013_AUDIT.md"
2. "NEXORA_TASK_0013_IMPLEMENTATION_REPORT.md"
3. "NEXORA_TASK_0013_RENDERING_TEST_REPORT.md"
4. "NEXORA_TASK_0013_FX_PARITY_REPORT.md"
5. "NEXORA_TASK_0013_DEVICE_QA_REPORT.md"
6. "NEXORA_TASK_0013_PERFORMANCE_REPORT.md"
7. "NEXORA_TASK_0013_REMAINING_ISSUES.md"

Every report must distinguish:

- Implemented
- Partially implemented
- Not implemented
- Unit tested
- Integration tested
- Actual rendered output verified
- Device tested
- Not verified

Include source file paths, test names, commit references and reproducible evidence.

10. STRICT ENGINEERING RULES

- Inspect existing code before modifying it.
- Preserve all working features.
- Create backups before risky modifications.
- Do not duplicate existing catalogs or engines.
- Do not replace real rendering with placeholders.
- Do not fake pixel-level verification.
- Do not disable SSL verification or weaken security.
- Do not fabricate physical device results.
- Do not claim completion based only on successful compilation.
- Continue planned phases autonomously when prerequisites pass.
- Stop only for genuine blockers, destructive operations, credentials, security-sensitive changes or external paid commitments.

11. FINAL ACCEPTANCE CRITERIA

TASK-0013 is complete only when:

1. A/B transitions work in actual video rendering.
2. Supported transition presets render actual frames.
3. Supported FX parameters work in live preview and export.
4. Project persistence preserves all relevant settings.
5. Automated integration and rendering tests pass.
6. Performance and compatibility limitations are documented.
7. Physical device verification is reported honestly.
8. No important regression is introduced.

A green CI build alone is NOT sufficient.

The ultimate goal remains a genuinely functional, stable, professional CapCut-level Android video editor.

---

COPILOT PUBLISHING INSTRUCTIONS

1. Publish this exact task in the existing NEXORA task directory.
2. Follow the existing task-only Pull Request convention.
3. Preserve all technical requirements.
4. Do not modify application source code.
5. Do not perform implementation.
6. Return the exact PR URL, branch, task file path and commit SHA.
7. Wait for the established workflow.

You are the GitHub Task Publisher only.
