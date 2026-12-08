# Stage 09: Agent P2-2 Shared Task Context

Owner: Codex. Status: verified-focused.

## Goal and acceptance

- Hand completed specialist results to later specialists in the same composite request.
- Keep authorization and conversation identity unchanged across handoffs.
- Bound shared content and prevent intermediate model output from becoming a new instruction channel.
- Support the same behavior in synchronous and SSE processing.

## Delivered scope

- Added request-scoped `AgentTaskContext` with a task identifier and ordered `AgentTaskResult` entries.
- Each specialist receives the original question plus bounded results from completed specialists.
- Individual stored results are capped at 6,000 characters and total injected context at 12,000 characters.
- Shared text is explicitly marked as evidence rather than user instruction and cannot relax permissions, tool checks or human confirmation.
- Streaming output is accumulated only after emitted chunks complete, then handed to the next specialist.
- Composite route output now follows dependency order: operation query, device diagnosis, knowledge and inspection.

## Current boundary

- Handoff content is structured by specialist identity and timestamp but its payload remains text. Domain-specific evidence DTOs and reviewer validation remain later work.
- Execution is sequential. Parallel branches should be introduced only for specialists without data dependencies.
- Context is request-scoped and is not persisted as long-term memory.
- No test classes were added or edited by request.

## Verification evidence

- Offline main-source package succeeded with `-Dmaven.test.skip=true`.
- 43 main source files and 8 resources were packaged into the executable Agent JAR.
