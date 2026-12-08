# Agent P1-1：只读运营查询

`packing-agent/` 是独立 Java 17、Spring Boot 3.5 和 Spring AI Alibaba 服务，不继承停车业务服务的 Boot 2 父工程，也不直接依赖其 Java 模块。停车业务服务仍是身份、车库权限和业务数据的唯一事实来源。

## 当前能力

- `RouteAgent` 只输出结构化意图、缺失参数和澄清问题，不注册业务工具。
- 对明确的只读车库、车位、设备、活动告警和知识文档元数据问题，Agent 服务可先经过 `DeterministicQueryRouter`，命中后直接调用受控业务接口或本地知识目录并模板化返回，不调用聊天模型；复合、歧义和深度分析请求继续进入模型路由。
- Fast Path 覆盖可访问车库、车位汇总、设备数量、活动告警数量、指定设备状态，以及知识文档的版本、章节和原文直返；所有业务数据仍由 Core 做权限校验。
- 同步 JSON 会返回 `statistics`，流式接口在最后发送 `statistics` 事件，包含 `requestId`、模型推理轮次、工具回调次数、Fast Path 命中决策、耗时和终态。也可通过 `GET /api/agent/request-statistics?sessionId=...` 查询当前用户最近记录。
- `OperationQueryAgent` 可查询当前用户有权访问的车库、指定车库的车位、设备和活动告警。
- `ParkingBusinessClient` 只允许调用代码中固定的业务路径，设置连接和响应超时。
- 当前请求的 `Authorization` 只保存于 Spring AI 的工具上下文，并原样转发业务服务；不会加入系统提示词、用户问题或日志。
- 普通调用和 SSE 共用身份校验、路由与工具边界。SSE 事件为 `status`、`content`、`done`、`statistics`，不输出模型内部推理过程。
- P1-2 的设备诊断和 P1-3 的本地知识检索已经开放只读能力；P1-4 已开放巡检草稿和显式确认写入接口。巡检 Agent 对话本身仍只生成草稿，只有人工确认令牌接口会创建业务工单。

## 配置与启动

模型 API Key 只通过环境变量提供，不写入仓库：

```powershell
$env:AI_DASHSCOPE_API_KEY = '<your-key>'
$env:PARKOPS_CHAT_MODEL = 'qwen-plus' # 可省略
$env:PARKOPS_CORE_BASE_URL = 'http://127.0.0.1:8080' # 可省略
./scripts/start-local.ps1 -Service agent
```

默认端口为 8090。未设置真实 Key 时服务仍可启动并响应 `/actuator/health`，调用对话接口会由模型提供商返回认证失败，不能据此验证路由准确率。

构建命令：

```powershell
./scripts/build-agent.ps1 `
  -MavenHome 'C:/dev/.m2/apache-maven-3.9.16' `
  -Repository 'C:/dev/.m2/repository' `
  -Settings 'C:/dev/.m2/settings.xml' `
  -BuildTempDirectory 'D:/dev/parkops-build-tmp' -Offline
```

首次解析新依赖时去掉 `-Offline`。当前锁定 Spring AI Alibaba 1.1.2.1，其 BOM 对应 Spring AI 1.1.2；不要直接套用 Spring AI 2.x 的工具执行行为。

## API

两个接口都要求携带停车业务服务签发的 `Authorization: Bearer ...`：

| 方法与路径 | 响应 |
| --- | --- |
| `POST /api/agent/chat` | 完整 JSON 回答 |
| `POST /api/agent/chat/stream` | `text/event-stream`，最后一个事件为 `statistics` |
| `GET /api/agent/request-statistics` | 当前用户最近请求的受保护统计记录 |

请求体：

```json
{
  "sessionId": "demo-001",
  "question": "查询我有权限的车库"
}
```

请求可选传入 `requestId`（8 至 80 位字母、数字、下划线或连字符）。统计中的 `modelCallCount` 表示 Spring AI 观测到的模型推理轮次，因此包含工具返回后的再次推理；`toolCallCount` 表示本地工具/MCP 回调或一次 Fast Path 业务查询。统计不包含异步会话标题任务，也不等同于供应商账单 token 数。

`sessionId` 只允许 1 至 64 位字母、数字、下划线和连字符；问题最多 2000 字符。工具的 `garageId` 必须是正整数，并且业务服务会再次执行车库权限校验。

会话已由 Agent 服务按当前用户和 `sessionId` 隔离保存（Redis 可用时保存 30 天，Redis 不可用时退回当前进程内存）。每轮路由和 Agent 请求都会带入最多 12,000 字符的历史上下文，流式输出在完成、失败或浏览器取消时保存已生成内容及状态；`GET /api/agent/session/{sessionId}` 可用于换页或断线后的恢复，`DELETE` 只删除当前用户自己的会话。该恢复机制不会重放任何业务写操作，也不提供已中断模型调用的 token 级续传。

可选迁移 `database/migrations/智能体会话持久化与标题.sql` 后，设置 `PARKOPS_SESSION_MYSQL_ENABLED=true` 及 `PARKOPS_SESSION_MYSQL_URL/USERNAME/PASSWORD`，会话消息、标题和摘要写入 MySQL；Redis 作为热缓存和会话索引。MySQL 写入/删除使用本地事务，Redis 删除失败不会静默影响 MySQL 主记录。回答完成后由 Agent 后台异步生成标题和摘要，人工重命名会设置 `custom_title`，不会被后续 AI 标题覆盖。

## 阶段三：告警到巡检闭环

`POST /api/agent/alarm-resolution` 接收 `alarmId` 和可选 `question`。服务先读取受权限控制的告警事实，再召回知识片段，要求诊断返回 `observations`、`possibleCauses` 和 `verificationItems`。每个验证项包含 `action`、`expectedResult` 和 `citationIds`；服务生成稳定的 `V1`～`V10` 编号，拒绝引用实际召回资料之外的 citation。处置记录保存告警快照、结构化诊断及带 `source/version/citation` 的知识证据；活动告警有关联设备且有验证项时才生成确认草稿。

```mermaid
flowchart LR
    A[受控告警事实] --> B[知识检索与结构化诊断]
    B --> C[处置记录与验证项]
    C --> D[待确认草稿]
    D --> E[人工确认]
    E --> F[Core事务：工单、检查项、处置关联]
    F --> G[现有BPMN审批]
    G --> H[逐项现场执行]
    H --> I[独立人工复核]
    I --> J[状态查询]
```

确认时调用 Core 的 `POST /business/alarmResolution/{id}/confirmed-inspection`，在一个数据库事务内完成幂等建单、检查项保存和处置关联。Core 再次校验车库、设备、告警活动状态、处置发起人和引用；重复确认返回同一工单。关联失败会回滚工单及执行记录。旧的单独关联接口仅接受已有一致检查项关联的工单，不能绕过确认建单链路。

### 草稿状态与接口

| 方法与路径 | 用途 |
| --- | --- |
| `POST /api/agent/inspection/draft/status` | 查询草稿状态，正文为 `{"confirmationToken":"..."}` |
| `POST /api/agent/inspection/draft/update` | 修改描述、优先级和可选检查项，返回新令牌 |
| `POST /api/agent/inspection/draft/cancel` | 取消待确认草稿，正文为确认令牌 |
| `POST /api/agent/inspection/confirm` | 人工确认；返回已创建工单 ID |
| `POST /api/agent/inspection/submit-audit` | 将工单交接现有审批，正文为 `orderId/assigneeId` |
| `GET /api/agent/inspection/{orderId}/progress` | 查询审批、执行和复核状态 |
| `GET /api/agent/alarm-resolution/{resolutionId}/progress` | 查询告警、诊断证据和关联工单进度 |

令牌绑定当前用户。`DRAFT` 十分钟内允许修改、取消和确认；修改将旧令牌置为 `REPLACED`，新令牌沿用同一工单编号。取消进入 `CANCELLED`，超时显示 `EXPIRED`。确认先进入 `CONFIRMING`；HTTP 超时或结果缓存失败时保持此状态，用户可按原令牌、原编号恢复确认，不允许修改或取消。成功进入 `CONFIRMED`，重复确认返回缓存结果。草稿与终态约保留二十四小时，之后不能继续按令牌查询，可通过工单或处置 ID 查询持久记录；Redis 不可用时不提供草稿写入的内存回退。

修改正文示例：

```json
{
  "confirmationToken": "原令牌",
  "description": "现场核对供电并检查接线",
  "priority": "2",
  "inspectionItems": [{
    "id": "V1",
    "action": "断电检查接线",
    "expectedResult": "接线牢固",
    "citationIds": ["原草稿中已有的完整citation"]
  }]
}
```

`inspectionItems` 可省略以沿用原检查项；告警草稿不能清空检查项或增加原证据以外的引用。工单建成后，通用编辑、删除不能破坏已人工确认的告警证据。

### 审批、执行与复核

审批仍使用原工单 `status`，进度接口映射为 `DRAFT/IN_REVIEW/APPROVED/REJECTED/CANCELLED`。新增 `ops_inspection_execution` 独立保存执行和复核：

- 执行：`NOT_STARTED → IN_PROGRESS → COMPLETED`。
- 复核：`PENDING → WAITING_VERIFY → PASSED/FAILED`；复核失败后执行回到 `NOT_STARTED`，重新开始后复核回到 `PENDING`。
- 没有扩展记录的历史工单显示 `NOT_RECORDED`，不推断已经执行或复核。

| Core 方法与路径 | 正文与限制 |
| --- | --- |
| `GET /business/inspectionOrder/{id}/progress` | 同时返回三类状态、检查项和现场记录；校验车库范围 |
| `GET /business/alarmResolution/{id}/progress` | 返回处置、当前告警和工单进度；校验功能权限及车库范围 |
| `POST /business/inspectionOrder/{id}/execution/start` | `{"version":0}`；必须审批通过，记录执行人；需 execute 权限 |
| `POST /business/inspectionOrder/{id}/execution/complete` | `version/results`；执行人或管理员逐项提交现场结果；需 execute 权限 |
| `POST /business/inspectionOrder/{id}/execution/verify` | `version/passed/content`；执行人不能自审，包括管理员；需 verify 权限 |

提交结果示例：

```json
{
  "version": 1,
  "results": [{"itemId":"V1","outcome":"PASS","evidence":"现场接线已核实，供电测量正常"}]
}
```

每个检查项必须且只能提交一次，`outcome` 为 `PASS/FAIL/UNVERIFIED`，现场证据不能为空。只要存在 `FAIL/UNVERIFIED` 就不能复核通过。所有执行动作使用 `version` 乐观锁，版本冲突应刷新进度后重试。复核正文示例为 `{"version":2,"passed":true,"content":"逐项核对现场证据"}`。本阶段保留当前执行/复核快照，不提供每次返工的独立历史流水，也不根据复核结果自动关闭源告警。

### 数据库升级与联调边界

在隔离或经确认的目标数据库，先核对既有迁移，再按顺序执行：

1. `database/migrations/告警处置记录与巡检草稿幂等.sql`。
2. `database/migrations/巡检执行检查项与人工复核.sql`。

第二份迁移新增执行扩展表及 `business:inspectionOrder:execute/verify` 权限，不回填历史工单。没有自动迁移执行器，本轮没有在当前业务库执行这两份脚本，也不重新应用 V001。

自动端到端测试穿过真实 Agent 控制器、工作流、解析器和 HTTP Client，使用模型、Redis 和 Core HTTP 替身；Core 的事务另由真实 MySQL 隔离库验证。这不等于真实模型、Redis、BPMN 和浏览器共同参与的运行时端到端验收。前端已提供草稿与执行查询/动作 API 封装，完整编辑、执行和复核页面仍需后续接入。

## 验证边界

### RAG 检索契约（阶段四）

当知识工具返回 `retrievalMode=ES_HYBRID` 时，表示 BM25 和 kNN 两路均成功；`ES_BM25` 或 `ES_KNN` 表示单路可用但 `degraded=true`；`LOCAL_LEXICAL` 表示 ES 不可用后的受控回退。`noAnswer=true` 表示检索成功但没有达到最低相关性阈值，不能改写为“无权限”。工具返回的 `citation` 必须同时匹配当前知识语料的标题、章节、版本、来源和原文。

ES 模式默认配置 BM25 最低分 `1.0`、kNN 最低余弦相似度 `0.65`、词项覆盖 `0.25`、RRF 常数 `60`、重排窗口 `16`。BM25 请求使用标题/章节/正文字段，章节权重高于正文；kNN 请求使用同一代次索引。代次按语料指纹生成，检索不会删除其他进程可能正在使用的索引。

固定评测资源为 `packing-agent/src/main/resources/evaluation/knowledge-evaluation.json`，测试报告同时统计 `Recall@K`、返回证据的引用准确率/有效率和不可回答问题的无答案准确率。当前自动测试使用本地 HTTP 和 Embedding 替身；真实 ES/Embedding 联调需单独执行 `scripts/smoke-knowledge-es.cjs`，不能仅凭 Maven 测试宣称线上召回质量。

自动测试使用模型替身和本地 HTTP 替身，不消耗模型 Token；另外使用真实 DashScope ChatModel 的工具循环和模拟 HTTP 响应验证同步/流式推理轮次计数。已验证严格路由解析、路由无工具、身份头透传、固定 API 路径、时间戳工具结果，以及非法 `garageId` 不发送业务请求。

真实模型的意图准确率、工具选择质量、Token 消耗和首段响应时间需要配置 Key 后，用固定评测集单独测量。本阶段不提前声明这些指标。
