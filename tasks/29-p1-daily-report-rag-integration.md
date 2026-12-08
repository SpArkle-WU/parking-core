# P1 日报历史、RAG 混合召回与联调

## 状态

- 状态：implemented（代码与构建已完成；运行中的数据库/服务联调待环境恢复后执行）
- 范围：运营日报历史与导出、向量+词法混合召回与引用评测、低依赖接口异常检查
- Docker：本阶段不处理

## 已完成

- 新增 `ops_daily_report` 日报历史实体、Mapper、Service、Controller 和中文迁移脚本。
- 日报 Agent 生成后按车库和日期幂等保存，并返回 `reportId`。
- 智慧运营中心支持历史日报查询、详情查看和 TXT 导出。
- RAG 支持 ES/本地向量召回与词法召回并行执行，按可配置权重进行 RRF 融合和轻量重排；ES 不可用时保留词法回退。
- 评测用例支持引用标题/章节、最少引用数和来源断言，结果保存 `citationPassed`。
- 新增 `scripts/smoke-p1-日报-rag联调.cjs`，凭据仅从环境变量读取。

## 验证证据

- Core：离线 Maven `parking-business` 及依赖模块 package 成功。
- Agent：离线 Maven Java 17 package 成功。
- Frontend：Node 测试 9/9 通过；Vue production build 日志完成。
- `node --check scripts/smoke-p1-日报-rag联调.cjs` 通过；`git diff --check` 通过。

## 待执行

- 在 MySQL、Redis、Agent、ES 可用且 Winsock 环境恢复后执行中文迁移脚本。
- 使用 `PARKOPS_USERNAME`、`PARKOPS_PASSWORD` 执行 smoke 脚本；需要真实模型时额外设置 `PARKOPS_RUN_LLM=true`。
- 补充已落库评测用例的引用断言并运行评测批次。
