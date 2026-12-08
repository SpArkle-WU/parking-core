# Stage 05: Agent P1-2 Device Diagnosis

Owner: Codex. Status: verified-focused; live runtime blocked by local Winsock error 10106.

## Goal

Expose a read-only device diagnosis workflow backed by the authenticated parking-core APIs. The Agent may summarize current device, sensor and active alarm evidence and provide inspection suggestions; it must not create work orders or change operational state.

## Acceptance

- [x] A repeatable demo-data SQL script creates one visible garage with linked areas, spots, devices, sensors, samples and an active alarm.
- [x] The business client exposes sensor and sensor-data queries needed by diagnosis.
- [x] Diagnosis has its own prompt and Agent implementation with tool binding.
- [x] Synchronous and streaming orchestration route `DEVICE_DIAGNOSIS` requests to the diagnosis Agent.
- [x] Unit tests cover authorization forwarding and invalid-parameter handling.
- [x] Focused Agent tests pass; no write endpoint is exposed.

## Verification evidence

- `scripts/build-agent.ps1 -BuildTempDirectory D:\dev\parkops-build-tmp -Offline`: BUILD SUCCESS.
- 12 tests passed, 0 failures, 0 errors, 0 skipped.
- Live startup was attempted after the build, but the JDK HTTP client failed before Spring context startup with Windows socket error 10106 (`Unable to establish loopback connection`). The local Winsock environment must be repaired before real model/HTTP acceptance.

## Constraints

- Demo data is an explicit script and is not executed automatically.
- Diagnosis is evidence-based; an empty result is reported as no visible data, never as a permission conclusion.
- No API key, token or production database mutation belongs in this task.
