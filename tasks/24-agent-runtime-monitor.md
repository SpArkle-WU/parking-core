# Stage 24: 智能体运行监控

Owner: Codex. Status: verified

## Acceptance

- Agent 提供只读运行指标快照接口。
- 统计请求数、成功率、平均耗时、工具调用次数、ES 回退次数和审核拦截次数。
- 若依后台新增“智能体运行监控”页面和管理员菜单。
- Agent 构建、前端测试与生产构建通过。

## Delivered

- Added authenticated `GET /api/agent/metrics` for an in-memory runtime snapshot.
- Added request timing for synchronous, streaming and inspection endpoints.
- Added tool-call counting for local Spring AI tools and MCP callbacks.
- Added ES-to-lexical fallback counting and reviewer interception counting.
- Added the Vue page under `monitor/agent` and the Chinese menu migration `智能体运行监控菜单.sql`.

## Verification

- `scripts/build-agent.ps1 -Offline`: passed, 53 main source files compiled and 12 tests passed.
- `node --test tests`: passed, 9 frontend tests.
- Vue production build: passed; existing asset-size warnings only.
- `git diff --check`: passed for the implementation files.

## Metric scope

- 请求指标统计同步和流式对话接口，以一次 HTTP 对话为一次请求。
- 工具调用同时统计本地 Spring AI 工具和 MCP 工具回调。
- ES 回退指 ES 向量检索没有可用结果后进入本地词法检索。
- 审核拦截指审核结论为 `NEEDS_CONFIRMATION` 或 `REJECT`。
- 指标保存在 Agent 进程内存中，进程重启后清零。
