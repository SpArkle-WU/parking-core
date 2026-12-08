# ParkOps Agent 功能与逻辑优化方案

## 1. 文档目的

本文档用于指导泊巡智助（ParkOps Agent）下一阶段的功能完善和业务逻辑优化。

本阶段聚焦以下目标：

- 让“异常发现到巡检处理”成为清晰、可演示的业务闭环；
- 减少简单问题不必要的大模型调用；
- 明确各 Agent 的职责和调用顺序；
- 用结构化证据替代 Agent 之间的纯文本传递；
- 提升 RAG 结果的准确性、引用完整性和可解释性；
- 保持现有多进程架构，暂不引入微服务治理组件。

本文档描述的是优化计划。尚未完成的内容不能在简历或面试中描述为已经上线。

## 2. 当前架构与主要问题

当前项目由以下部分组成：

```text
parking-web
    ↓
packing-agent
    ↓
parking-mcp-server（可选工具通道）
    ↓
parking-core
    ↓
业务数据库
```

Agent 服务已经具备路由、运营查询、设备诊断、知识检索、巡检草稿、审核和人工确认等能力。当前主要问题集中在功能编排和调用逻辑：

1. 简单的车位、设备和告警查询也会进入路由模型、业务 Agent 和最终生成流程，模型调用成本和响应延迟偏高。
2. `RouteAgent` 主要输出 Agent 类型列表，复杂请求的执行顺序和上下文依赖仍需要进一步固化。
3. Agent 之间主要传递自然语言结果，后续 Agent 需要重新解析事实，容易产生歧义。
4. 设备诊断、知识检索和巡检草稿之间的业务关系还可以进一步串成闭环。
5. RAG 已具备本地文档解析和混合检索基础，但需要更明确地区分“原文检索”和“需要模型归纳的问答”。
6. `ReviewAgent` 已用于复合请求、诊断和巡检场景，但审核结果还需要结构化，才能真正参与流程控制。
7. 当前会话流式内容主要在请求结束时保存，异常退出时可能丢失尚未落库的部分内容。

## 3. 优化后的业务主线

项目统一围绕“停车设备异常处理”展开：

```mermaid
flowchart LR
    A[发现异常] --> B[查询实时设备事实]
    B --> C[检索维修规程]
    C --> D[分析可能原因]
    D --> E[生成排查建议]
    E --> F[生成巡检草稿]
    F --> G[人工确认]
    G --> H[创建巡检工单]
    H --> I[查询审批与执行进度]
```

各能力在这条主线中的职责如下：

| 能力 | 主要职责 |
| --- | --- |
| `RouteAgent` | 识别问题类型、业务实体和缺失参数 |
| `OperationQueryAgent` | 获取车库、车位、设备、传感器和告警事实 |
| `KnowledgeAgent` | 检索维修规程、运营制度和安全要求 |
| `DeviceDiagnosisAgent` | 基于事实和规程生成结构化诊断 |
| `InspectionAgent` | 将诊断结果转换为巡检草稿并查询流程状态 |
| `ReviewAgent` | 审核证据、引用、事实与推测及业务边界 |

Agent 不直接访问数据库。实时事实由 `parking-core` 提供，写操作继续通过人工确认和后端校验完成。

## 4. 优化一：增加确定性 Fast Path

### 4.1 目标

对参数明确、只读、结果确定的问题，直接调用受控业务接口并使用模板返回，避免不必要的模型推理。

### 4.2 目标架构

```mermaid
flowchart TD
    A[用户问题] --> B[身份确认与请求校验]
    B --> C{DeterministicQueryRouter}
    C -->|命中简单查询| D[FastPathExecutor]
    D --> E[parking-core受控接口]
    E --> F[模板化回答]
    F --> Z[会话保存]
    C -->|未命中或存在歧义| G[RouteAgent]
    G --> H[固定业务工作流]
```

### 4.3 第一批支持的问题

第一阶段只支持低风险的只读查询：

- 当前用户可以访问哪些车库；
- 指定车库的车位数量和状态汇总；
- 指定车库的设备数量；
- 指定车库的活动告警数量；
- 指定设备的当前状态；
- 知识文档的版本、章节列表和原文返回。

例如：

```text
“2号车库有多少个车位？”
→ 识别 PARKING_SPOT_COUNT
→ 提取 garageId=2
→ 调用 parking-core
→ 模板化返回结果
```

### 4.4 Fast Path 命中条件

必须同时满足以下条件才允许直达：

- 意图唯一；
- 参数完整且格式合法；
- 只读操作；
- 不需要跨模块推理；
- 不需要 RAG 归纳；
- 不需要人工确认。

无法唯一识别时必须回退到 Agent 流程，不能为了减少模型调用而错误直达。

### 4.5 建议新增组件

- `DeterministicQueryRouter`：规则、关键词和参数提取；
- `FastPathCommand`：统一表示确定性查询；
- `FastPathExecutor`：调用已有业务客户端或受控 MCP 工具；
- `DeterministicResponseFormatter`：按固定模板组织回答；
- `FastPathResult`：记录意图、数据来源、观察时间和 `usedModel=false`。

Fast Path 仍然必须经过 `parking-core` 的身份、RBAC 和车库数据权限校验。

## 5. 优化二：从 Agent 列表改为固定工作流

### 5.1 路由结果

将路由结果从单纯的 Agent 类型列表扩展为工作流和实体：

```json
{
  "workflow": "DEVICE_DIAGNOSIS",
  "entities": {
    "garageId": 2,
    "areaName": "A区",
    "deviceName": "出口道闸"
  },
  "missingParameters": []
}
```

`RouteAgent` 只负责理解问题和提取实体，真正的工作流选择和执行顺序由代码控制。

### 5.2 固定工作流

#### 运营查询流

```text
OperationQueryAgent → 直接返回
```

适用于车库、车位、设备、传感器和活动告警查询。

#### 知识问答流

```text
KnowledgeAgent → 返回知识答案
```

适用于制度、规程和维修手册问答。

#### 设备诊断流

```text
OperationQueryAgent → DeviceDiagnosisAgent → ReviewAgent
```

先获取实时事实，再进行诊断和审核。

#### 异常处置流

```text
OperationQueryAgent
→ KnowledgeAgent
→ DeviceDiagnosisAgent
→ InspectionAgent
→ ReviewAgent
```

适用于“查询异常、分析原因、检索规程并生成巡检草稿”的复合问题。

### 5.3 调度约束

- 单次请求最多执行三个业务阶段，审核阶段不计入业务阶段数量；
- 专业 Agent 按固定顺序串行执行；
- 后续 Agent 只能读取前序阶段产生的结构化结果；
- Agent 不允许自行启动未在工作流中登记的 Agent；
- 参数缺失时在工作流开始前返回澄清问题；
- 简单只读查询命中 Fast Path 时不进入工作流。

## 6. 优化三：结构化 AgentTaskContext

### 6.1 目标

减少 Agent 之间重复解析文本造成的事实丢失和语义歧义。

### 6.2 建议的数据结构

```java
public final class AgentTaskContext {
    private OriginalQuestion question;
    private ParkingPrincipal principal;
    private RouteEntities entities;
    private List<DeviceEvidence> devices;
    private List<SensorEvidence> sensors;
    private List<AlarmEvidence> alarms;
    private List<KnowledgeEvidence> knowledge;
    private DiagnosisResult diagnosis;
    private InspectionDraft draft;
}
```

### 6.3 诊断结果结构

```json
{
  "observedFacts": [
    "设备17当前状态为OFFLINE",
    "最近告警为COMMUNICATION_LOST"
  ],
  "possibleCauses": [
    {
      "cause": "控制器网络中断",
      "confidence": "MEDIUM",
      "evidence": ["活动告警17", "规程章节3.2"]
    }
  ],
  "verificationItems": [
    "检查控制器供电",
    "检查交换机端口"
  ],
  "citations": []
}
```

输出必须区分：

- `observedFacts`：业务接口直接返回的事实；
- `possibleCauses`：基于证据的模型推断；
- `verificationItems`：还需要人工或现场验证的项目；
- `citations`：知识来源和版本。

最终回答可以由模型生成，但业务流程使用结构化字段，不从自然语言回答中反向解析事实。

## 7. 优化四：完善 RAG 调用策略

### 7.1 区分两类知识请求

#### 直接检索型

例如：

- 查询某手册版本；
- 列出某设备的相关章节；
- 返回规程原文。

流程：

```text
规则识别 → searchKnowledge → 结构化或原文返回
```

此类请求不需要聊天大模型二次归纳。

#### 归纳解释型

例如：

- “道闸离线应该先检查什么？”
- “为什么不能直接断电重启？”
- “结合当前告警给出排查顺序。”

流程：

```text
RAG召回 → Top-K片段 → 大模型归纳 → 带引用回答
```

### 7.2 检索流程

```mermaid
flowchart LR
    A[知识文档] --> B[按标题和章节切分]
    B --> C[保存标题/版本/来源/章节]
    C --> D1[BM25或词法索引]
    C --> D2[向量索引]
    E[用户问题] --> F1[关键词召回]
    E --> F2[Embedding与kNN召回]
    F1 --> G[去重与融合]
    F2 --> G
    G --> H[相关性过滤与重排]
    H --> I[Top-K知识片段]
```

### 7.3 检索优化点

- ES 模式下使用 BM25 和 kNN 双路召回；
- 两路候选按 `source + version + section` 去重；
- 使用 RRF 或可解释的加权排名融合；
- 对标题、章节、设备类型、版本和关键词覆盖增加重排因素；
- 保留本地词法检索作为开发和测试基线；
- 设置最低相关性阈值；
- 无有效命中时明确返回“当前知识库未覆盖”；
- 回答必须带标题、章节、版本和来源引用。

## 8. 优化五：完善异常到巡检的业务闭环

### 8.1 告警关联信息

巡检草稿和最终工单应保存：

- `alarmEventId`；
- `deviceId`；
- `sensorId`；
- `garageId`；
- 诊断结果快照；
- 使用的知识引用；
- 草稿版本；
- 创建时间和确认人。

这样可以追溯“为什么创建这张工单”和“当时使用了哪些证据”。

### 8.2 巡检草稿状态机

```text
DRAFT
  ↓
WAITING_CONFIRMATION
  ↓
CONFIRMED
  ↓
ORDER_CREATED
  ↓
IN_PROGRESS
  ↓
WAITING_VERIFY
  ↓
COMPLETED
```

异常分支包括 `EXPIRED`、`CANCELLED`、`REJECTED` 和 `RETURNED`。

规则要求：

- 草稿修改后旧确认令牌失效；
- 重复确认返回原工单，不重复建单；
- 确认令牌和幂等键由后端生成和校验；
- Agent 只能生成草稿，不能直接写入巡检工单；
- 审批状态和现场执行状态分别管理。

### 8.3 进度查询

`InspectionAgent` 除了生成草稿，还应支持回答：

- 工单是否创建；
- 当前审批状态；
- 当前执行人；
- 是否已进入现场执行；
- 是否待复核；
- 是否已完成。

## 9. 优化六：让 ReviewAgent 参与流程控制

审核结果建议改为结构化对象：

```json
{
  "passed": true,
  "issues": [],
  "factCoverage": "SUFFICIENT",
  "citationCoverage": "COMPLETE",
  "riskLevel": "LOW",
  "revisedAnswer": "..."
}
```

审核重点：

1. 事实是否来自业务工具；
2. 可能原因是否被误写成确定事实；
3. 知识结论是否带引用；
4. 是否把草稿说成已经建单；
5. 是否存在跨车库数据；
6. 是否遗漏关键参数；
7. 是否出现超出业务权限的承诺。

处理规则：

- 轻微表达问题：修正最终回答；
- 证据不足：降级为“当前无法确定”；
- 参数缺失：返回澄清问题；
- 越权或高风险：阻止写入流程。

单一、低风险、确定性的 Fast Path 查询不执行 ReviewAgent。

## 10. 优化七：改进流式会话保存

### 10.1 建议的消息状态

```text
用户消息：completed
助手消息：streaming
助手消息：completed / cancelled / failed
```

助手消息应在开始时创建一条记录，生成过程中更新内容，结束时更新最终状态，不再只追加一条新消息。

### 10.2 增量检查点

不建议逐 Token 写库。可以采用：

```text
每隔数秒或累计一定字符
→ 更新助手消息内容
→ 正常结束更新为 completed
→ 用户停止更新为 cancelled
→ 异常更新为 failed
```

需要增加 `requestId`、消息关联 ID 和版本字段，避免重试或多标签页造成覆盖。

## 11. 测试与验收方案

### 11.1 Fast Path

- 明确问题命中正确意图；
- 参数缺失时不误直达；
- 非法 `garageId` 不调用 Core；
- 跨车库请求被 Core 拒绝；
- 返回结果包含真实观察时间；
- Fast Path 不调用聊天模型。

### 11.2 路由与工作流

- 单意图、复合意图和无关问题；
- 车库、区域和设备参数缺失；
- 路由 JSON 格式错误；
- 工作流顺序固定且最多执行三个业务阶段；
- 前序结构化结果能被后续 Agent 使用。

### 11.3 RAG

- 预期章节进入 Top-K；
- BM25 和向量两路结果可以融合；
- 文档版本和来源引用正确；
- 低相关问题不强行回答；
- 文档变更后索引内容更新。

### 11.4 诊断与巡检

- 事实、推测和待验证项字段完整；
- 告警、设备和巡检草稿正确关联；
- 草稿修改后旧令牌失效；
- 重复确认不重复建单；
- 审批、执行和复核状态不混淆。

### 11.5 流式输出与会话

- 正常完成保存 `completed`；
- 用户取消保存 `cancelled`；
- 失败保存 `failed`；
- 已生成部分可以恢复；
- 会话按用户和 `sessionId` 隔离；
- Redis、MySQL和内存回退路径行为一致。

## 12. 实施顺序

### 阶段一：理顺工作流

1. 定义运营查询、知识问答、设备诊断和异常处置四种工作流；
2. 扩展路由结果，输出工作流和实体；
3. 改造 `AgentTaskContext`，使用结构化证据；
4. 将诊断结果改为结构化对象；
5. 让 `ReviewAgent` 返回结构化审核结果。

### 阶段二：降低不必要的模型调用

状态：已实现（2026-10-14）。车位、设备、告警和知识元数据/原文已接入确定性 Fast Path；简单 `OPERATION_QUERY`/`KNOWLEDGE` 跳过 `ReviewAgent`；同步、SSE 和受保护查询接口提供请求级模型轮次、工具调用次数及命中决策。统计为有界进程内存，真实模型和业务服务联调另行验收。

1. 增加车位、设备和告警查询 Fast Path；
2. 增加知识版本、章节和原文直返；
3. 简单只读请求跳过 `ReviewAgent`；
4. 记录每次请求的模型调用次数、工具调用次数和 Fast Path 命中情况。

### 阶段三：补齐业务闭环

1. 建立告警、诊断、知识引用和巡检草稿的关联；
2. 将诊断验证项生成巡检项；
3. 完善草稿确认状态机；
4. 增加审批、执行和复核状态查询；
5. 完成异常到工单的端到端测试。

### 阶段四：提高 RAG 质量

1. 完善 ES BM25 与 kNN 双路召回；
2. 增加 RRF 融合和规则重排；
3. 增加最低相关性阈值和无答案判断；
4. 建立固定知识问答评测集；
5. 验证引用准确率和 Top-K 召回率。

### 阶段五：完善流式会话

1. 将助手消息改为创建后更新；
2. 增加周期性内容检查点；
3. 增加请求 ID、消息关联和版本控制；
4. 补齐取消、失败和恢复测试。

## 13. 暂不纳入本阶段的内容

本阶段暂不引入：

- Spring Cloud 全家桶；
- 注册中心和配置中心；
- API 网关；
- 消息队列；
- 微服务拆分；
- 生产部署、容灾和容量压测。

当前保持 `parking-web`、`packing-agent`、`parking-mcp-server` 和 `parking-core` 的既有边界，把精力集中在业务闭环、Agent 编排、RAG 质量和功能验证上。

## 14. 优化完成后的目标链路

```mermaid
flowchart TD
    A[管理员问题] --> B[身份确认与参数校验]
    B --> C{Fast Path命中?}
    C -->|是| D[确定性业务查询]
    D --> E[模板化回答]
    C -->|否| F[RouteAgent识别工作流和实体]
    F --> G{参数完整?}
    G -->|否| H[返回澄清问题]
    G -->|是| I[固定工作流编排]
    I --> J[获取实时业务事实]
    J --> K[检索知识规程]
    K --> L[生成结构化诊断]
    L --> M[生成巡检草稿]
    M --> N[ReviewAgent审核]
    N --> O{审核通过?}
    O -->|否| P[修正、降级或澄清]
    O -->|是| Q[返回诊断和草稿]
    Q --> R[人工确认]
    R --> S[后端校验并幂等创建工单]
    S --> T[查询审批、执行和复核进度]
```

## 15. 面试表达口径

优化后的项目可以这样描述：

> 我没有先堆微服务组件，而是先解决 Agent 业务逻辑问题。项目增加了确定性 Fast Path，让车位、设备和告警等简单查询直接走受控业务接口；复杂请求由路由 Agent 选择固定工作流，专业 Agent 之间通过结构化证据协作；RAG 负责提供带版本和来源的规程依据，诊断 Agent 输出事实、可能原因和待验证项，巡检 Agent 生成草稿，最终由人工确认后幂等创建工单。这样既减少了不必要的模型调用，也把项目从几个独立 AI 功能整理成了“异常发现到巡检处理”的完整业务闭环。

