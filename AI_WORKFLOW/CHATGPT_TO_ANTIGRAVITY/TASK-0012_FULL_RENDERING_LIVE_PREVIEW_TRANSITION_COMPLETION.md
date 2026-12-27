NEXORA TASK-0012

FULL RENDERING, LIVE PREVIEW & TRANSITION COMPLETION

PRIMARY OBJECTIVE

Complete the remaining real-world integration gaps identified after TASK-0011.

Do not recreate TASK-0011 implementations. Audit and improve the existing code.

PHASE 1 — A/B TRANSITION RENDERING

- Implement actual simultaneous A/B clip rendering.
- Support proper clip overlap and transition duration.
- Implement real pixel-level cross-dissolve and supported transition effects.
- Handle short clips, missing frames, decoder failures and timeline boundaries.
- Ensure audio continuity during transitions.
- Verify actual exported frames, not only transition-planner calculations.

PHASE 2 — REAL-TIME FX PREVIEW

- Integrate all supported FX channels into actual playback preview.
- Implement proper GLES/shader rendering where appropriate.
- Maintain consistent parameter interpretation between preview and export.
- Handle effect stacking, ordering, time ranges and keyframes.
- Avoid unnecessary frame processing and memory allocation.
- Test performance on constrained Android devices.

PHASE 3 — TRANSITION SHADER COMPLETION

- Implement remaining per-frame shader effects.
- Integrate RGB split, VHS, exposure, vignette and other supported transition parameters.
- Ensure transition timing and interpolation are correct.
- Verify actual rendered frames.

PHASE 4 — VISUAL PRESET PREVIEW

- Create meaningful visual thumbnails for FX, animations and transitions.
- Provide accurate preset names and categories.
- Implement real preview playback where appropriate.
- Ensure thumbnails and previews represent actual preset behavior.
- Avoid fake or decorative thumbnails that do not match rendering.

PHASE 5 — END-TO-END INTEGRATION

Test the complete workflow:

1. Open an existing project.
2. Select a clip.
3. Apply an FX preset.
4. Apply an animation.
5. Add a transition between clips.
6. Preview the result.
7. Save the project.
8. Close and reopen the project.
9. Confirm all preset identities and parameters remain intact.
10. Preview again.
11. Export the final video.
12. Compare preview and exported results.

PHASE 6 — DEVICE QA

Target device: Vivo T2 Pro 5G, 8 GB RAM.

Verify:

- Playback stability.
- Decoder resource management.
- Memory usage.
- Rendering performance.
- Transition accuracy.
- FX preview.
- Export reliability.
- Project persistence.
- Crash and ANR behavior.

If the physical device is unavailable, explicitly report device QA as NOT VERIFIED. Never fabricate device results.

PHASE 7 — TESTING & HARDENING

- Add meaningful unit tests.
- Add integration tests.
- Add rendering regression tests.
- Add preview/export consistency tests.
- Test short clips and edge cases.
- Fix regressions.
- Preserve backward compatibility.
- Run relevant Android builds and CI checks.
- Resolve important warnings where practical.

REQUIRED REPORTS

Create:

1. "NEXORA_TASK_0012_AUDIT.md"
2. "NEXORA_TASK_0012_IMPLEMENTATION_REPORT.md"
3. "NEXORA_TASK_0012_TEST_REPORT.md"
4. "NEXORA_TASK_0012_DEVICE_QA_REPORT.md"
5. "NEXORA_TASK_0012_REMAINING_ISSUES.md"

Every report must distinguish:

- Implemented
- Partially implemented
- Not implemented
- Tested
- Not tested
- Device verified
- Device not verified

STRICT ENGINEERING RULES

- Inspect current source before modification.
- Preserve all existing working features.
- Create backups before risky changes.
- Reuse existing TASK-0011 architecture.
- No duplicate catalogs or unnecessary engines.
- No fake functionality.
- No cosmetic-only completion claims.
- Do not weaken security.
- Do not claim successful rendering without actual rendering evidence.
- Continue planned phases autonomously when prerequisites pass.
- Stop only for genuine blockers or actions requiring explicit consent.

FINAL ACCEPTANCE CRITERIA

TASK-0012 is complete only when the supported rendering, preview and transition functionality works through actual application workflows, relevant tests pass, and remaining limitations are documented honestly.

A successful build alone is not sufficient.

The final target remains a genuinely functional, stable, professional CapCut-level Android video editor.
