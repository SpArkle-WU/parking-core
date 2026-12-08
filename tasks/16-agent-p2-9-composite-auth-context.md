# Stage 16: Agent P2-9 Composite MCP Authorization Context

Owner: Codex. Status: verified

## Scope

- Preserve the request Bearer credential when a model invokes an MCP tool through Spring AI 1.1.2.
- Keep the credential in MCP metadata and the server-side `ToolContext`; it must not become a model-visible tool argument.
- Verify the composite operation query, device diagnosis, knowledge retrieval and review flow in synchronous and SSE modes.

## Delivered

- Excluded Spring AI's default `ToolCallbackConverterAutoConfiguration`, whose 1.1.2 converter discards `CallToolRequest.meta`.
- Added project-owned `SyncToolSpecification` registration that merges the MCP exchange and request metadata into `ToolContext` before invoking each read-only callback.
- Removed temporary Agent callback diagnostic logging after the authorization path was confirmed.
- Kept Core as the authority for login and garage-scope permissions; no write tool was added.

## Verification

- `parking-mcp-server` offline `clean package`: passed.
- `packing-agent` source compilation and executable `clean package` with tests skipped: passed.
- Real authenticated composite synchronous request: passed, with real alarm/device/sensor evidence and review section.
- Real authenticated composite SSE request: passed, with `OPERATION_QUERY`, `DEVICE_DIAGNOSIS`, `KNOWLEDGE` and `REVIEW` Agent events, 268 events total, including review completion.
- Core logs confirmed garage alarm, device, sensor, sensor sample and knowledge calls; MCP logs contained no missing-credential error.

## Validation Boundary

The full Agent `verify` was not counted because the local Surefire fork could not start its JDK child process after compilation. A separate protocol smoke rerun was also not counted because that startup attempt did not establish listening ports; earlier P2-7/P2-8 protocol and readiness checks remain valid.
