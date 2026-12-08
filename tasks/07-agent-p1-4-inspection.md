# Stage 07: Agent P1-4 Inspection Draft and Confirmation

Owner: Codex. Status: verified-focused.

## Delivered scope

- Added `InspectionAgent` and the `INSPECTION` synchronous/SSE route.
- Added `POST /api/agent/inspection/draft` for a non-persistent, human-reviewable draft.
- Added `POST /api/agent/inspection/confirm` for one-time confirmed creation through the existing business API.
- Bound confirmation tokens to the authenticated user, limited them to ten minutes, and removed them after successful creation.
- Added the business client POST contract without adding write tools to read-only diagnosis or knowledge agents.

## Request examples

Draft body:

```json
{
  "question": "设备持续离线，请安排现场检查",
  "garageId": 1001,
  "deviceId": 1301,
  "inspectionType": "0",
  "priority": "2",
  "description": "检查设备通信、电源和传感器连接"
}
```

The response contains `confirmationToken`, `draft` and `expiresAt`. Send only that token to `/confirm` after a human reviews the displayed fields.

## Constraints

- The Agent chat path only drafts text; it never creates or submits a work order.
- The confirm endpoint creates the existing business record in initial status. Starting the BPMN audit remains a separate business operation.
- Drafts are held in process memory and disappear on service restart; they are not a durable approval record.
- No test classes were added by request.

## Verification evidence

- Java 17 offline compile/package succeeded with `-Dmaven.test.skip=true`.
- 38 main source files and 8 resources were packaged; test sources were not compiled.
