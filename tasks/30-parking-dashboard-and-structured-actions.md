# Parking Dashboard and Structured Actions

Status: implementing

## Goal

- Add a single-garage operations dashboard with live spot-state totals and device/alarm indicators.
- Connect active alarm diagnosis, confirmation-gated inspection creation, and reason-required manual alarm closure.
- Add context-aware actions from structured Agent results to the relevant parking operations pages.

## Acceptance

- Garage choices and all displayed data are restricted by existing garage grants.
- Dashboard values are sourced from Core; no demo values or LLM-calculated counts.
- Live refresh and manual refresh update counts, paged spot states, and active alarms.
- Alarm diagnosis creates the existing persistent resolution record; inspection orders require human confirmation; closing an alarm requires an operator reason.
- The Agent workspace offers business actions matching the completed Agent types.
- Existing frontend tests and production build pass; affected Core and Agent modules compile/test.

## Constraints

- No production database writes or migration execution.
- Do not create schema or menu changes unless existing contracts prove insufficient.
- Preserve all unrelated user worktree edits.

## Progress

- Added a garage-scoped dashboard tab with Core summary metrics, paged spot state, active alarms, manual refresh, and 15-second polling while visible.
- Added permission-gated spot state changes with confirmation and plate-number input when marking a spot occupied; added reason-required alarm closure and direct alarm diagnosis from the dashboard.
- Added Agent-result actions based only on completed structured `agentType` values; no IDs are inferred from answer text.
- Validation: frontend Node suite passed (9/9); Vue production build succeeded with only existing asset-size warnings; offline Maven reactor test for `parking-business` and required modules passed (31 tests, 4 MySQL integration tests skipped by environment).
- `git diff --check` reported whitespace already present in unrelated modified log files; the directly changed tracked workspace component passes the scoped whitespace check.
- Runtime database and permission-role acceptance remain pending. The existing development server answers HTTP 200 at `http://127.0.0.1:5175/`; interactive browser flows were not exercised, and no database migration or write was performed.
