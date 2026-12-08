# Stage 08: Agent P2-1 Supervisor Orchestration

Owner: Codex. Status: verified-focused.

## Goal and acceptance

- Replace the single-intent rejection branch with centralized specialist-agent orchestration.
- Preserve existing single-agent HTTP behavior and inspection human-confirmation boundaries.
- Execute up to the configured route limit in route order and expose each specialist's SSE lifecycle.

## Delivered scope

- Added `AgentSupervisor`, which discovers registered specialist `Agent` beans by `AgentTypeEnum`.
- Synchronous composite requests execute each specialist in route order and return labeled result sections.
- Streaming composite requests emit status, content and done events for each specialist in route order.
- `ParkingWorkflowOrchestrator` now handles both single and composite route decisions through the supervisor.

## Current boundary

- This is deterministic centralized orchestration. Specialists receive the original request independently; shared typed task state, result handoff, parallel branches and a reviewer Agent remain later P2 work.
- Inspection chat remains draft-only. Database creation and BPMN handoff still require the existing explicit confirmation endpoints.
- No test classes were added or edited by request.

## Verification evidence

- Main-source offline package succeeded with `-Dmaven.test.skip=true`; 41 main source files were compiled and the executable JAR was produced.
- The project `-SkipTests` script still compiles existing test sources and fails because two historical FakeBusiness implementations do not implement the previously added `submitInspectionAudit` contract. This pre-existing test-contract gap was not changed in this stage.
