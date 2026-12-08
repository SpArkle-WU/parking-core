# Stage 08: Agent P1-5 Inspection Audit Handoff

Owner: Codex. Status: verified-focused.

## Delivered scope

- Added `POST /api/agent/inspection/submit-audit`.
- Added a business client contract for the existing Core endpoint `/business/inspectionOrder/submitAudit/{id}`.
- Revalidated the authenticated Agent caller before forwarding the request.
- Kept garage and assignee authorization in Core, where the existing BPMN service checks the work order scope and assignee garage access.

## Request example

```json
{
  "orderId": 1701,
  "assigneeId": 1
}
```

The endpoint only starts the existing audit process. It does not approve the work order or bypass the Core workflow.

## Constraints

- The confirm endpoint still creates an initial-status work order; this endpoint is a separate explicit approval handoff.
- No test classes were added by request.

## Verification evidence

- Java 17 offline package succeeded with `-Dmaven.test.skip=true`.
- 40 main source files compiled and the executable Agent JAR was repackaged.
