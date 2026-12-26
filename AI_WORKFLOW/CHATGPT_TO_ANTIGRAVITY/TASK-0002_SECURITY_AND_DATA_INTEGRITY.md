TASK-0002 — SECURITY AND DATA INTEGRITY HARDENING

Priority: CRITICAL
Status: PENDING
Linked Audit: RPT-0002
Target: Current latest main branch

OBJECTIVE

Fix the verified security and data-integrity vulnerabilities identified in RPT-0002 without breaking existing NEXORA functionality.

REQUIRED WORK

1. APK updater:

- Fix Android API 24–27 signing certificate compatibility.
- Make certificate verification fail-closed.
- Reject missing or unexpected certificates.
- Safely validate redirects and download hosts.
- Add regression tests.

2. Gemini API key security:

- Remove plaintext SharedPreferences fallback.
- Use Android Keystore-backed KeyVault.
- Correct clear/remove behavior.
- Handle unavailable encryption securely without exposing keys.

3. Supabase security:

- Review AdminRepository RPC contracts against the actual SQL definitions.
- Correct parameter names and response mapping.
- Validate admin inputs.
- Review SECURITY DEFINER function grants.
- Restrict unauthorized PUBLIC/anon execution.
- Add audit_logs immutability protection where appropriate.
- Do not execute production database migrations.

4. Session and authentication:

- Remove permissive entitlement defaults on sync failure.
- Make logout network operations safe off the main thread.
- Preserve legitimate offline behavior without granting unauthorized privileges.

5. Project data integrity:

- Replace collision-prone project filename generation.
- Implement safe atomic project writes and recovery.
- Preserve backward compatibility with existing projects.
- Add tests for corruption, interrupted writes and recovery.

6. Testing:

- Add focused regression tests for every corrected issue.
- Use existing repository test conventions.
- Do not claim device testing unless performed.
- Follow the GitHub Actions-only build/test policy.

STRICT SAFETY RULES

- Inspect current main before editing.
- Check existing local implementation drafts carefully; never blindly cherry-pick or overwrite.
- Do not modify release tags, APKs, signing keys or credentials.
- Do not expose secrets.
- Do not execute production Supabase migrations.
- Do not perform unrelated UI redesign or feature development.
- Do not delete legacy code in this task.
- Do not force-push or reset unrelated changes.
- Preserve existing project compatibility.

ALLOWED CHANGES

Relevant security, authentication, persistence and test source files, plus reviewed SQL migration files and workflow documentation.

Do not change release configuration or application identity.

REQUIRED REPORT

Create:
AI_WORKFLOW/ANTIGRAVITY_TO_CHATGPT/RPT-0003_SECURITY_AND_DATA_INTEGRITY.md

Include:

- Every vulnerability investigated.
- Exact files and methods changed.
- Before/after behavior.
- SQL changes and deployment requirements.
- Regression tests added and actual CI evidence.
- Any unresolved issue.
- Commit SHA and changed-file list.
- Confirmation that release signing and credentials were untouched.

Also correct PROJECT_STATUS.md:

- PR #1 is MERGED, not open.
- Record TASK-0002 status accurately.
- Set next task ID TASK-0003 and report ID RPT-0004 only after this task is genuinely completed.

Do not claim completion until all acceptance criteria are satisfied.

The implementation must be incremental, testable and backward-compatible.
