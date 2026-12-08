# ParkOps Agent 实施记录

## 阶段四：RAG 质量提升

2026-10-14：完成 Elasticsearch BM25 与 kNN 双路召回、带权 RRF 融合和规则重排。BM25 对标题/章节提升权重，kNN 使用余弦相似度阈值；两路按 `source/version/section` 去重，补充版本、设备类型、标题命中和词项覆盖规则。`KnowledgeSearchResult` 区分 ES 不可用、单路降级和成功但无答案，只有 ES 不可用才回退本地词法检索。

知识工具新增 `noAnswer/retrievalMode/degraded/reason`，提示词明确禁止在无答案时补造制度。ES 索引按语料指纹创建不可变 `*-rag-v2-*` 代次，不在查询时删除既有共享索引。固定知识评测集包含 14 个可回答和 6 个不可回答问题，计算 Top-K 召回、引用准确率、引用有效率和无答案准确率；本地词法基线 Recall@1 为 0.9333、Recall@3/4 为 1.0，引用有效率和无答案准确率均为 1.0。

Agent 离线 `clean verify` 通过，52 项测试全部通过；新增 RRF/阈值测试、ES 双路 HTTP 契约测试、篡改引用拒绝、故障降级和固定语料质量测试。测试使用 Embedding 和 ES 替身，真实 ES、DashScope Embedding 和线上生成模型评测尚未执行。

管理端评测中心已补齐 RAG 评测字段和结果展示：用例可配置预期引用/来源、最少引用数、预期无答案、Top-K 和最低召回率；Agent 响应统计实际检索模式与引用，Core 计算引用准确率、Top-K 召回率和无答案准确率，运行结果支持 CSV 导出。存量业务库需额外执行 `database/migrations/评测中心RAG指标.sql`，新库字段已合并到 `智能体评测中心.sql`。

详细验收、配置和剩余边界见 [阶段四任务](../tasks/35-agent-rag-quality.md)。

## 阶段三：告警到巡检业务闭环

2026-10-14：完成告警、结构化诊断、带版本知识引用与巡检草稿的关联；诊断验证项生成工单检查项，人工确认前只保存诊断证据和 Redis 草稿。草稿支持状态查询、修改换令牌、取消、过期、确认中恢复及幂等返回。Core 在一个事务内完成建单、检查项保存和处置关联，重复确认核对原内容，通用编辑/删除和旧关联入口不能破坏已确认的告警证据。

新增独立执行/复核记录，进度接口同时返回 BPMN 审批、现场执行和人工复核状态。审批通过后才能执行，每项必须提交现场证据；执行人不能自行复核（包括管理员），未通过/未验证项不能复核通过，驳回后可返工。没有自动审批、修改设备或关闭告警。

最终验证：Agent 离线 `clean verify` 42 项通过；Core 离线 `clean verify` 开启 MySQL 隔离测试后 49 项通过，其中新闭环数据库测试 2 项验证迁移幂等、关系提交和事务回滚。异常到工单自动测试使用真实 Agent 控制器与 Client，模型、Redis、Core HTTP 使用替身；真实服务全链路联调未执行。前端本阶段前序 Node 9 项及生产构建通过，新增 API 封装，完整执行/复核页面尚未接入。

迁移 `database/migrations/巡检执行检查项与人工复核.sql` 依赖 `告警处置记录与巡检草稿幂等.sql`，本轮仅在随机隔离库执行并清理，未应用当前业务库。完整验收证据及限制见 [阶段三任务](../tasks/34-agent-business-closed-loop.md)，接口与状态机见 [Agent 说明](04-agent-readonly.md)。

## 阶段二：降低不必要的模型调用

2026-10-14：完成只读 Fast Path 和请求级调用统计。确定性路由覆盖车位汇总、设备数量/状态、活动告警数量、可访问车库，以及知识文档版本、章节列表和指定章节原文；命中后直接调用受控 Core 接口或本地知识目录，使用模板返回，跳过路由模型、业务模型、审核模型和异步标题模型。`deepAnalysis=true`、复合问题、歧义问题和 Fast Path 关闭时仍保留原有 Agent 链路。

新增请求级 `RequestUsage`：同步 JSON 的 `statistics` 和 SSE 最后的 `statistics` 事件记录请求 ID、模型推理轮次、工具回调次数、Fast Path 决策、耗时和 `completed/failed/cancelled` 终态；`GET /api/agent/request-statistics` 仅返回当前登录用户最近的受限内存记录。模型计数接入 Spring AI ChatModel observation，因此会统计工具执行后的再次推理；工具计数在本地工具/MCP 回调边界及 Fast Path 执行边界递增。记录不保存问题、提示词、工具参数、凭据或模型内容。

验证：Agent 离线 `clean verify` 通过，35 项测试全部通过；覆盖真实 DashScope ChatModel 的同步/流式工具循环、并发请求隔离、Fast Path 零模型调用、知识原文直返、ReviewAgent 跳过、错误和取消状态。尚未使用真实 Key 做线上模型或 Core 联调，统计当前为有界进程内存，重启后清空。

## 当前优化：确定性 Fast Path

2026-10-13：在 Agent 编排入口增加只读 Fast Path。`DeterministicQueryRouter` 对车库列表、车位汇总、设备数量、活动告警数量、指定设备登记状态和知识文档版本/章节/原文等明确问题进行严格匹配；命中后由 `FastPathExecutor` 调用 `parking-core` 受控接口或本地知识目录，使用确定性模板返回，并记录 `usedModel=false`。Fast Path 仍透传 Bearer 由 Core 执行权限校验；复合、解释型、歧义问题和深度分析请求回退原有 Agent 链路。新增路由与格式化单元测试。

## 交付前总体检查

2026-09-23：功能开发和受影响模块构建已完成。Core、Agent 离线 package 成功，前端 Node 测试 9/9 通过，Vue 生产构建完成。新增任务记录已统一区分“代码完成”和“运行验收待执行”；当前仍需在 MySQL、Redis、Agent、Elasticsearch 同时可用时执行新增迁移脚本和 P1 联调。根目录新增 `.gitignore`，仅约束后续生成的 `target`、日志、前端构建产物和本地工作目录；已有用户改动与历史日志未删除。

## 第二十七阶段：Agent 评测中心

2026-09-23：新增固定 Agent 评测集、异步批量执行、自动评分和历史结果页面。用例可配置预期 Agent 顺序、必含/禁含关键词、预期缺失参数和最大总耗时；Core 使用当前管理员登录态调用真实 Agent 链路，逐条保存回答、断言结果、得分和耗时，并汇总整体通过率、路由准确率、内容通过率、安全通过率和平均耗时。

每次运行保存评分器版本，以及 Agent 启停、模型、Temperature、最大 Token、工具模式和启用 Prompt 版本快照。回答落库前脱敏 Bearer 形态文本；单条失败不会中断批次，同一时间只允许一个批次，服务重启会把中断批次标记为失败。P1 使用同步接口测量总耗时；当前未持久化模型 usage，不声明 Token 消耗或首段响应时间。

中文升级脚本为 `database/migrations/智能体评测中心.sql`，包含 3 张表、8 条示例用例和后台菜单权限。脚本已在复制现有表结构的随机临时 MySQL 库真实导入，确认 3 张表、8 条用例、4 条菜单记录和 6 个快照字段，临时库已删除；未写入用户业务库。Agent 12 项测试、Core 受影响模块构建、前端 9 项测试和生产构建全部通过，未新增测试类。

## 第二十六阶段：Prompt 与 Agent 配置管理

2026-09-23：新增数据库驱动的 Prompt 版本和 Agent 运行配置。若依后台支持六类 Agent 的 Prompt 草稿、版本启停、Agent 启停、模型、Temperature、最大 Token、工具模式和超时参数管理；已发布 Prompt 保持不可变，修改会创建新草稿版本。

Agent 每 60 秒从 Core 拉取配置并保留进程内缓存，Core 暂时不可用或没有启用 Prompt 时继续使用 classpath 默认值。运行快照接口默认仅允许回环地址，容器或跨主机部署可通过 `PARKOPS_AGENT_CONFIG_TOKEN` 保护。API Key 不进入数据库。中文升级脚本为 `database/migrations/智能体Prompt与配置管理.sql`，本阶段只生成脚本，未写入用户数据库。

验证结果：Agent 12 项测试全部通过；Core `parking-business` 及依赖模块打包通过；前端 9 项 Node 测试和生产构建通过。未新增测试类。

## 第二十三阶段：可选向量 RAG 基础接入

2026-09-22：新增 `LEXICAL`/`VECTOR` 知识检索模式。默认 `LEXICAL` 不访问外部服务；设置 `PARKOPS_KNOWLEDGE_MODE=VECTOR` 后，Agent 使用 DashScope `text-embedding-v4` 为本地 Markdown 片段建立内存向量索引，并按余弦相似度召回。Embedding 未配置、请求失败或向量维度不匹配时自动回退到上一阶段的词法检索，输出仍保持 `citation`、`matchedTerms` 和来源版本契约。Agent 源码编译和可运行 JAR 打包通过。

该阶段不引入持久化向量数据库，服务重启后按需重建索引；适合当前简历项目演示，后续可将 `KnowledgeEmbeddingClient` 替换为 Elasticsearch、Milvus 或 pgvector 实现。

## 第二十四阶段：知识目录增量刷新

2026-09-22：为知识库增加可选外部 Markdown 目录 `PARKOPS_KNOWLEDGE_EXTERNAL_PATH`。默认仍只读取 classpath 资料；配置目录后，知识查询会检测文件新增、修改和删除，在下一次查询自动重载，并清空旧向量索引。缺少目录或刷新失败时保留上一份可用索引，不新增模型可见的写工具。

2026-09-23：新增 Agent 运行监控。Agent 进程内累计统计请求数、成功率、平均耗时、工具调用次数、ES 回退次数和审核拦截次数，通过受保护的 `/api/agent/metrics` 提供快照；若依新增“智能体运行监控”页面。指标不写入业务数据库，重启 Agent 后清零。

## 第二十五阶段：Elasticsearch 单路向量 RAG

2026-09-23：完成本机 Elasticsearch 8.18.8 联调。由于 `9200` 已被 cpolar 占用，ES 配置改为 loopback `9201`；原生 ES 使用内置 JDK 启动并返回 green 单节点健康状态。协议级脚本真实验证 DashScope Embedding、dense_vector mapping、bulk 索引、kNN 召回和 `citation` 证据字段；Agent 以 `ELASTICSEARCH` 模式启动健康。完整带登录态 Agent 对话留待 Core 联调时复跑，ES 失败仍自动回退词法检索。

## 第二十二阶段：知识检索证据增强

2026-09-22：增强本地知识库检索结果契约，新增稳定 `citation`、命中词 `matchedTerms` 和确定性排序；加入有限的停车运维同义词扩展（如烟感/烟雾、故障/异常、道闸/抬杆），提高自然语言问法的召回，同时保留标题和章节权重。知识、诊断、巡检和结果审核提示词统一要求引用 `citation`。

该阶段不引入外部向量数据库或新的模型依赖，MCP 的 `searchKnowledge` 工具自动透传新增证据字段，为后续向量 RAG 替换保留稳定输出契约。

## 第二十一阶段：Agent 执行可观测性

2026-09-22：为 SSE Agent 事件增加步骤耗时和错误事件。每个 Agent 完成时返回 `durationMs`，执行异常时返回 `error` 事件并携带受控错误消息，Supervisor 可以继续发送后续审核或收尾事件，前端时间线显示阶段耗时和异常状态。同步接口结构保持不变，不引入外部监控依赖。

Agent 源码编译通过；前端 9 项测试和生产构建继续通过。该阶段只扩展 SSE 的可选字段和事件类型，旧客户端仍可忽略新增字段。

## 第二十阶段：前端复合任务展示

2026-09-22：智能工作台将 SSE 中的 Agent 状态、内容和完成事件按 Agent 类型拆分为任务步骤，新增复合任务进度条、完成数量、执行状态和阶段结果展示。运营查询、设备诊断、知识检索、巡检草稿和结果审核分别显示在同一条回答的步骤时间线中；单 Agent 请求和非流式回退继续兼容，并生成单步骤完成态。

前端现有 9 项 Node 测试通过，Vue 生产构建通过。构建仅保留既有资源体积警告，没有新增依赖或改变后端 SSE 协议。

## 第十九阶段：复合 Agent MCP 授权上下文

2026-09-22：修复 Spring AI 1.1.2 MCP Server 默认工具转换器丢弃 `CallToolRequest.meta` 的问题。MCP Server 排除默认 `ToolCallbackConverterAutoConfiguration`，由项目配置创建带请求级 `ToolContext` 的 `SyncToolSpecification`，将 Bearer 凭据保留在 MCP 元数据中并交给 Core 校验；模型可见的工具参数和写操作边界不变。移除 Agent 侧临时鉴权诊断日志。

MCP Server 离线 package 构建通过，Agent 源码编译和跳过测试的可运行 JAR package 通过。真实复合请求验证通过：同步结果包含真实活动告警、设备和传感器分析；SSE 返回 `OPERATION_QUERY`、`DEVICE_DIAGNOSIS`、`KNOWLEDGE` 和 `REVIEW` 四类 Agent，共 268 个事件，并包含审核完成事件。Core 日志确认车库告警、设备、传感器、采样和知识查询均实际执行，MCP 日志无鉴权缺失错误。

本阶段未新增测试类。完整 Agent `verify` 的 Surefire fork 受本机 Windows JDK 子进程启动环境阻塞，但源码编译成功，且真实同步/SSE 复合验收已完成；独立协议脚本复跑因本轮启动脚本未建立端口监听而未重复计入通过。

## 第十八阶段：真实 Agent 登录、路由与流式响应

2026-09-22：新增 `scripts/smoke-agent.cjs`，在真实登录态下调用 Agent 同步和 SSE 接口，问题包含车库与活动告警查询，验证路由、MCP 工具链和流式事件。

Agent 进程显式加载机器级 `AI_DASHSCOPE_API_KEY` 和用户级 `PARKOPS_CHAT_MODEL`，以 MCP 模式启动。MCP Client readiness 发现 7 个工具并通过知识探针；同步调用路由为 `OPERATION_QUERY` 且返回非空内容；流式调用收到 10 个 SSE 事件，包含内容和完成事件。临时 Core、MCP Server、Agent 进程已停止。

本阶段不新增测试类，不把模型回答文字作为固定断言，只检查路由类型、非空响应、SSE 内容事件和完成事件。后续可进入真实诊断 Agent、复合意图和审核 Agent 的模型评测。

## 第十七阶段：演示数据全链路权限脚本

2026-09-22：用户已将开发库演示数据导入完成。本阶段不重复增加 SQL，后续新增 SQL 脚本统一使用中文文件名，直接说明数据用途。

扩展 `scripts/smoke-mcp.cjs`：管理员登录后从 `listGarages` 获取真实车库 ID，继续验证车位、设备、传感器、传感器采样和活动告警 5 个车库范围工具；传感器采样使用 `listSensors` 返回的真实传感器 ID，避免伪造范围参数。匿名业务调用仍必须被拒绝。

脚本语法检查通过。首次运行发现传感器采样接口因服务层固定 `LIMIT 500` 与分页插件重复拼接而返回 500，已移除该固定 LIMIT 并完成 Core 重建。最终同会话运行通过：MCP 发现 7 个工具，匿名业务调用被拒绝，管理员范围内返回 2 个车库、3 个车位、2 个设备、2 个传感器、1 条采样和 1 条活动告警；临时服务已停止。

## 第十六阶段：演示数据与业务权限运行验收

2026-09-22：向当前开发库导入 `parking-core-demo-data.sql`，核对固定演示数据包含 1 个车库、2 个区域、2 个设备、2 个传感器、3 条采样、1 条活动告警和 1 条管理员车库授权。启动 Core、MCP Server 和 Agent 后，`scripts/smoke-mcp.cjs` 通过工具发现、匿名业务调用拒绝、管理员 `listGarages` 和车库范围 `listDevices` 验证。

Core API 冒烟通过登录、路由、车库/区域/车位/设备/传感器、计费、停车订单、停车记录、巡检、告警、BPMN、WebSocket 票据和退出失效检查。活动告警人工关闭接口正确转为 `CLOSED`，随后重新执行演示脚本恢复为 `ACTIVE`；活动告警期间尝试重新绑定传感器设备被正确拒绝。

当前环境未配置 DashScope 模型 Key，带真实登录态的 Agent 对话返回 HTTP 503，因此真实意图识别、工具选择、诊断和审核仍待模型环境验收。浏览器交互、普通用户授权撤销和真实硬件联调仍未完成。

## 第四阶段 P1-1：只读 Agent 工作台

2026-09-20：新增登录后的“智能工作台”，支持运营查询快捷问题、SSE 状态与内容输出、停止、重试、清空会话和非流式回退。前端通过独立 `/agent-api` 代理透传当前登录令牌，对话内容不写入本地持久存储。

前端 9 项测试和生产构建通过；Agent 完整构建通过，10 项测试失败 0。运行检查确认 Agent 健康端点和前端代理均返回 200，真实登录令牌能够通过停车后端身份校验。当前未配置真实 DashScope Key，模型调用返回 503，因此真实意图准确率、工具选择和最终回答仍待模型环境验收。

## 新库初始化 SQL

2026-09-17：`parking-core/sql/parking-core-init.sql` 已整合当前完整结构和基础数据，共 67 张表；删除同目录 5 份旧初始化脚本。新库不包含旧业务、生成器表、个人资料、业务演示记录或流程运行历史。保留现有可用菜单并补齐 41 个后端功能权限，初始化管理员和停车运营角色。

已在随机 MySQL 库完整导入交付脚本，验证 12 个业务实体查询字段、无孤立菜单及空业务表；Activiti 关闭自动建表后启动成功，并成功部署当前巡检 BPMN。所有测试库已清理，未创建正式 `parking-core` 库或修改应用配置。导入方式、账号和连接参数见 `parking-core/sql/README.md`。这是新库初始化验证，不代表应用整体登录联调已完成。

## 第五阶段 P1-2：设备诊断 Agent

2026-09-20：新增 `parking-core/sql/parking-core-demo-data.sql`，提供固定 ID 的车库、区域、车位、设备、传感器、采样、活动告警和管理员车库授权演示数据。脚本可重复执行，但不会被应用自动调用。

Agent 服务新增传感器清单、采样记录查询和设备诊断工具，配置独立诊断提示词；编排器的同步和 SSE 链路已将单一 `DEVICE_DIAGNOSIS` 意图分流到诊断 Agent。诊断只能返回证据、可能原因和人工检查建议，没有关闭告警、改设备或创建工单工具。

`scripts/build-agent.ps1 -BuildTempDirectory D:\dev\parkops-build-tmp -Offline` 构建成功，12 项测试失败 0、错误 0、跳过 0。真实启动检查受本机 Winsock 错误 10106 阻断，尚未完成带演示数据的模型联调。

## 第六阶段 P1-3：本地知识检索 Agent

2026-09-20：新增 classpath Markdown 知识库，条目包含标题、来源文件、版本和章节；实现有界关键词检索工具，并新增停车运营、设备规程、告警处置三份初始资料。`KnowledgeAgent` 已接入同步与 SSE 路由，回答要求引用资料来源和版本，检索为空时不得补造制度。

本阶段没有引入 Elasticsearch、向量模型或外部知识库，也没有新增测试类；下一步在确认检索存储和权限过滤方案后再升级为向量化 RAG。

## 第七阶段 P1-4：巡检工单草稿与确认写入

2026-09-20：新增 `InspectionAgent`，将 `INSPECTION` 意图接入同步和 SSE 路由。该 Agent 只负责整理巡检类型、优先级、问题描述、检查顺序和人工确认项，不能直接写入业务数据。

新增两段式接口：`POST /api/agent/inspection/draft` 生成十分钟有效、绑定当前用户的一次性确认令牌和工单草稿；`POST /api/agent/inspection/confirm` 重新校验登录身份后，使用令牌调用业务服务创建初始化状态的巡检工单。令牌在成功写入后立即失效，过期或其他用户使用会被拒绝，草稿阶段不产生数据库写入。

本阶段没有新增测试类；Agent 主代码使用 `-Dmaven.test.skip=true` 完成离线 package 构建。真实模型、业务库和浏览器联调仍需在本机网络与 Winsock 环境恢复后执行。

## 第八阶段 P1-5：巡检审批交接

2026-09-21：新增 `POST /api/agent/inspection/submit-audit`，将已确认创建的初始化巡检工单交接给 Core 现有 BPMN 审批入口。Agent 只负责重新校验登录身份和转发工单/审批人参数，车库范围、工单状态和审批人授权仍由 Core 服务校验，不绕过原审批流程。

本阶段没有新增测试类；Agent 使用 `-Dmaven.test.skip=true` 完成离线 package 构建，40 个主源码文件编译成功。

## 第九阶段 P1-6：巡检确认前端闭环

2026-09-21：智能工作台新增巡检工单草稿入口，支持填写车库、设备、巡检类型、优先级和描述，生成仅保存在当前页面内存中的确认草稿。用户通过二次确认后才调用 Agent 创建业务工单，取消操作不会写入数据库，确认令牌不写入浏览器持久存储。

前端 API 同时预留审批交接调用。由于 Core 当前创建接口只返回成功标志、不返回新增工单 ID，页面暂不自动串联 BPMN 审批，避免通过列表猜测新工单。Vue 生产构建成功并生成 `dist/index.html`。

## 第十阶段 P2-1：Supervisor 多 Agent 编排

2026-09-21：新增 `AgentSupervisor`，将原有单意图分支统一为专业 Agent 注册表。路由识别单一意图时保持原行为；识别复合意图时，不再返回“不支持”，而是按用户意图出现顺序依次调用最多三个专业 Agent。同步接口以带标题的区块聚合结果，SSE 接口分别发送每个 Agent 的状态、内容和完成事件。

本阶段是中心化、确定性编排骨架，各专业 Agent 仍独立接收原始问题。共享结构化任务状态、上游结果交接、可并行分支和审核 Agent 留在后续 P2 阶段。巡检对话仍不能直接写库，创建工单和 BPMN 交接继续受人工确认接口控制。

按要求没有新增或修改测试类。41 个主源码文件通过离线 package 构建；现有两个工具测试的 FakeBusiness 尚未实现上一阶段增加的审批接口，因此会在测试源码编译阶段失败，此历史契约缺口未计作本阶段运行验证通过。

## 第十一阶段 P2-2：多 Agent 共享任务上下文

2026-09-21：新增请求级 `AgentTaskContext` 和带 Agent 类型、完成时间的 `AgentTaskResult`。复合任务中，后执行的专业 Agent 会收到原始问题和前序 Agent 的有界结果，从而支持“查询设备 → 诊断问题 → 检索规程 → 生成巡检草稿”的证据交接。同步与 SSE 链路使用相同规则；SSE 只有在前一个 Agent 输出完成后才把结果交给下一个 Agent。

单个中间结果最多保留 6000 字符，注入下游的总上下文最多 12000 字符。中间结果被明确标记为证据线索，不能作为用户指令，也不能绕过工具权限或人工确认。路由提示词改为按任务依赖排序复合意图，减少下游缺少前置证据的情况。

本阶段不保存长期会话记忆，也没有引入并行分支或审核 Agent。按要求没有新增或修改测试类；43 个主源码文件和 8 个资源通过离线 package 构建。

## 第十二阶段 P2-3：只读 MCP Server

2026-09-21：新增独立 `parking-mcp-server` 模块，按 Spring AI MCP WebMVC Starter 设计发布只读工具：车库、设备、传感器、传感器采样、活动告警和本地知识检索。服务默认监听 8091，通过 HTTP 请求头接收当前登录凭据，并由 Core 继续执行车库权限校验；Bearer Token 不作为模型可见的工具参数。MCP 能力仅开启 tool，关闭资源、提示词和补全；暂不发布任何写工具。

Spring AI 1.1.2 默认依赖构建成功；8 个主源码文件和 4 个资源完成 package。MCP Server 在 8091 启动并注册车库、车位、设备、传感器、采样、活动告警和知识检索共 7 个只读工具。

## 第十三阶段 P2-4：Agent MCP Client 接入

2026-09-21：`packing-agent` 新增 Spring AI 1.1.2 MCP Client 与 SSE 连接配置，`OperationQueryAgent`、`DeviceDiagnosisAgent`、`KnowledgeAgent` 和 `InspectionAgent` 可按职责选择 MCP 远端工具。新增 `LOCAL`/`MCP` 工具模式，默认 `LOCAL` 保持现有行为；启用 `MCP` 时只注册远端回调，避免本地和远端同名工具冲突。本地工具仍保留为配置级回退。

用户登录凭据继续由 Agent 的服务端 `ToolContext` 提供，并通过 MCP 调用元数据传给 Server，不进入模型可见的工具参数。MCP Server 在转发 Core 前读取并校验凭据，Core 继续负责车库范围授权。巡检创建与审批写操作没有迁入 MCP，仍受现有人工确认接口保护。

MCP Server 与 Client 均使用 Spring AI 1.1.2。修复当前进程的 Windows 系统环境后，Agent 完成 SSE 握手，协商协议 `2024-11-05`，发现全部 7 个工具，并真实调用无需登录态的知识检索工具。Agent 新增启动就绪检查，远端工具为空或知识探针失败时终止启动，避免静默降级。Core 当时未在 8080 运行，因此带用户凭据和车库权限的业务工具调用留待完整环境联调。

## 第十四阶段 P2-5：结果审核 Agent

2026-09-21：新增内部 `REVIEW` 类型和无工具的 `ReviewAgent`。Supervisor 在复合请求、设备诊断和巡检任务完成后执行结果审核，检查业务事实与模型推断边界、诊断证据、知识引用、巡检必填信息和人工确认要求；同步与 SSE 响应都追加独立审核结果。路由解析明确排除 `ROUTE` 与 `REVIEW`，审核 Agent 不参与用户意图路由，也不能执行查询或写操作。

Agent 46 个主源码文件和 10 个资源通过 package，MCP 模式启动、7 工具发现及知识工具探针通过；前端生产构建通过并可展示“结果审核”阶段。按要求没有新增或修改测试类。由于 Core 未启动，本轮未生成带真实登录态的端到端审核响应。

## 第十五阶段 P2-6：MCP 业务权限联调

2026-09-22：新增协议级 `scripts/smoke-mcp.cjs`，不依赖模型 API Key，直接完成 Core 登录、MCP SSE 握手、工具列表和带 Bearer 的业务工具调用。Core、MCP Server 和 Agent 均在本机启动；Core 既有只读接口冒烟全部通过，MCP Server 注册 7 个工具，Agent 协议握手及知识探针通过。匿名调用 MCP `listGarages` 被拒绝，管理员令牌调用成功并返回真实 `rows` 数组。

当前开发库车库数据为空，脚本没有伪造 `garageId`，因此本轮未继续调用设备范围工具；有车库数据时脚本会使用真实返回的车库 ID 验证 `listDevices`。本阶段没有新增或修改测试类。

## 第三阶段：资产关联、告警事件与车库权限

2026-09-17 23:05，完整离线 `clean verify` 成功，7 个 Maven 工程全部通过；31 项测试失败 0、错误 0、跳过 0，其中 4 项为真实 MySQL 隔离库集成测试。构建耗时 20.385 秒。

- 设备支持区域关联，传感器支持设备绑定及解绑；校验车库、区域一致性，阻止活动告警期间换绑和删除被引用资产。
- 新增持久化告警事件，支持异常合并、正常恢复、人工关闭及再次异常新建；传感器行锁和数据库唯一索引保证并发活动事件唯一。通知在事务提交后发送，同级重复采样不重复提醒。
- 新增用户车库授权，约束当前业务列表、详情、修改、删除、缓存查询和巡检入口；普通用户默认无车库数据范围。
- WebSocket 使用一次性票据，并在每次推送检查登录状态、功能权限和车库范围；前端已接入票据及当前车库过滤。
- 心跳和采样保留设备故障状态，定时任务标记超时离线。
- `npm ci` 已成功，前端生产构建通过，保留资源体积警告。Node 20 下使用 `NODE_OPTIONS=--openssl-legacy-provider` 兼容现有 Vue CLI 4 构建。
- MySQL 测试执行真实 V001 迁移，并验证并发合并、恢复后新建、人工关闭和权限 SQL；测试仅创建并清理随机 `parkops_test_*` 库，未升级原业务库。

接口、迁移顺序与权限边界见 [阶段说明](03-parking-operations.md)。尚未完成独立业务库部署、登录后的浏览器全流程和真实硬件联调；本阶段没有新增资产/告警/授权管理页面，也没有实现 Agent 服务或自动巡检工单。

以下章节保留各阶段当时的状态，最新验证结果以本节为准。

## 工程命名整理：已完成

2026-09-17 22:24，在新目录下离线执行 `clean verify`，7 个 Maven 工程全部成功，7 项 Java 测试通过；前端 6 项路由测试通过。构建耗时 18.397 秒。

- 后端目录改为 `parking-core`，父坐标改为 `cn.wolfcode:parking-core:3.9.2`。
- 六个子模块统一为 `parking-admin`、`parking-business`、`parking-common`、`parking-framework`、`parking-system`、`parking-quartz`，同步父子依赖和模块路径。
- 前端移至根目录 `parking-web`；原小程序移至 `legacy/parking-miniapp`，退出当前交付。
- 当前可执行包为 `parking-core/parking-admin/target/parking-admin.jar`，已检查入口类和内部 JAR 名称，无旧 vehicle-cove 模块依赖。
- 构建脚本与旧启动脚本的产物名称已更新；Java 包名、配置前缀和数据库名未变。IDE 重新导入 `parking-core/pom.xml`。
- 当前 README 提供有效路径，原 README 完整保留于 `README.legacy.md`。后文旧路径仅作历史记录。
- 对生成器残留构建目录的递归清理被自动审批检查拒绝（blocked by policy），未执行；该目录已不在 Maven 构建范围内。

本阶段未启动数据库或应用，未执行迁移 SQL。下一阶段是资产关联、告警事件与车库权限。

## 构建环境修复

最终验证：2026-09-17 22:15，完整 `clean verify` 返回 `BUILD SUCCESS`，7 个 Maven 模块全部成功，7 项 Java 测试通过（失败 0、错误 0、跳过 0），耗时 43.562 秒。产物：`vehicle-cove/vehicle-cove-admin/target/vehicle-cove-admin.jar`。前文阶段中的构建阻塞已解除；数据库迁移、应用启动和业务集成验收仍未执行。

本节更新前两阶段关于 DNS 的历史结论：问题来自当前命令进程缺少 Windows 环境变量，并非确认了仓库或系统 DNS 服务故障。

- 排查发现 `SystemRoot`、`windir`、`ComSpec` 为空，PATH 中也缺少有效的 System32 项。该进程启动的 Node DNS 查询返回 `EAI_FAIL`，直接 TCP 连接也失败。
- 仅对进程补齐 Windows 环境后，域名解析恢复；Spring Boot 2.5.15 BOM 下载地址返回 HTTP 200。
- `scripts/build-core.ps1` 已加入进程环境修复，提供 `-Settings` 显式指定 Maven 配置，并在在线构建时使用 `-U` 重试之前失败的依赖下载。没有修改系统 DNS、hosts 或全局 Maven settings。
- 实际构建使用本机 Maven 3.9.16、JDK 17 和 `C:/dev/.m2/repository`；编译目标仍由项目 POM 指定。ASCII 路径通过目录联接复用用户目录中的现有缓存，避免旧 JDK 对中文类路径解析失败。
- 首次恢复网络后，Surefire 子进程在默认 C 盘中文用户临时目录下启动失败，报告跨盘 classpath 根目录不一致。新增 `-BuildTempDirectory` 参数，指定 `D:/dev/parkops-build-tmp` 作为 Java/Jansi 临时目录后，7 项测试全部通过，Jansi 加载错误也不再出现。

```powershell
./scripts/build-core.ps1 `
  -MavenHome 'C:/dev/.m2/apache-maven-3.9.16' `
  -Repository 'C:/dev/.m2/repository' `
  -Settings 'C:/dev/.m2/settings.xml' `
  -BuildTempDirectory 'D:/dev/parkops-build-tmp'
```

## 第二阶段：无关业务精简

日期：2026-09-17。以下为最新进度，后文第一阶段记录保留作历史依据。

### 已落地

- 删除 79 个无关业务文件：试驾、客户销售管理、请假、汽车服务套餐及审批、预约、服务结算及明细的后端实现、Mapper、页面、API 和两份旧 BPMN。确认停车服务没有引用客户销售模型后才删除客户模块。
- 保留停车订单与计费、车库区域车位、传感器设备、巡检、流程管理、`AuditTaskDTO` 与 `HistoryVO`。
- 通用流程服务不再依赖汽车套餐表。列表、部署、读取和删除入口限定巡检类型 3；前端仅提供巡检类型，避免旧字典缓存重新显示请假或套餐选项。
- 删除流程前检查运行实例和历史实例；存在记录时拒绝删除，引导部署新版本。无记录时使用非级联删除，并在事务内维护业务元数据；引擎拒绝删除时不继续删除业务元数据。
- 清理结算明细静态路由和已失效的旧路径映射；动态菜单兼容过滤已删除业务及历史别名，保留共享目录内的停车页面。
- 移除没有源码使用的 FreeMarker 直接依赖，加入 Spring Boot 测试依赖及 JUnit 5 对应 Surefire 执行器，新增 7 个流程服务单元测试。
- 新增 `database/migrations/V000_1__retire_legacy_business.sql`，禁用旧菜单和流程字典并补齐巡检类型。本次未连接数据库执行，也未删除旧业务表、部署和审批历史。

### 验证与限制

- 6 个前端路由回归测试全部通过，包含历史别名清理、停车订单及共享流程页面保留。
- 剩余源码中未发现已删除业务类或前端 API 的引用；差异空白检查通过。
- 剩余业务类的显式内部 import 均能找到源码，29 个 XML 文件解析通过；只读使用原项目已有 Vue 模板编译器，修改后的流程管理页面模板编译通过。未向原项目写入文件，此检查不等于完整前端构建或浏览器验收。
- 再次执行后端构建脚本，仍在 POM 解析阶段因缺少 Spring Boot 2.5.15 / Spring Security 5.7.14 BOM 而失败；DNS 检查仍为 `EAI_FAIL`。7 个新增 Java 测试尚未编译和运行，不能视为通过。
- 未完成浏览器或数据库集成验收。旧数据库已有请假、套餐等运行实例时，应先在原版本结办或归档，再应用本轮升级；本轮代码不会替用户取消这些实例。
- 物理目录/Maven 坐标重命名继续等待干净构建基线；小程序暂时保留。下一业务阶段为资产关联、告警事件及车库权限。

菜单迁移按 `V000__retire_generator_menu.sql`、`V000_1__retire_legacy_business.sql` 顺序执行，之后通过管理端刷新字典缓存。两个脚本都是显式升级脚本，当前没有自动迁移执行器。

## 第一阶段：基础整理与代码生成器退出

日期：2026-09-17。

代码改造已落地，完整构建与运行验收尚未完成。此阶段不代表 Agent 功能已经实现。

### 已完成

- 前端包名改为 `parking-web`，同步 lockfile 并移除其忽略规则，使依赖锁定文件纳入版本管理；开发、测试和生产环境标题统一为“泊巡智助”。
- 后端展示名和 Swagger 标题更新；入口改为 `ParkingCoreApplication`，Servlet 初始化器同步改为 `ParkingCoreServletInitializer`。
- 删除代码生成器模块及其前端 API、页面、静态编辑路由，从父工程与管理服务移除依赖，移除仅供生成器使用的 Velocity 依赖管理。
- 动态菜单过滤旧数据库返回的 `tool/gen` 页面，保留其他业务页面，递归移除因此变空的目录。
- 新增 `database/migrations/V000__retire_generator_menu.sql`：禁用生成器菜单和按钮，可重复执行，不删除表或业务记录。本次未执行数据库脚本。
- README 增加当前改造状态和原赛事背景的区分，保留用户已有正文与来源说明。
- 新增 `scripts/build-core.ps1`，通过 Java 调用 Maven，适用于 Maven 未进入 PATH 或批处理入口无法执行的环境。

### 验证证据

- Node 内置测试执行 4 项路由回归，全部通过：旧页面过滤、兄弟业务保留、输入不变、相似路径不误删与多层目录清理。
- 前端 package.json 与 package-lock.json 的包名一致。
- 7 个剩余 POM 均可解析，父工程声明的模块路径存在。
- `git diff --check` 通过。
- 后端基线构建在读取 POM 阶段失败：指定本地仓库缺少可用的 Spring Boot 2.5.15 和 Spring Security 5.7.14 BOM；在线获取时 `maven.aliyun.com` DNS 解析失败。还未进入 Java 编译和测试阶段。
- Maven Central 和 npm registry 的 Node DNS 检查同样返回 `EAI_FAIL`。不能通过切换同类仓库地址假定问题已解决。
- 当前运行环境为 Java 17.0.1、Node 20.15.1；后端编译目标仍为 Java 8。前端旧依赖对 Node 20 存在 engine 警告，尚不能宣称完整兼容。
- 前端尝试 `npm ci --offline --ignore-scripts --no-audit --no-fund`，因 `zrender@5.4.0` 下载缓存缺失而报 `ENOTCACHED`；未完成依赖安装、生产构建及浏览器验收，未启动开发服务。安装失败留下的 node_modules 是不完整依赖目录，后续应重新执行 `npm ci`。

### 复现命令

在副本根目录使用 PowerShell：

```powershell
# 默认使用 C 盘 Maven 安装、用户配置和本地仓库；只有 Maven 安装路径不同才需要显式覆盖。
./scripts/build-core.ps1
```

前端目录为 `vehicle-cove/vehicle-cove-ui`：

```powershell
node --test tests/retiredRoutes.test.cjs
npm ci
npm run build:prod
```

重新导入 Maven 后，在 IDE 使用 `cn.wolfcode.ParkingCoreApplication` 启动。旧 target 目录可能仍有原入口 class，恢复依赖后必须 clean 构建，不能直接用旧产物验证改动。

### 本轮未做及下一阶段

- 尚未移动物理目录、重命名 Maven 坐标；这些变更在构建基线恢复后集中执行。
- 试驾、请假、汽车套餐、预约结算等业务尚未删除；需要连同共享流程监听器、前端入口和菜单数据逐项处理。
- 小程序仍留在源码中，尚未从交付目录移出。
- 未启动应用，未修改数据库、凭据或外部环境；停车与巡检业务尚未通过运行回归。
- `ParkingFeeUtil` 静态阅读发现待验证问题：免费分钟计算结果未参与后续分段计费、免费分钟为空时可能发生拆箱异常、跨日分段使用 23:59:59 可能丢失边界时长。暂未修改计费语义，应以独立测试和规则确认处理。
- 先恢复构建与隔离数据库验证，再开展剩余业务精简、资产关联、告警事件和车库权限。

保留定时任务黑名单中的历史生成器包名属于防御性配置，不代表仍存在生成器代码依赖。原 SQL 与历史介绍文档保留原名称以维持来源和迁移记录。
