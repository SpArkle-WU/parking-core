# Stage 10: Agent P2-3 Read-only MCP Server

Owner: Codex. Status: verified.

## Delivered scope

- Added an independent `parking-mcp-server` Spring Boot module.
- Added read-only MCP tools for garages, devices, sensors, sensor data and active alarms.
- Added local knowledge retrieval as a read-only MCP tool with source and version metadata.
- Added an HTTP authorization filter and request context. The Bearer token is taken from the MCP HTTP request and forwarded only to the Core REST client; it is never a model-visible tool parameter.
- Disabled MCP resources, prompts and completion capabilities for this first server.
- Exposed the server as an SSE MCP endpoint on port 8091, with Core defaulting to `http://127.0.0.1:8080`.

## Security boundary

- Every Core call requires a valid Bearer header from the current MCP request.
- IDs are validated as positive integers, and Core remains responsible for garage-scope authorization.
- No create, update, delete, alarm-close, inspection-confirm or audit-submit tool is published.

## Verification evidence

- Spring AI 1.1.2 default package succeeded; 8 main source files and 4 resources were compiled/copied and the executable JAR was produced.
- The Server started on port 8091 and registered 7 tools: garages, parking spots, devices, sensors, sensor data, active alarms and knowledge search.
- The Agent completed an SSE MCP handshake with protocol version `2024-11-05`, discovered all 7 callbacks and executed the knowledge-search tool successfully.
- No test classes were added by request.

## Runtime limitation

- Core was not running on port 8080 during this verification, so garage-scoped business tools were not invoked with a real login token. Their authorization remains enforced by the MCP request filter and Core APIs.
