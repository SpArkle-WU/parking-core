# Agent 阶段三：告警到巡检业务闭环

Owner: Codex. Status: verified（开发与自动化验收；真实服务联调待执行）

## 验收目标

- 告警、结构化诊断、真实知识引用、验证项和巡检草稿通过处置记录关联。
- 验证项生成工单检查项，人工确认前不创建工单。
- 草稿支持查询、修改后重新确认、取消、过期和幂等确认；旧令牌失效。
- Core 原子完成建单、保存检查项和处置记录关联，避免跨 HTTP 部分成功。
- 审批、现场执行、人工复核分别查询和记录，不能把审批通过当作故障解决。
- 用模拟模型及业务 HTTP、Redis 替身完成异常到工单的自动端到端测试，并执行受影响模块验证。

## 范围

复用现有工单和审批流程，增加工单执行扩展记录；不引入微服务组件，不自动审批、关闭告警或修改设备。数据库脚本只生成并在可用的隔离数据库验证，不应用到用户业务库。

## 已完成

- `AlarmResolutionWorkflowService` 读取告警事实和知识证据，解析结构化诊断；保存 `source/version/citation`，将验证项直接转换为检查项，草稿携带 `alarmId/resolutionId`。
- `InspectionWorkflowService/InspectionDraftStore` 实现用户隔离、Redis 锁、草稿终态查询、修改换令牌、取消、过期、确认中恢复和幂等结果返回。修改不能清空告警检查项或伪造引用。
- `AlarmResolutionRecordService.confirmInspection` 用一个 Core 数据库事务完成工单、检查项和处置关联；告警已恢复或设备改变时拒绝新建。重复确认必须匹配原工单内容，旧单独关联接口不能绕过检查项。
- `InspectionExecutionService` 独立保存执行与复核状态，审批通过后开始执行、逐项提交现场证据、独立复核和驳回返工；管理员也不能自审，版本冲突不报告成功。
- Agent/Core 增加草稿状态及处置/工单进度接口，前端补充 API 封装。已确认告警证据不能通过通用工单编辑、删除破坏。
- 新增显式迁移 `database/migrations/巡检执行检查项与人工复核.sql`，依赖 `告警处置记录与巡检草稿幂等.sql`；新表保留关联、检查项、现场结果、三类状态及操作人。

## 验证证据（2026-10-14）

| 检查 | 实际结果 |
| --- | --- |
| Agent 离线 `clean verify` | 42 项通过，失败/错误/跳过均为 0；24.161 秒 |
| Core 离线 `clean verify`，`PARKOPS_MYSQL_TEST=true` | 49 项通过，失败/错误/跳过均为 0；42.714 秒 |
| `AlarmToInspectionEndToEndTest` | 3 项：活动告警到诊断证据、草稿、人工确认、重复确认和进度查询；恢复告警不建草稿；伪造 citation 不落库 |
| `InspectionWorkflowServiceTest` | 4 项：修改/取消/过期/越权/锁冲突、确认中恢复、同编号重试和引用校验 |
| `InspectionClosedLoopTest` | 7 项：关联幂等、确认校验、审批/执行/复核、返工、版本/权限、证据保护、旧关联入口及管理员自审限制 |
| `InspectionClosedLoopDatabaseTest` | 2 项真实 MySQL 隔离测试：迁移重复执行、提交关联及失败事务回滚；另有 4 项既有 MySQL 测试通过 |
| 前端前序验证 | Node 9 项通过；Vue 生产构建成功，保留既有警告。最终补丁只改 Core 与文档，复用本阶段此前结果 |

阶段三受影响源码与文档的差异空白检查通过。全仓 `git diff --check` 存在此前 `logs/sys-error.log` 的行尾空白，保留该运行日志，不作为本阶段源码验证失败。

构建参数均使用 `C:/dev/.m2/apache-maven-3.9.16`、`C:/dev/.m2/repository`、`C:/dev/.m2/settings.xml`、`D:/dev/parkops-build-tmp` 和 `-Offline`。最终 Maven 摘要在 `.build-temp/stage3-agent-final.log`、`.build-temp/stage3-core-final.log`；日志为忽略的本地验收产物。

隔离测试首次因夹具缺少告警必填 `last_value` 失败；修正夹具后通过，未放松业务数据库约束。测试创建并清理随机 `parkops_test_inspection_*` 库，没有向当前业务库应用迁移。

## 边界与后续验收

- 端到端自动测试使用真实 Agent 控制器/解析器/HTTP Client，但模型、Redis 和 Core HTTP 是替身；真实 MySQL 只用于 Core 数据库集成测试。不宣称真实模型、Redis、Core、BPMN 和浏览器全链路验收通过。
- 前端当前交付 API 封装；完整草稿编辑、现场执行、人工复核与关联进度页面仍待接入，未完成浏览器验收。
- 不自动审批或关闭源告警；复核通过与告警恢复是不同事实。
- 执行表保存当前快照；多次返工的独立审计流水未在本阶段实现。草稿及结果保留约24小时，之后应使用处置/工单 ID 查询持久记录。
- 实际 API、状态机、请求示例与迁移顺序见 [接口说明](../docs/04-agent-readonly.md)。
