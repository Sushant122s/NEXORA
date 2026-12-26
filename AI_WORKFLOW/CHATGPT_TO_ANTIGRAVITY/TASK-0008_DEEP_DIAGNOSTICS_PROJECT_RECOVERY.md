TASK-0008 — NEXORA DEEP DIAGNOSTICS, FORENSIC BUG ANALYSIS & PROJECT RECOVERY

Priority: CRITICAL
Target: NEXORA Smart Bug Detector
Report: "AI_WORKFLOW/ANTIGRAVITY_TO_CHATGPT/RPT-0009_DEEP_DIAGNOSTICS.md"
Target OTA: "v10.0.21-production", versionCode "1021"

MISSION

Upgrade the existing A–Z Smart Bug Detector into a genuinely deep diagnostic and forensic reporting system.

The current Full Scan detected 5 corrupt project JSON files out of 10 but did not identify their filenames, exact parsing errors, line/column positions, backup health or individual recovery status.

This level of reporting is insufficient.

The detector must explain WHAT is wrong, WHERE it is wrong, WHY it may have happened, HOW serious it is, and WHAT evidence supports the diagnosis.

1. PROJECT FILE FORENSIC ANALYSIS

For every project file, inspect independently:

- Exact filename and safe relative path.
- File size and modification timestamp.
- JSON syntax validity.
- Exact parser exception.
- Line and column number.
- Character offset where available.
- Expected and actual JSON structure.
- Missing required fields.
- Invalid field types.
- Null or empty critical values.
- Duplicate or inconsistent identifiers.
- Schema version.
- Migration compatibility.
- SHA-256 integrity hash.
- Referenced media availability.

Do not merely return a total corrupt-file count.

Produce a separate result for every project.

2. BACKUP AND RECOVERY ANALYSIS

Inspect available ".bak" files independently.

Report:

- Whether a backup exists.
- Whether its JSON is valid.
- Whether its schema is supported.
- Whether its integrity hash is valid.
- Whether recovery is technically possible.
- Which version would be restored.
- Whether any project data could be lost.

Do not automatically restore, overwrite or delete anything.

Provide a recovery recommendation for each affected project.

Require explicit user confirmation before any destructive or irreversible recovery operation.

3. V1 TO V2 MIGRATION AUDIT

The previous scan reported:

- Total files: 10.
- Corrupt files: 5.
- Legacy V1 files: 8.

Determine:

- How many V1 files are valid.
- How many V1 files are corrupt.
- How many can be migrated safely.
- Whether migration preserves clips, tracks, effects, PIP, audio and export settings.
- Whether migration changes original files.
- Whether backup and rollback work.

Test migrations using temporary copies, never original user projects.

4. A–Z DEEP DIAGNOSTICS

Extend detailed reporting to every registered subsystem:

- App startup and lifecycle.
- Media import and URI access.
- Player and image renderer.
- Timeline and clip operations.
- PIP and overlays.
- Effects and transitions.
- Audio and waveform.
- Export and FFmpeg.
- Project save/load and recovery.
- AI features.
- Templates and assets.
- Storage and cache.
- Memory and resource lifecycle.
- Network and backend configuration.
- OTA and update security.
- Android permissions and compatibility.
- Settings and configuration.
- Security and privacy.
- Performance and stability.
- All other discovered repository modules.

For each check, report the exact test performed, result, evidence, limitation and recommended action.

Do not claim a module is fully healthy merely because its basic availability check passes.

5. ROOT CAUSE ANALYSIS

Every detected issue must contain:

- Issue ID.
- Severity.
- Confidence.
- Affected file/module.
- Exact failure.
- Evidence.
- Confirmed or suspected root cause.
- Reproduction steps if available.
- Potential user impact.
- Recommended correction.
- Verification status.

Clearly distinguish confirmed causes from hypotheses.

6. REPORT DEPTH

Generate a detailed report in JSON and human-readable Markdown/TXT.

Include:

1. Executive summary.
2. Complete subsystem inventory.
3. Every individual check.
4. Every failed check.
5. Every warning.
6. Every skipped or unsupported check and reason.
7. Exact file-level failures.
8. Stack traces and parser details where safe.
9. New/known/resolved/regressed issue comparison.
10. Recovery assessment.
11. Risk ranking.
12. Recommended fix sequence.

Add an expandable detail view inside the app so the user can inspect each issue without exporting the report.

7. DIAGNOSTIC ENGINE IMPROVEMENTS

- Use structured diagnostic result models.
- Capture exact exceptions and causes.
- Add bounded technical breadcrumbs.
- Include safe relative file references.
- Include per-check timestamps and durations.
- Add diagnostic timeout and cancellation.
- Prevent diagnostic crashes.
- Preserve sensitive-data redaction.
- Never expose API keys, credentials or private media contents.

8. TESTING

Create regression tests for:

- Invalid JSON syntax.
- Truncated JSON.
- Missing required fields.
- Invalid schema.
- Legacy V1 migration.
- Valid and corrupt backups.
- Missing media references.
- Hash mismatches.
- Recovery rollback.
- Diagnostic classification.
- Report accuracy and redaction.

Use synthetic temporary projects for corruption tests.

Never corrupt real user projects to test the detector.

9. EXISTING ISSUE FIXES

Investigate the actual five corrupt project files identified by scan SCN-29FC13CF.

Do not assume they are all caused by the same bug.

Preserve all original project data.

Fix the actual persistence or migration defects only after evidence confirms the root cause.

10. RELEASE AND SAFETY

Preserve existing OTA architecture.

Target v10.0.21-production / versionCode 1021.

Run applicable unit tests, debug/release builds, lint and CI diagnostics.

Publish only after release gates pass.

Do not execute production Supabase migrations, expose secrets or perform destructive project recovery.

Continue autonomously through safe implementation phases.

11. FINAL REPORT

Create "RPT-0009_DEEP_DIAGNOSTICS.md".

Update PROJECT_STATUS.md.

Document exact files inspected, exact failures, root causes, fixes, tests, limitations, release evidence and device verification status.

DEFINITION OF DONE

The user must be able to tap RUN FULL SYSTEM SCAN and inspect detailed, evidence-backed findings for every supported check.

A report saying only "5 corrupt files found" is NOT acceptable.

The detector must identify each affected file, explain the exact failure and provide a safe recovery assessment.

Final goal: NEXORA must diagnose problems like a professional engineering diagnostic tool, not just display a basic health score.
