# Antigravity → ChatGPT Report Outbox

Antigravity writes every completed, blocked, or failed execution report into this folder using sequential unique IDs:

- Format: `RPT-0001_<SHORT_UPPER_SLUG>.md`
- Copy [REPORT_TEMPLATE.md](REPORT_TEMPLATE.md) for every report.
- Never overwrite historical reports.
- Include only real, verified test/CI outputs, exact changed files, errors/blockers, and pending tasks. Never fabricate results.
