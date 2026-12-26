# NEXORA `AI_WORKFLOW` — ChatGPT ↔ Antigravity Communication Bridge

This directory is the permanent, version-controlled handoff bridge between **ChatGPT** (planning, task specs, reviews) and **Antigravity** (repository inspection, code execution, verification, reporting) for `https://github.com/Sushant122s/NEXORA`.

## Folder Structure

```text
AI_WORKFLOW/
├── README.md                          # Operating protocol & ID rules (this file)
├── PROJECT_STATUS.md                  # Live repo snapshot, task history, report history, pending queue
├── CHATGPT_TO_ANTIGRAVITY/
│   ├── README.md                      # Instructions for posting tasks
│   ├── TASK_TEMPLATE.md               # Copy this template for every new task
│   └── TASK-XXXX_<SLUG>.md            # Sequential task files created by ChatGPT
└── ANTIGRAVITY_TO_CHATGPT/
    ├── README.md                      # Instructions for posting reports
    ├── REPORT_TEMPLATE.md             # Copy this template for every execution report
    └── RPT-XXXX_<SLUG>.md             # Sequential report files created by Antigravity
```

## Unique ID & History Rules

1. **Tasks (ChatGPT → Antigravity):**
   - Filename format: `TASK-0001_<SHORT_UPPER_SLUG>.md` (4-digit zero-padded, monotonically increasing).
   - Never reuse or overwrite an existing `TASK-XXXX` file. To revise or cancel, create a new task referencing `Supersedes: TASK-XXXX` and mark the old task's status in `PROJECT_STATUS.md`.
2. **Reports (Antigravity → ChatGPT):**
   - Filename format: `RPT-0001_<SHORT_UPPER_SLUG>.md` (4-digit zero-padded, monotonically increasing).
   - Every report must reference its `Task ID` (or `BOOTSTRAP` for initial setup).
   - Never overwrite historical reports.
3. **Status Values:**
   - `PENDING` — Ready for Antigravity to execute.
   - `IN_PROGRESS` — Currently being executed.
   - `COMPLETED` — Finished, verified, and reported.
   - `BLOCKED` — Waiting on credentials, permissions, user approval, or external blocker.
   - `FAILED` — Execution or verification failed; details recorded in report.
   - `SUPERSEDED` — Replaced by a newer task ID.

## Standard Execution Loop (Antigravity)

Whenever asked to process the workflow:
1. Run `git fetch origin` and sync `main` safely without discarding local work.
2. Read `AI_WORKFLOW/PROJECT_STATUS.md` and inspect `AI_WORKFLOW/CHATGPT_TO_ANTIGRAVITY/` for the latest `PENDING` task.
3. Verify the task's **Scope / Allowed Files** and **Do Not Touch** rules before editing anything.
4. Execute **only** what the task specifies — never modify unrelated source code, features, or configuration without explicit task instruction.
5. Run required verification:
   - **Strict NEXORA rule:** Do **NOT** run local Gradle builds or local APK signing. Builds and JUnit tests run on GitHub Actions upon pushing to `main` (and release builds on version tags).
   - Always record the **actual** test/CI result or state `NOT RUN LOCALLY (CI pending)` — never fabricate passing tests.
6. Create the next sequential report `AI_WORKFLOW/ANTIGRAVITY_TO_CHATGPT/RPT-XXXX_<SLUG>.md` documenting:
   - Updated / added / deleted files
   - Exact commit SHA(s)
   - Test & CI results (real output / run URL / status)
   - Errors, warnings, or blockers encountered
   - Clear pending / recommended next tasks for ChatGPT
7. Update `AI_WORKFLOW/PROJECT_STATUS.md` (Task History, Report History, Repo State, Pending Items).
8. Commit and push to `origin/main`, then verify the pushed files on GitHub.

## Non-Negotiable Repository Guardrails

- **Do NOT modify existing NEXORA source code, features, or configuration** unless an explicit `TASK-XXXX` instructs it.
- **Never commit secrets:** keystores (`.jks`, `.keystore`), passwords, API keys, tokens, `.env`, or `local.properties`.
- **Keep both build variants intact:** `release` (keeps `REQUEST_INSTALL_PACKAGES`) and `playRelease` (strips `REQUEST_INSTALL_PACKAGES`).
- **Keep CI artifact names unchanged:** `nexora-release-bundle`, `app-release.apk`, `latest.json`.
- **Keep `applicationId` unchanged:** `com.nexora.standalone.v6` (`namespace`: `com.acf.standalone`).
- **Honest reporting only:** If any permission, CI failure, or technical blocker occurs, document it plainly — never report fake success.
