TASK-0003: EXPORT PARITY & EDITOR RELIABILITY

Assigned to: Antigravity
Project: NEXORA Android Video Editor
Priority: HIGH
Mode: Autonomous implementation, testing and reporting.

1. Primary Objective

Improve NEXORA's actual video editing and export reliability. Fix the identified bugs without damaging existing working features, architecture, OTA updater, authentication, project compatibility or existing rendering pipelines.

First inspect the latest "main" branch, "RPT-0002", "RPT-0003", and current source code. Verify every reported issue before modifying it.

2. Required Fixes

A. Multi-Clip Export Effects — BUG-002

- Fix effects not being applied correctly to second and subsequent clips.
- Ensure every clip's effects, filters, transformations and time ranges are respected.
- Maintain correct clip ordering and timeline timing.
- Verify transitions and effect boundaries.
- Ensure preview and exported output remain consistent.

B. Speed and Duration — BUG-012

- Fix speed-adjusted "probedDurationMs" calculations.
- Verify normal, slow-motion and fast-motion clips.
- Ensure audio/video synchronization and timeline positioning.
- Prevent incorrect export duration.

C. Resource Leak — BUG-014

- Fix "MediaMetadataRetriever.release()" handling using safe cleanup, including exception paths.
- Inspect related media resource lifecycles.
- Prevent unnecessary memory/resource retention.

D. Optical Flow UX — BUG-008

- Inspect the current Optical Flow implementation.
- Do not advertise a feature as functional if it is only a placeholder.
- Either implement the actual supported behavior or clearly label unsupported functionality.

E. Editor Cover Frame — BUG-009

- Fix the Cover Frame save functionality.
- Ensure selected frames are actually saved and correctly associated with the project.
- Verify persistence after closing and reopening the project.

F. Audio Waveform — BUG-011

- Inspect waveform generation and fallback behavior.
- Remove misleading fake waveform behavior.
- Ensure loading, unavailable and error states are clearly represented.
- Preserve accurate waveform data when available.

G. Optional Password Policy — BUG-015

- Inspect the current password policy.
- Consider upgrading minimum password length to 8 characters with clear validation.
- Preserve compatibility with existing accounts.
- Do not introduce a breaking authentication change.

3. Additional Engineering Requirements

- Inspect related rendering, timeline, audio and project-persistence code.
- Avoid duplicate implementations.
- Preserve backward compatibility.
- Prevent regressions in existing editing features.
- Add meaningful regression tests for every fix.
- Test edge cases, invalid inputs, empty media and interrupted operations.
- Do not use fake test results or claim untested functionality is complete.
- Do not delete legacy code without proving it is safe to remove.
- Do not perform unrelated redesigns.

4. Professional Editor Quality

Where directly related to these fixes, improve:

- Clear loading and processing states.
- Accurate error messages.
- Consistent preview/export behavior.
- Safe handling of unsupported media.
- Reliable project save and recovery.

Do not add superficial buttons or fake features just to increase the feature count.

5. OTA AND RELEASE REQUIREMENT — PERMANENT RULE

Existing NEXORA OTA works. Preserve its current implementation.

For this task and future release-ready development:

- Automatically include completed and tested changes in the existing OTA release workflow.
- Update versionName and versionCode correctly.
- Preserve signing identity and existing release configuration.
- Generate the compatible release APK.
- Publish the required release metadata, checksum and update notes through the existing pipeline.
- Verify the published release and updater compatibility.
- Never publish incomplete or untested work.
- Do not silently change signing credentials or OTA endpoints.
- Do not create a release if CI, tests, signing or verification fails.

For this task, if all release gates pass, prepare and publish the next compatible release ("10.0.15-production", versionCode "1015") using the existing release process. Do not modify signing secrets or execute local APK signing.

The user will manually open NEXORA and press Check for Update to verify installation.

6. Strict Safety Rules

- Never force-push, reset or overwrite unrelated work.
- Do not expose credentials or API keys.
- Do not execute production Supabase migrations.
- Do not modify working OTA security logic without a verified defect.
- Do not break existing project files.
- Preserve backups before risky modifications.
- Work only within the authorized scope.

7. Testing and Verification

Use GitHub Actions according to the repository's existing CI-only build/test policy.

Required:

- Unit tests.
- Regression tests for fixed bugs.
- Debug APK build.
- Release APK build and publication if all release gates pass.
- Verify version metadata and OTA manifest.
- Inspect CI logs and report actual results.

Real-device testing must be marked NOT RUN unless genuinely performed.

8. GitHub Workflow

- Work from the latest "main".
- Keep changes isolated and reviewable.
- Do not overwrite another agent's work.
- Commit implementation changes.
- Update "AI_WORKFLOW/PROJECT_STATUS.md".
- Correctly record the task and release status.
- Preserve all previous reports.

9. Required Final Report

Create:

"AI_WORKFLOW/ANTIGRAVITY_TO_CHATGPT/RPT-0004_EXPORT_PARITY_AND_EDITOR_RELIABILITY.md"

Include:

1. Every verified bug and its root cause.
2. Before/after implementation details.
3. Exact changed files and methods.
4. Tests added and actual results.
5. GitHub Actions run links.
6. APK/release information, if published.
7. OTA manifest verification.
8. Remaining bugs and limitations.
9. Device testing status.
10. Commit SHA.
11. Confirmation that unrelated systems were preserved.

Update "PROJECT_STATUS.md" with accurate completion status and the next task ID ("TASK-0004") only after genuine completion.

10. Autonomous Execution Rule

Complete all authorized phases without repeatedly asking the user for approval.

Continue automatically through implementation, tests, fixes, verification and reporting.

Stop only for genuine blockers, destructive or irreversible actions, missing credentials/consent, security-sensitive decisions or external commitments.

Never report success without evidence.

FINAL TARGET: Make NEXORA's editing and exported output reliable, consistent and progressively closer to professional CapCut-level functionality.
