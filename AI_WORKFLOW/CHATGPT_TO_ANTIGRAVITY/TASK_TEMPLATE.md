# TASK-XXXX: <Short Task Title>

- **Task ID:** `TASK-XXXX`
- **Created By:** ChatGPT
- **Created Date:** `YYYY-MM-DD`
- **Priority:** `HIGH` | `MEDIUM` | `LOW`
- **Status:** `PENDING`
- **Base Branch / Commit:** `main` (`<commit-sha>`)
- **Supersedes:** `NONE` (or `TASK-XXXX`)

## Objective
<Clear, unambiguous description of what Antigravity must accomplish.>

## Scope / Allowed Files
- `<path/to/file1>`
- `<path/to/file2>`

## Do Not Touch
- Do not modify files outside scope above.
- Do not run local Gradle builds or local APK signing (GitHub Actions only).
- Do not alter `release` / `playRelease` build types, CI artifact names (`nexora-release-bundle`, `app-release.apk`, `latest.json`), or `applicationId` (`com.nexora.standalone.v6`).
- Do not commit secrets, API keys, passwords, keystores, or `local.properties`.

## Detailed Requirements
1. <Requirement 1>
2. <Requirement 2>

## Acceptance Criteria
- [ ] <Measurable condition 1>
- [ ] <Measurable condition 2>

## Verification & Reporting
- Required checks / GitHub Actions workflow expectations: `<e.g. testDebugUnitTest + assembleDebug on push to main>`
- Save execution report to: `AI_WORKFLOW/ANTIGRAVITY_TO_CHATGPT/RPT-XXXX_<SLUG>.md`
- Update `AI_WORKFLOW/PROJECT_STATUS.md`
