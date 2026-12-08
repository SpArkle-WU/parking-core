# Stage 15: Agent P2-8 Real Login and Streaming Smoke

Owner: Codex. Status: verified

## Delivered

- Added `scripts/smoke-agent.cjs` for a real Core login, synchronous Agent request and SSE request.
- The request uses an authenticated user question that requires garage and active-alarm lookup.
- MCP mode is enabled for the Agent during the run; the script does not print API keys or Bearer tokens.

## Verification

- Core clean verify passed after the sensor sample pagination fix.
- Agent started with the machine-level `AI_DASHSCOPE_API_KEY` and user-level `PARKOPS_CHAT_MODEL` loaded into the process environment.
- MCP Client readiness passed: 7 tools discovered and the knowledge probe passed.
- Synchronous Agent call passed with route `OPERATION_QUERY` and non-empty content.
- Streaming Agent call passed with 10 SSE events, including content and done events.
- Core, MCP Server and Agent temporary processes were stopped after verification.

## Reproduction

Start Core and MCP Server first, then Agent in MCP mode. Load the key into the current process before starting Agent:

```powershell
$env:AI_DASHSCOPE_API_KEY = [Environment]::GetEnvironmentVariable('AI_DASHSCOPE_API_KEY', 'Machine')
$env:PARKOPS_CHAT_MODEL = [Environment]::GetEnvironmentVariable('PARKOPS_CHAT_MODEL', 'User')
$env:PARKOPS_MCP_ENABLED = 'true'
$env:PARKOPS_TOOL_MODE = 'MCP'
$env:PARKOPS_USERNAME = 'admin'
$env:PARKOPS_PASSWORD = '<password>'
node scripts/smoke-agent.cjs
```
