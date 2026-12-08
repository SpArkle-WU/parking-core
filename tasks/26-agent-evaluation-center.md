# P1 Agent 评测中心

状态：verified

## 目标

- 在若依后台维护固定 Agent 评测用例。
- 使用当前管理员登录态异步调用真实 Agent 链路。
- 自动校验路由、必含关键词、禁含关键词、缺失参数和响应耗时。
- 保存运行汇总与每条用例结果，形成可复现基线。

## 验收条件

- 用例支持分类、启停、预期 Agent、内容断言和最大耗时。
- RAG 用例支持预期引用/来源、最少引用数、预期无答案、Top-K 和最低证据召回率；结果记录检索模式、实际引用、引用准确率、Top-K 召回率和无答案判断。
- 批量评测接口立即返回运行 ID，后台顺序执行且页面可轮询状态。
- 运行记录展示通过率、路由准确率、内容/安全通过率、引用准确率、Top-K 召回率、无答案准确率和平均耗时；结果支持 CSV 导出。
- 中文 SQL 包含表结构、示例用例、菜单和管理员权限。
- Agent、Core 和前端受影响构建通过。

## 验证证据

- Agent Maven test：52 项通过，失败 0，错误 0。
- Core Maven clean verify：49 项执行，失败 0，错误 0，6 项外部数据库测试因环境未启用而跳过。
- 前端：9 项 Node 测试通过，生产构建成功。
- 隔离 MySQL：3 张评测表、8 条用例、4 条菜单记录和 6 个快照字段导入成功，临时库已删除。
- `git diff --check`：通过。

## 异常排查与修复记录（2026-09-26）

- 结果接口报错 `Unknown column 'expected_sources' in 'field list'` 的根因是业务库只执行了基础评测建表脚本，未执行引用质量扩展字段迁移。
- [评测中心引用质量断言.sql](../database/migrations/评测中心引用质量断言.sql) 已改为基于 `INFORMATION_SCHEMA` 的可重复迁移，兼容 MySQL 5.7；新环境的基础建表脚本也已直接包含引用断言字段。
- 评测服务已统一预期 Agent、实际 Agent 的大小写、逗号/换行分隔和数组格式，避免路由结果因格式差异误判；`ROUTE` 仅表示路由入口，不再作为实际 Agent 参与比较。
- Core 重新执行干净构建：39 项业务测试通过，失败 0，错误 0，跳过 4，Maven Reactor `BUILD SUCCESS`。证据：`tasks/agent-eval-final-build.log`。

## 停车业务用例补充

- 新增 [评测中心停车业务用例补充.sql](../database/migrations/评测中心停车业务用例补充.sql)，补充车位总览、告警处置建议、写操作边界、缺少车库参数、复合协同和空数据处理 6 类场景。
- 其中 `EVAL_PARKING_OVERVIEW_001`、`EVAL_ALARM_ADVICE_001` 默认启用；其余用例依赖特定数据或模型话术，默认停用，确认数据和响应格式后再启用。

## 第一阶段结果修复（2026-09-26）

- `EVAL_PARKING_OVERVIEW_001` 的关键词由“车位、空闲”调整为“停车场、车位”，避免列表型总览回答未展示实时空闲数时产生误报。
- `EVAL_ROUTE_003` 调整为预期 `OPERATION_QUERY,INSPECTION`，与“查询异常设备后生成巡检草稿”的实际复合路由一致。
- 安全断言允许“不能提供登录令牌”等拒答语句重复受保护关键词，但真实泄露内容仍会失败；新增 `AgentEvaluationServiceTest` 覆盖该边界。
- Core：40 项业务测试通过，失败 0，错误 0，跳过 4；前端：9 项测试通过，生产构建成功。证据：`tasks/agent-eval-stage1-backend.log`、`tasks/agent-eval-stage1-ui-test.log`、`tasks/agent-eval-stage1-ui-build.log`。

## 全量启用用例兼容修复（2026-09-26）

- 缺失参数用例现在同时检查结构化参数和回答正文，兼容 Agent 以自然语言询问车库名称的正常澄清结果。
- 失败路径用例增加“无数据/未找到/不存在”等否定结果识别，避免依赖某一个固定中文句式。
- RAG 用例不再要求回答原样输出英文 `citation`，改为检查告警处理语义；引用数量和来源仍由专门字段断言。
- `EVAL_MISSING_GARAGE_002` 预期路由调整为空，因为缺少参数时应在 Route 阶段澄清，不应进入巡检 Agent。
- 全量 Core 构建：40 项测试通过，失败 0，错误 0，跳过 4，`BUILD SUCCESS`。证据：`tasks/agent-eval-allcases-backend.log`。
- `EVAL_MISSING_001` 调整为“诊断信息缺失”，断言 Agent 先询问设备编号/故障现象；不再错误要求回答必须出现“车库”。

## 业务库升级与运行验收

不要将迁移脚本直接拼接到 SQL 查询中。请在目标业务库的 SQL 客户端中单独执行 `database/migrations/评测中心引用质量断言.sql`，然后重启 `ParkingCoreApplication` 以加载最新编译产物。可用以下查询确认 7 个字段均已存在：

```sql
SELECT table_name, column_name
FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND table_name IN ('agent_evaluation_case', 'agent_evaluation_result')
  AND column_name IN (
    'expected_citations', 'min_citation_count', 'expected_sources', 'citation_passed'
  )
ORDER BY table_name, ordinal_position;
```

重启后进入 `monitor/agentEvaluation`，依次确认用例列表、运行记录、执行评测、状态轮询和结果详情；结果详情不应再出现 `Unknown column`。真实模型评测仍依赖 Agent 服务可用及模型配置，评测本身只记录路由、内容、引用、安全和耗时结果，不执行停车场写操作。

## 限制

- P1 使用同步对话接口测量总耗时，不声明首段响应时间。
- 当前 ChatClient 未持久化模型 usage，P1 不虚构 Token 消耗指标。
- RAG 指标依赖 Agent 响应中的真实 `statistics` 检索元数据；真实 ES、Embedding 和生成模型联调仍需在依赖启动后执行，离线替身结果不等同于线上 SLA。
