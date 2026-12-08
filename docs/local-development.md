# 本地开发与接口检查

工作目录现为 `D:/JavaProjects/parking-core`。后端位于其下的 `parking-core/`，前端位于 `parking-web/`。

确认 MySQL 与 Redis 可连接，先导入 `parking-core/sql/parking-core-init.sql`（已有库不要重复导入），并在后端 resources 配置实际连接信息。

分别在 PowerShell 窗口中，从仓库根目录启动需要的服务：

```powershell
./scripts/start-local.ps1 -Service backend
./scripts/start-local.ps1 -Service mcp
./scripts/start-local.ps1 -Service agent
./scripts/start-local.ps1 -Service frontend
```

MCP 模式需要先启动 `parking-mcp-server`，再为 Agent 进程配置：

```powershell
$env:PARKOPS_MCP_ENABLED = 'true'
$env:PARKOPS_TOOL_MODE = 'MCP'
$env:PARKOPS_MCP_URL = 'http://127.0.0.1:8091'
./scripts/start-local.ps1 -Service mcp
```

默认 `PARKOPS_TOOL_MODE=LOCAL`，Agent 使用原有本地工具实现；MCP 服务不可用时可切回该模式。MCP Server 与 Client 均使用 Spring AI 1.1.2。启动 Agent 时会检查远端工具列表，并调用无需登录态的知识检索工具作为只读就绪探针；握手、工具发现或探针失败都会阻止 MCP 模式启动。

后端默认端口 8080，Agent 默认端口 8090，前端默认 http://127.0.0.1:5173。按 Ctrl+C 停止对应进程。脚本以前台方式运行，错误直接显示；前端业务代理默认指向 8080，`/agent-api` 指向 8090。

当前使用多个 PowerShell 窗口分别运行 `start-local.ps1`，仓库不再提供一键启动脚本。Core 与 Agent 保持为两个独立 Spring Boot 进程，以兼容 Core 的 Java 8/Spring Boot 2 与 Agent 的 Java 17/Spring Boot 3；每个窗口按 Ctrl+C 停止对应服务。

后端使用已构建 JAR，但优先加载源码目录当前配置，因此修改数据库连接后不必重新打包。Java 代码变更仍须先运行 `scripts/build-core.ps1`。启动时禁用 Activiti 自动改表，缺少表时应检查初始化或迁移，不通过启动隐式升级数据库。

首次启用 Prompt 和 Agent 配置管理时，执行 `database/migrations/智能体Prompt与配置管理.sql`，然后重新登录后台加载“系统监控 / 智能体配置”菜单。新增 Prompt 默认保存为草稿；启用后 Agent 最迟 60 秒读取新版本，停用后回退 classpath 默认 Prompt。Core 与 Agent 都在本机运行时不需要额外令牌；容器或跨主机部署时，应为两个进程配置相同的内部令牌：

```powershell
$env:PARKOPS_AGENT_CONFIG_TOKEN = '<随机内部令牌>'
```

模型 API Key 仍只通过 `AI_DASHSCOPE_API_KEY` 提供，不写入配置表。

启用 Agent 评测中心时，执行 `database/migrations/智能体评测中心.sql`，重启 Core 后重新登录后台。菜单位于“系统监控 / Agent评测中心”。运行评测前确保 Core、Agent、MySQL、Redis以及所选工具依赖已启动，并且 Agent 进程能够读取 `AI_DASHSCOPE_API_KEY`。Core 默认调用 `http://127.0.0.1:8090`，其他地址通过 `PARKOPS_AGENT_BASE_URL` 设置。

需要评测 RAG 引用质量时，在基础脚本之后执行 `database/migrations/评测中心引用质量断言.sql` 和 `database/migrations/评测中心RAG指标.sql`。页面可配置预期引用/来源、无答案预期、Top-K 和最低召回率，并在运行结果中查看检索模式、引用准确率、Top-K 召回率、无答案准确率及 CSV 导出。新建库的基础字段已合并到 `智能体评测中心.sql`；存量库仍需显式执行扩展迁移。

脚本默认提供 4 条启用的基础用例和 4 条关闭的高级用例。每次评测会真实调用模型和业务工具；建议先选中单条用例建立基线，再启用复合任务、提示注入和失败路径用例。P1 记录同步总耗时，不把它描述为首段响应时间，也不在模型尚未返回 usage 时估算 Token 消耗。

接口检查（Node 18+）：

```powershell
$env:PARKOPS_USERNAME = 'admin'
$env:PARKOPS_PASSWORD = '<你的密码>'
node scripts/smoke-api.cjs
# 通过前端代理再检查一次
$env:PARKOPS_BASE_URL = 'http://127.0.0.1:5173/dev-api'
node scripts/smoke-api.cjs
Remove-Item Env:PARKOPS_PASSWORD
Remove-Item Env:PARKOPS_BASE_URL
```

MCP 业务权限检查需要先启动 Core 和 MCP Server，再使用同一组登录凭据：

```powershell
$env:PARKOPS_USERNAME = 'admin'
$env:PARKOPS_PASSWORD = '<你的密码>'
node scripts/smoke-mcp.cjs
Remove-Item Env:PARKOPS_PASSWORD
```

脚本直接执行 MCP SSE 握手和 `tools/list`，验证匿名业务工具拒绝、带 Bearer 的车库查询，以及使用真实车库和传感器 ID 的车位、设备、传感器、采样和活动告警范围查询。它不会写入停车业务数据；登录和退出会产生正常认证审计记录。

演示数据已经导入时不要重复执行 fixture SQL。后续新增 SQL 脚本使用中文文件名，直接说明写入的数据，例如 `智能体演示车库设备传感器告警数据.sql`。

使用管理员测试账号；脚本检查匿名拒绝、登录、用户信息、路由、停车业务及巡检列表、告警列表、流程列表、WebSocket 票据和退出后的令牌失效。失败返回非零退出码，不输出密码、令牌或业务明细。验证码开启时需先在隔离开发环境使用适合自动化的登录配置；脚本不会绕过验证码。

真实 Agent 登录、路由和流式检查使用 `scripts/smoke-agent.cjs`。Agent 启动前必须把 `AI_DASHSCOPE_API_KEY` 和 `PARKOPS_CHAT_MODEL` 加载到当前进程，并先启动 Core 与 MCP Server；MCP 模式启动成功后再执行脚本。脚本只检查路由类型、非空同步回答以及 SSE 内容/完成事件，不固定模型生成文本。

检查只查询业务数据，但正常登录/退出会写登录审计、登录时间和 Redis 会话，一次性票据会自动过期。此脚本不代替带业务数据的绑定、告警上报、普通用户越权及浏览器交互验收。

知识库默认使用本地词法检索。启用 Elasticsearch 单路向量召回时，在启动 Agent 的同一 PowerShell 进程配置：

```powershell
$env:PARKOPS_KNOWLEDGE_MODE = 'ELASTICSEARCH'
$env:PARKOPS_ELASTICSEARCH_URL = 'http://127.0.0.1:9201'
$env:PARKOPS_ELASTICSEARCH_INDEX = 'parkops-knowledge'
# 用户名密码或托管 ES API Key 二选一
$env:PARKOPS_ELASTICSEARCH_USERNAME = '<ES用户名>'
$env:PARKOPS_ELASTICSEARCH_PASSWORD = '<ES密码>'
# $env:PARKOPS_ELASTICSEARCH_API_KEY = '<ES API Key>'
./scripts/start-local.ps1 -Service agent
```

Embedding 继续使用 `AI_DASHSCOPE_API_KEY` 和 `PARKOPS_EMBEDDING_MODEL`。ES 或 Embedding 不可用时，知识工具自动回退到本地词法检索，不会阻塞 Agent 启动。

ES 启动后可使用协议级检查，不经过 LLM：

```powershell
$env:PARKOPS_KNOWLEDGE_MODE = 'ELASTICSEARCH'
node scripts/smoke-knowledge-es.cjs
```

脚本会验证 DashScope 向量、ES mapping、bulk 写入、kNN 召回以及 `citation`、`source`、`version` 证据字段。

本项目提供了原生 Elasticsearch 8.18.8 启动脚本，不依赖 Docker：

```powershell
./scripts/start-elasticsearch.ps1
```

当前本地配置监听 `127.0.0.1:9201`，单节点运行并关闭开发环境安全认证；`9200` 已被本机 cpolar 占用，因此不结束现有进程。数据保存在 `elasticsearch-8.18.8/data`。生产环境部署时应重新开启 HTTPS、账号和 API Key，不要直接复用这组本地配置。

如果启动日志出现 `Winsock 10106`、`Unable to establish loopback connection` 或 `failed to create a child event loop`，这是 Windows 网络套接字环境故障，和 Elasticsearch 配置无关。用管理员 PowerShell 执行下面命令并重启 Windows，再重新启动 ES：

```powershell
netsh winsock reset
```
