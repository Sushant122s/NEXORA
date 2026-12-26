TASK-0007 — NEXORA A–Z SMART BUG DETECTOR & DIAGNOSTIC CENTRE

Task ID: TASK-0007
Priority: CRITICAL
Target: NEXORA Professional Android Video Editor
Task File: "AI_WORKFLOW/CHATGPT_TO_ANTIGRAVITY/TASK-0007_SMART_BUG_DETECTOR.md"
Report File: "AI_WORKFLOW/ANTIGRAVITY_TO_CHATGPT/RPT-0008_SMART_BUG_DETECTOR.md"
Target OTA: "v10.0.20-production", versionCode "1020"

1. MISSION

Build a professional, integrated A–Z Smart Bug Detector inside NEXORA.

The user should be able to open the Bug Detector screen, tap one button called RUN FULL SYSTEM SCAN, and receive a detailed diagnostic report covering all supported application subsystems.

This must be a real diagnostic system, not a decorative UI, fake progress animation, random bug generator or hardcoded success screen.

First audit the existing NexoraBugDetector, crash reporting, event breadcrumbs, application architecture, project storage and CI diagnostic capabilities.

Reuse and improve existing systems instead of creating duplicate bug detectors.

2. USER EXPERIENCE

Create a dedicated screen accessible from Settings & Local Space and an appropriate visible diagnostic entry point.

Main screen must contain:

- RUN FULL SYSTEM SCAN button.
- Quick Scan option.
- Full Scan option.
- Last scan date and time.
- Overall system health.
- Critical, High, Medium and Low issue counts.
- New bugs.
- Previously known bugs.
- Resolved bugs.
- Regressed bugs.
- Skipped checks and reasons.
- Scan history.
- Share/Export Diagnostic Report.

During scanning, show real progress, current module, completed checks, failed checks and cancellation support.

Do not report 100% success if checks were skipped or could not run.

3. A–Z DIAGNOSTIC COVERAGE

Implement a modular diagnostic registry. Each module must report its actual check results.

A. Application and startup

- Startup failures.
- Activity lifecycle problems.
- Initialization failures.
- ANR/crash history where available.
- Main navigation integrity.

B. Media import

- Image, video and audio import.
- MIME detection.
- Content URI access.
- Permission expiry.
- Missing and inaccessible media.
- Unsupported/corrupt media handling.

C. Video player and preview

- ExoPlayer errors.
- Image-frame renderer.
- Freeze-frame renderer.
- Player state consistency.
- Seek and playback errors.
- Audio/video synchronization.
- Surface lifecycle.
- Preview recovery.

D. Timeline and editing

- Clip timing and duration.
- Split, trim and ripple operations.
- Track ordering.
- PIP layers.
- Overlay timing.
- Transitions.
- Keyframes.
- Undo/redo consistency.
- Project timeline validation.

E. Export and rendering

- Export preflight.
- Encoder availability.
- Codec and resolution compatibility.
- FPS validation.
- Filter graph validation.
- Audio/video synchronization.
- Storage availability.
- Cancellation and recovery.
- Output file integrity.

F. Audio

- Audio import and decoding.
- Waveform generation.
- Volume, mute and solo.
- Silence detection.
- Fade operations.
- Track synchronization.
- Unsupported audio handling.

G. Effects and visual processing

- Filters and effects.
- Color correction.
- LUT loading.
- Text and stickers.
- Image overlays.
- Transitions.
- Reverse and speed processing.

H. Project management

- Save/load integrity.
- Atomic persistence.
- Corrupt project detection.
- Missing media references.
- Autosave and recovery.
- Schema compatibility.

I. AI Lab

- AI feature availability.
- API configuration health without exposing keys.
- Offline functionality.
- Permission failures.
- Model/resource availability.
- Error handling.

J. Templates and assets

- Template loading.
- Asset availability.
- Broken references.
- Download integrity.
- Preview failures.

K. Storage and memory

- Free storage.
- Cache health.
- Temporary file accumulation.
- Bitmap/memory pressure.
- Resource leaks where detectable.
- Large-project stress indicators.

L. Network and backend

- Connectivity.
- API reachability.
- Authentication state.
- Timeout handling.
- Backend service health where safely accessible.
- Offline fallback behavior.

M. OTA and updates

- Update endpoint reachability.
- Manifest validity.
- Version consistency.
- Download integrity.
- Checksum verification.
- Installation readiness.
- Updater security configuration.

N. Permissions and Android compatibility

- Required runtime permissions.
- Scoped storage.
- Media access.
- Android SDK compatibility.
- Background processing restrictions.
- API-level compatibility risks.

O. Settings and local configuration

- Invalid configuration.
- Missing preferences.
- Broken settings.
- Theme persistence.
- Feature flag consistency.

P. Security and privacy

- Debug configuration checks.
- Insecure storage indicators.
- Exposed secrets detection where safely possible.
- Certificate verification configuration.
- Sensitive diagnostic data leakage.
- Permission and authentication configuration.

Q. Performance and stability

- Slow operations where measurable.
- Memory pressure.
- Repeated failures.
- ANR indicators.
- Large media handling.
- Cache growth.
- Resource cleanup.

R. Remaining application modules

Inspect every additional registered feature, screen, service, repository and background worker found during the source audit.

Do not stop at the listed modules. Generate a repository-derived module inventory and document unscannable areas.

4. NEW BUG DETECTION — MOST IMPORTANT

The detector must compare every scan with previous scan history.

Maintain separate classifications:

- NEW: First observed issue.
- KNOWN: Previously observed and still present.
- RESOLVED: Previously observed but no longer detected.
- REGRESSED: Previously resolved issue detected again.
- UNVERIFIED: Insufficient evidence to determine status.

Use stable issue fingerprints based on module, error signature, normalized stack information and affected operation.

Do not classify every repeated crash as a new bug.

Do not merge unrelated bugs merely because they have similar error messages.

Each finding must include:

1. Unique issue ID.
2. Severity.
3. Confidence.
4. Affected module.
5. Short description.
6. Technical evidence.
7. Reproduction information if available.
8. Probable root cause, clearly marked as confirmed or suspected.
9. Suggested fix.
10. Verification status.
11. First seen and last seen timestamps.

Never invent a detected issue.

5. DIAGNOSTIC ENGINE ARCHITECTURE

Create a modular architecture such as:

- "NexoraDiagnosticCoordinator"
- "NexoraDiagnosticRegistry"
- "NexoraDiagnosticCheck"
- "NexoraDiagnosticResult"
- "NexoraIssueFingerprint"
- "NexoraDiagnosticHistory"
- "NexoraDiagnosticReportExporter"

Use existing naming and architecture conventions where appropriate.

Each check must return one of:

- PASS
- FAIL
- WARNING
- SKIPPED
- NOT_SUPPORTED

Support asynchronous execution, progress reporting, cancellation and timeout protection.

Prevent duplicate concurrent scans.

A failed diagnostic check must not crash the application or corrupt the user's project.

6. SAFE SCANNING RULES

Full Scan must be non-destructive.

It must NOT:

- Delete projects or user media.
- Clear important caches automatically.
- Modify project files.
- Reset app settings.
- Change permissions automatically.
- Upload private media.
- Send API keys, tokens or credentials.
- Run destructive database operations.
- Trigger paid API requests.

Use read-only checks by default.

Where an active test requires temporary files, isolate them in a dedicated diagnostic cache and clean them up safely.

Do not execute production Supabase migrations.

7. DIAGNOSTIC REPORT AND SHARING

Generate a professional report in JSON and human-readable Markdown or TXT format.

Include:

- App version and device SDK.
- Scan ID and timestamp.
- Module coverage.
- Total checks.
- Passed, failed, warning and skipped counts.
- New/known/resolved/regressed issues.
- Severity and confidence.
- Technical evidence.
- Suggested remediation.
- Scan limitations.

Add Share Report functionality using Android's native sharing mechanism.

Redact sensitive values, private URI paths, credentials, tokens and personal media content.

Store scan history locally with bounded retention and an option for the user to clear diagnostic history.

Cloud upload must never happen automatically. It requires explicit user consent.

8. SOURCE-LEVEL CI DIAGNOSTICS

The on-device scanner cannot reliably inspect every source-code defect in the installed APK.

Therefore, integrate complementary repository-level diagnostics into GitHub Actions:

- Android Lint.
- Kotlin compilation.
- Unit and instrumentation tests where available.
- Dependency and compatibility checks.
- Manifest and permission checks.
- Release build verification.
- AAB validation where supported.
- Existing security checks.

Triage the existing 285 lint errors and 253 warnings.

Fix genuine runtime/API compatibility problems first. Do not suppress entire lint categories just to obtain a clean report.

Connect CI diagnostic findings to the same issue classification model where feasible, while clearly distinguishing source-level and device-level findings.

9. TESTING

Add tests covering:

- Every diagnostic result state.
- Full scan and quick scan.
- Scan cancellation.
- Scan timeout.
- Concurrent scan prevention.
- Issue fingerprint stability.
- NEW versus KNOWN classification.
- RESOLVED and REGRESSED classification.
- Duplicate detection.
- History persistence.
- Sensitive data redaction.
- Report generation.
- Corrupted project handling.
- Missing media.
- Player and export diagnostic checks.

Test on available Android configurations.

Do not claim physical device validation unless it actually happened.

10. PERFORMANCE AND RELIABILITY

- Run intensive checks away from the UI thread.
- Keep the screen responsive.
- Support scan cancellation.
- Avoid excessive battery and storage usage.
- Avoid loading entire large media files into memory.
- Bound diagnostic history.
- Protect against scan deadlocks.
- Do not interfere with active editing or exporting.
- If a check cannot safely run during active editing, defer or skip it with a clear reason.

11. OTA REQUIREMENT

Preserve the existing operational OTA architecture.

Target:

- "v10.0.20-production"
- versionCode "1020"

Publish only if all applicable release gates pass.

Automatically perform the existing version bump, signed APK generation, manifest update, checksum verification, release notes, publication and post-publication verification.

Never bypass signing or updater security.

12. AUTONOMOUS WORKFLOW

- Fetch latest merged PENDING task.
- Verify repository state and project status.
- Audit existing detector before implementation.
- Make backups before risky changes.
- Implement in safe phases.
- Run tests after each phase.
- Continue automatically when gates pass.
- Stop only for genuine blockers, destructive/irreversible actions, paid commitments, security-sensitive changes or required credentials/consent.
- Do not duplicate previously completed work.

Copilot remains uploader-only. Antigravity owns implementation and testing.

13. FINAL REPORT

Create:

"AI_WORKFLOW/ANTIGRAVITY_TO_CHATGPT/RPT-0008_SMART_BUG_DETECTOR.md"

Include:

- Existing detector audit.
- Architecture and files modified.
- All implemented diagnostic modules.
- Checks actually performed.
- Checks skipped and reasons.
- Known limitations.
- New/known/resolved/regressed test evidence.
- Test counts and exact results.
- CI links.
- Lint before/after counts.
- APK/AAB details.
- OTA verification.
- Device testing status.
- Remaining bugs and next recommended task.

Update "AI_WORKFLOW/PROJECT_STATUS.md".

DEFINITION OF DONE

TASK-0007 is complete only when:

1. A working RUN FULL SYSTEM SCAN button exists.
2. The scan checks real registered application modules.
3. Results show evidence, severity and confidence.
4. New and previously known bugs are correctly distinguished.
5. Resolved and regressed issues are tracked.
6. Reports can be shared safely.
7. Scanning does not damage projects or interrupt editing.
8. CI diagnostics complement on-device diagnostics.
9. Automated tests and release gates pass.
10. Final report and project status are updated.

Final objective: The user should be able to open NEXORA, tap one button, and get an honest, detailed A–Z health report of everything the installed application can actually inspect.
