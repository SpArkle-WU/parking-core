# Stage 13: Agent P2-6 Authenticated MCP Business Calls

Owner: Codex. Status: verified.

## Delivered scope

- Added `scripts/smoke-mcp.cjs` for protocol-level MCP verification without requiring a model API key.
- The script performs Core login, opens the MCP SSE session, completes protocol `2024-11-05` initialization, lists tools and invokes business tools with the server-side Bearer token.
- Anonymous calls to the MCP `listGarages` business tool are asserted to be rejected, including Spring AI tool-error responses that are returned inside `result.content`.
- Authenticated `listGarages` is checked for a real rows array. When a garage exists, the script continues with authenticated `listDevices` using the returned garage ID.

## Verification evidence

- Core started on port 8080 against the configured local MySQL and Redis services.
- Existing Core smoke checks passed: anonymous denial, login, user info, routers, garage, area, spot, device, sensor, billing, parking order, parking record, inspection, alarm, BPMN, WebSocket ticket and logout invalidation.
- MCP Server started on 8091 and registered 7 tools.
- Agent started in MCP mode on 8090, completed the handshake, discovered 7 tools and passed the knowledge probe.
- `node scripts/smoke-mcp.cjs` passed: `tools/list`, anonymous MCP business denial and authenticated `listGarages`.
- The current database returned zero garage rows, so `listDevices` was correctly skipped rather than called with fabricated scope data.
- No test classes were added or edited by request.

## Remaining boundary

The next data-rich verification requires importing representative garage, device and sensor rows into the development database. The smoke script already continues into device authorization when those rows are present.
