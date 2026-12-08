# Stage 04: Agent P1 Read-only Operations

Owner: Codex. Status: implemented; browser acceptance pending.

## Frontend workbench

- [x] Add a signed-in Agent workspace route and responsive conversation view.
- [x] Forward the current login credential through the Agent proxy.
- [x] Support SSE status/content/done events with stop, retry and JSON fallback.
- [x] Keep conversation content ephemeral and rotate the session when cleared.
- [x] Verify frontend unit tests, production build, page availability and Agent proxy health.
- [ ] Complete visual browser acceptance with a configured model key.

## Scope

- [x] Create an independent Java 17 / Spring Boot 3 `packing-agent` service.
- [x] Add shared Agent abstraction, strict structured route output and bounded orchestration.
- [x] Forward the authenticated request credential to the parking core without exposing it to prompts.
- [x] Add allow-listed read tools for garages, parking spots, devices and alarm events.
- [x] Provide synchronous JSON and SSE endpoints sharing validation and routing.
- [x] Add prompt resources and configuration samples without committing API keys.
- [x] Verify compilation and focused tests without requiring a live model.
- [x] Run a live startup and core-authentication check; real model evaluation requires a configured provider key.

## Acceptance

- Natural-language operation queries can use current business APIs and include the observation time.
- Missing or invalid parameters do not invoke the parking core.
- RouteAgent has no business tools and cannot perform writes.
- The model cannot choose the user identity; every tool call uses the inbound verified credential.
- Unsupported diagnosis, knowledge and inspection intents are reported as later-stage capabilities, not fabricated.

RAG and confirmed inspection writes remain P1-3; device diagnosis is implemented in P1-2, with live runtime acceptance pending local Winsock repair.

## Live model evidence

- 2026-09-20: `qwen3-max` synchronous query routed to `OPERATION_QUERY` and invoked the garage tool successfully.
- SSE returned `status`, incremental `content` and `done`; first event arrived in about 0.9 seconds in the local run.
- A diagnosis request routed to `DEVICE_DIAGNOSIS` and was rejected at the current capability boundary.
- Prompt wording was tightened after the first live answer inferred missing permission from an empty result and invented an observation timestamp.
