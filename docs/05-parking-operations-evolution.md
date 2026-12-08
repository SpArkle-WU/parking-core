# 停车运营闭环 P0～P2 实施与数据库设计

## 1. 目标与现状边界

本文保留后续运营演进设计，不是可直接执行的数据库迁移。2026-10-14 已实现的告警诊断、人工确认建单、检查项执行和复核闭环见 [阶段三验收](../tasks/34-agent-business-closed-loop.md) 与 [实际接口](04-agent-readonly.md)；本文其余方案不能据此视为已实现。

现有能力：

- `ops_alarm_event` 已实现同一传感器规则的活动告警合并、恢复与人工关闭。
- `ops_alarm_resolution` 保存 Agent 诊断、知识引用及人工确认后的巡检工单关联。
- `bus_inspection_order` 已接入 BPMN，`status=0/1/2/3/4` 分别表示待提交、审核中、通过、拒绝、撤销。
- `ops_inspection_execution` 已实现独立执行/复核状态、结构化检查项、现场结果和乐观锁；由人工确认生成的告警工单与处置记录原子关联。后文自动派单、SLA 和完整事件时间线属于另一阶段范围。
- 车库数据范围由 `sys_user_garage` 和服务层校验控制。

关键设计结论：

1. 不把告警、审批和现场执行塞入同一个状态字段。
2. Agent 只负责归纳、诊断和推荐；建单、派单、升级由确定性规则执行并写审计事件。
3. 自动建单不等于自动审批。需要审批的工单仍进入现有 BPMN；设备停用、费用调整和告警关闭继续保留人工确认。
4. 所有自动动作必须可重放、可追溯、可幂等，且继续执行车库授权校验。

## 2. 分期范围

| 阶段 | 功能 | 交付结果 |
| --- | --- | --- |
| P0 | 异常自动建单派单、SLA 超时升级、事件闭环时间线 | 从告警产生到现场处理、复核、关闭形成可查询闭环 |
| P1 | 告警关联与根因分析、车位异常识别、设备健康评分 | 降低重复告警，主动发现异常并提前维护 |
| P2 | 收费异常对账、运营预测、知识自动沉淀 | 从故障处置扩展到经营与持续学习 |

## 3. 总体业务流

```mermaid
flowchart LR
    A[告警/车位/收费异常] --> B[确定性规则识别]
    B --> C[运营事件 ops_incident]
    C --> D[关联对象与根因关系]
    C --> E[生成巡检工单]
    E --> F[现有 BPMN 审批]
    F --> G[派单/接单/处理]
    G --> H[人工复核]
    H --> I[事件关闭]
    C --> J[SLA 定时扫描]
    J --> K[提醒/升级/转派建议]
    B --> L[Agent 诊断和知识推荐]
    L --> C
    C --> M[不可变事件时间线]
    E --> M
    F --> M
    G --> M
    J --> M
```

## 4. P0 详细设计

### 4.1 状态模型

`ops_incident.status` 表示运营事件：

```text
OPEN -> ASSIGNED -> IN_PROGRESS -> WAITING_VERIFY -> RESOLVED -> CLOSED
  |         |             |               |
  +---------+-------------+---------------+-> CANCELLED
```

- `RESOLVED`：现场人员声明已处理，但尚未完成业务复核。
- `CLOSED`：复核通过，或关联告警已恢复且满足自动关闭策略。
- 自动关闭只适用于明确配置的低风险恢复型事件；人工关闭原因仍写入现有告警表。

`bus_inspection_order.status` 继续只表示审批状态，不改变现有语义。新增 `execution_status` 表示现场执行：

```text
UNASSIGNED -> ASSIGNED -> ACCEPTED -> PROCESSING -> WAITING_VERIFY -> COMPLETED
      |           |            |              |
      +-----------+------------+--------------+-> CANCELLED
```

只有审批通过，或策略明确标记为“不需要审批”的低风险检查，才能从 `ASSIGNED` 进入 `ACCEPTED`。本阶段不实现自动审批。

### 4.2 自动建单与派单

触发条件使用规则配置，不由大模型自由判断：

- 告警达到配置等级且持续超过阈值。
- 同一设备在时间窗口内重复出现告警。
- 设备离线超过阈值。
- P1 接入后，由车位异常或设备健康规则触发。

幂等键建议为 `source_type + source_id + rule_code`。同一告警事件只能创建一个主运营事件，同一运营事件只能创建一个主巡检工单。

派单顺序：指定责任人 → 车库值班组 → 同技能且当前未超负荷人员 → 保持未分配并通知主管。自动派单结果必须写入时间线；无人可派时不得伪造责任人。

### 4.3 SLA

SLA 策略按车库、事件类型和等级匹配，优先级为：车库专用策略 > 全局策略；等级精确匹配 > 默认等级。

两个核心时限：

- 首响时限：从事件创建到接单或首次人工响应。
- 解决时限：从事件创建到进入 `RESOLVED`。

事件创建时将计算出的时限快照写入事件，避免以后修改策略导致历史统计变化。定时任务只扫描未完成且已到期记录，使用版本号或条件更新保证重复扫描不重复升级。

升级动作分级执行：站内提醒 → 通知主管 → 提升事件等级 → 建议转派。自动转派默认关闭，需要车库级显式配置。

### 4.4 事件时间线

所有状态变化和关键业务动作追加到 `ops_incident_event`，不更新或删除历史事件。至少包含：

- 事件创建、告警关联、诊断完成、工单创建。
- 提交审批、审批通过/拒绝/撤销。
- 派单、接单、开始处理、补充处理记录、申请复核。
- SLA 提醒和升级、复核通过/驳回、事件关闭/取消。

每个写接口接收 `requestId`，数据库对 `incident_id + request_id` 建唯一索引，防止前端重试或消息重复消费造成重复动作。

## 5. P0 数据库设计

以下是逻辑 DDL 草案。正式实施时应拆成中文命名、显式评审的存量升级脚本，并先在随机测试库验证；不得直接应用到当前业务库。

```mermaid
erDiagram
    OPS_INCIDENT ||--o{ OPS_INCIDENT_EVENT : records
    OPS_INCIDENT ||--o{ OPS_INCIDENT_RELATION : links
    OPS_INCIDENT ||--o| BUS_INSPECTION_ORDER : creates_primary
    OPS_SLA_POLICY ||--o{ OPS_INCIDENT : snapshots_to
    OPS_ALARM_EVENT ||--o{ OPS_INCIDENT_RELATION : related_alarm
    OPS_ALARM_RESOLUTION }o--|| OPS_ALARM_EVENT : diagnoses
    BUS_DEVICE ||--o{ OPS_INCIDENT : affects
    BUS_PARKING_SPOT ||--o{ OPS_INCIDENT : affects
```

### 5.1 运营事件 `ops_incident`

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id / incident_no | bigint / varchar(32) | 主键与业务编号，编号唯一 |
| garage_id | bigint | 车库数据范围 |
| incident_type | varchar(32) | DEVICE_ALARM、DEVICE_OFFLINE、SPOT_ANOMALY、FEE_ANOMALY 等 |
| level | varchar(8) | INFO、WARN、MAJOR、CRITICAL |
| status | varchar(24) | 运营事件状态 |
| title / description | varchar(200) / varchar(1000) | 标题和事实描述 |
| source_type / source_id / rule_code | varchar(24) / bigint / varchar(40) | 幂等来源；rule_code 非空，缺省使用空字符串 |
| device_id / sensor_id / spot_id / order_id | bigint nullable | 常用关联对象，便于过滤 |
| assignee_id / assignee_name | bigint / varchar(64) | 当前负责人快照 |
| response_due_at / resolve_due_at | datetime(3) | SLA 快照 |
| responded_at / resolved_at / closed_at | datetime(3) | 实际节点时间 |
| sla_status | varchar(16) | NORMAL、RESPONSE_BREACHED、RESOLVE_BREACHED |
| version | int | 乐观锁 |
| create_by / create_time / update_by / update_time | 通用字段 | 审计字段 |

索引与约束：

- `UNIQUE (incident_no)`。
- `UNIQUE (source_type, source_id, rule_code)`，用于来源幂等；无法稳定提供 sourceId 的批量规则另使用业务幂等键。
- `INDEX (garage_id, status, level, create_time)`，支持车库工作台。
- `INDEX (assignee_id, status, response_due_at)`，支持“我的待办”和 SLA 扫描。
- `INDEX (status, resolve_due_at)`，支持解决时限扫描。

### 5.2 事件对象关联 `ops_incident_relation`

用于 P1 将多个告警、设备、车位或订单归入同一事件：

- `incident_id`、`object_type`、`object_id`、`relation_type`（ROOT_CAUSE/SYMPTOM/IMPACT/WORK_ORDER）。
- 主键 `(incident_id, object_type, object_id, relation_type)`。
- 索引 `(object_type, object_id)`，从业务对象反查事件。

### 5.3 SLA 策略 `ops_sla_policy`

- `policy_code` 唯一；`garage_scope_id` 非空，`0` 表示全局，正数表示车库，避免 MySQL 唯一索引对 `NULL` 可重复的语义。
- `incident_type`、`level`、`response_minutes`、`resolve_minutes`。
- `escalation_plan_json` 仅保存通知层级等配置，不保存执行结果。
- `auto_reassign` 默认 `0`；`enabled`、`version`、审计字段。
- 唯一约束 `(garage_scope_id, incident_type, level, version)`。

### 5.4 不可变时间线 `ops_incident_event`

- `incident_id`、`event_type`、`from_status`、`to_status`。
- `actor_type`（USER/SYSTEM/AGENT）、`actor_id`、`actor_name`。
- `content` 保存可读说明，`payload_json` 保存有界结构化快照。
- `request_id` 用于幂等，`occurred_at` 使用毫秒精度。
- `UNIQUE (incident_id, request_id)`；`INDEX (incident_id, occurred_at, id)`。
- 默认禁止业务接口修改和删除。

### 5.5 扩展 `bus_inspection_order`

建议新增：

- `incident_id bigint NULL`，唯一索引，连接主运营事件。
- `execution_status varchar(24) NOT NULL DEFAULT 'UNASSIGNED'`。
- `accepted_time`、`started_time`、`completed_time`、`verified_time`。
- `verified_by`、`verification_result varchar(500)`。

保留现有 `status`、`instance_id` 和 BPMN 行为，不把新执行状态映射回审批状态。

## 6. P0 接口与任务

建议 Core 接口：

| 方法 | 路径 | 作用 |
| --- | --- | --- |
| GET | `/business/incident/list` | 按车库、状态、等级、责任人查询 |
| GET | `/business/incident/{id}` | 事件、关联对象、SLA 与时间线详情 |
| POST | `/business/incident/{id}/assign` | 人工派单/转派 |
| POST | `/business/incident/{id}/accept` | 接单并记录首响 |
| POST | `/business/incident/{id}/start` | 开始处理 |
| POST | `/business/incident/{id}/resolve` | 提交处理结果并等待复核 |
| POST | `/business/incident/{id}/verify` | 复核通过或驳回 |
| POST | `/business/incident/{id}/cancel` | 填写原因后取消 |
| GET | `/business/incident/{id}/timeline` | 查询闭环时间线 |

所有详情和写操作先校验事件原始 `garage_id`；列表必须在 SQL 层过滤授权车库。状态迁移使用条件更新，例如 `WHERE id=? AND status=? AND version=?`，冲突返回明确的 409 语义，不能静默覆盖。

后台任务：

- 告警事件创建/等级变化后，事务提交后发布内部领域事件；消费者按规则幂等建事件和工单。
- SLA 扫描每分钟运行，分批读取到期记录并条件更新。
- 通知失败只记录失败和重试，不回滚已经生效的业务状态。

## 7. P1 设计

### 7.1 告警关联与根因分析

先使用确定性特征形成候选组：同车库、同设备或区域、固定时间窗、规则依赖关系。Agent 只能对候选关系给出解释和置信度，不能直接关闭告警。

- 使用 `ops_incident_relation` 把根因告警标记为 `ROOT_CAUSE`，伴随告警标记为 `SYMPTOM`。
- 低置信度关系进入人工确认；确认结果写时间线并作为后续规则评估数据。
- `ops_alarm_event` 保持原始事实，不因聚合而删除或改写。

### 7.2 车位异常识别

首批规则：有车无订单、订单进行中但车位空闲、车牌不一致、超长停留、车位与传感器状态冲突。异常命中后创建 `SPOT_ANOMALY` 事件。

建议新增 `ops_anomaly_detection` 保存规则命中证据：`rule_code`、对象、窗口起止时间、事实快照、状态、对应 incidentId。唯一约束使用规则、对象和窗口起点，防止扫描重复建单。

### 7.3 设备健康评分

评分由可解释指标计算：在线率、告警次数、严重告警权重、平均恢复时间、重复维修次数、维护是否逾期。不要让 LLM 直接产生分数。

新增 `ops_device_health_snapshot`：`device_id`、`garage_id`、`statistic_date`、`score`、`grade`、各分项分数及 `evidence_json`；唯一 `(device_id, statistic_date)`。低于阈值时可创建维护事件，但仍遵守幂等和人工复核规则。

## 8. P2 设计

### 8.1 收费异常对账

新增 `ops_reconciliation_case`，记录订单、异常类型、期望金额、实际金额、差额、证据快照、处理状态和复核人。首批规则包括：已出场未结算、支付金额与规则计算不一致、重复支付、异常免费、人工抬杆但无订单。

金额调整、退款和免单必须人工确认并记录前后值；Agent 只能解释差异和推荐处理步骤。

### 8.2 运营预测

新增 `ops_forecast_snapshot`，按车库、指标、预测时间、生成时间、模型版本保存预测值和置信区间。预测与实时事实分区展示，不覆盖实际统计表；达到阈值只生成调度建议，不直接改变车库配置。

### 8.3 知识自动沉淀

从已关闭且复核通过的事件中生成知识候选，写入现有 RAG 文档的 `DRAFT/PENDING_REVIEW` 流程，不自动发布。建议新增 `rag_knowledge_source` 关联候选文档与事件、工单、告警，确保引用可追溯并避免同一事件重复生成。

## 9. 权限与审计

建议新增权限：

- `business:incident:list/query/assign/handle/verify/cancel`。
- `business:sla:list/edit`，仅管理员或运营主管。
- `business:reconciliation:list/handle/verify`。

自动任务以固定系统主体写入 `actor_type=SYSTEM`，不得模拟普通用户。Agent 写入处置建议时使用 `actor_type=AGENT`，同时记录模型配置版本、引用证据和实际发起用户；任何直接业务动作仍由 Core 权限与状态机最终裁决。

## 10. 开发顺序与验收

### P0-1 事件与时间线

- 建表、状态机、车库授权、幂等写入和事件详情页。
- 验收：重复请求只产生一次状态迁移；越权用户无法查看或操作；完整时间线可回放。

### P0-2 自动建单与派单

- 告警事务提交后触发规则；创建事件并复用巡检工单和 BPMN。
- 验收：同一告警只生成一个事件/主工单；无人可派时保持未分配；不发生自动审批。

### P0-3 SLA 与复核闭环

- 策略管理、时限快照、超时扫描、提醒升级和复核页面。
- 验收：修改策略不改变历史时限；重复扫描不重复升级；复核驳回可回到处理中。

### P1/P2

- 每项先建立确定性规则和离线回放数据集，再接入 Agent 解释或预测。
- 所有新规则必须覆盖跨车库隔离、时间边界、重复扫描、并发与失败重试。

## 11. 迁移与回滚策略

- 新表优先，现有表仅做向后兼容的可空列扩展；Core 先兼容旧数据，再启用新任务。
- 上线顺序：迁移脚本 → Core 只读兼容版本 → 写入功能开关 → 前端入口 → 自动任务。
- 自动建单、SLA 升级、自动转派分别设置独立开关，初始只记录“影子结果”，验证误报率后再启用真实写入。
- 回滚时先关闭任务和写入口；保留事件、时间线和工单数据，不执行破坏性删表回滚。

## 12. 明确不在本方案自动化的动作

- 自动审批、自动关闭高风险告警、自动停用设备。
- 自动退款、免单、修改计费规则或删除订单。
- 未经人工审核自动发布知识文档。
- 根据模型自然语言输出直接拼接 ID 或执行写操作。
