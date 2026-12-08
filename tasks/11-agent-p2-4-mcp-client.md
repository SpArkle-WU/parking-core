# Stage 11: Agent P2-4 MCP Client Integration

Owner: Codex. Status: verified.

## Delivered scope

- Added Spring AI 1.1.2 MCP Client dependencies and SSE connection configuration to `packing-agent`.
- Added `McpToolCallbacks` to discover and select remote callbacks by specialist capability.
- Operation, diagnosis, knowledge and inspection agents can use the read-only MCP tools.
- Added explicit `LOCAL` and `MCP` tool modes. `LOCAL` remains the default and preserves existing behavior; `MCP` registers only remote callbacks to prevent duplicate tool names.
- Tool context forwards the current request's server-side authorization value as MCP call metadata. The token is not part of the model-visible tool schema.
- Aligned the intended MCP Server Spring AI version with the 1.1.2 client and added parking-spot lookup to the server.

## Enablement

Start Core and the MCP Server, then configure the Agent process:

```powershell
$env:PARKOPS_MCP_ENABLED = 'true'
$env:PARKOPS_TOOL_MODE = 'MCP'
$env:PARKOPS_MCP_URL = 'http://127.0.0.1:8091'
```

Unset the first two variables or set `PARKOPS_TOOL_MODE=LOCAL` to use the local tool implementation.

## Security boundary

- MCP mode never registers local and remote copies of the same tool together.
- Per-request authorization is carried in MCP metadata and is validated by the MCP Server before forwarding to Core.
- Core remains responsible for user and garage-scope authorization.
- Inspection creation and audit submission remain outside MCP and require the existing explicit human-confirmation endpoints.

## Verification evidence and limitations

- `packing-agent` package succeeded with 46 main source files and 10 resources copied after MCP readiness and Review Agent integration.
- MCP Server and Client both use Spring AI 1.1.2. The Agent completed the SSE handshake, discovered all 7 callbacks and passed a real knowledge-search tool probe.
- MCP mode now fails startup when no remote tools are available or the read-only knowledge probe fails, preventing a silently degraded Agent process.
- Core was not running on port 8080 during this verification, so business tools requiring a real user token remain for full-stack verification.
- No test classes were added or edited by request.
