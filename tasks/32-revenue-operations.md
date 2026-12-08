# 停车营收与收费异常闭环

Status: implementing

## Goal

- 提供停车场营收总览、多维趋势、确定性收费异常对账、异常转运营事件、营收日报 Agent 与可解释趋势预测。

## Scope and safety

- Core 负责金额聚合、规则重算、异常判定和权限边界；Agent 只负责基于可信事实生成文字日报。
- 不自动退款、免单、改价、删除订单或修改计费规则。
- 数据库迁移只生成并验证，不默认应用到当前业务库。

## Acceptance

- 营收接口按授权车库和日期范围返回订单数、应收、实收、退款及支付方式分布。
- 对账任务幂等创建异常记录，并可显式转为 `FEE_ANOMALY` 运营事件。
- 趋势预测基于历史日营收平均值和线性趋势，返回算法说明与样本数。
- Agent 通过 Core 营收事实生成日报，不自行计算或执行财务写操作。
- 后端、Agent、前端相关测试与构建通过；迁移在隔离数据库验证。

## Implementation progress

- Added `ops_reconciliation_case` migration, idempotent reconciliation records, revenue overview API, daily payment aggregation and explainable seven-day linear-trend forecast.
- Added deterministic fee re-calculation against the order billing rule. Mismatches and completed-but-unpaid orders become reviewable cases; explicit user action can create a `FEE_ANOMALY` incident and use existing dispatch/SLA rules.
- Extended daily-summary facts with receivable, paid, refunded, paid-order and unpaid-completed totals so the existing Daily Report Agent can include revenue without calculating amounts itself.
- Added the revenue management page and API client.
- Validation: Core business tests passed (39 tests, 4 optional MySQL tests skipped); frontend Node tests passed (9/9); Vue production build passed. The migration has not been applied by this agent to the current database.

## Remaining

- The user confirmed that `停车营收与收费异常对账.sql` data has been applied to the target database. Configure at least one `FEE_ANOMALY` dispatch rule before enabling `PARKOPS_REVENUE_AUTO_INCIDENT_ENABLED`.
- Payment gateway settlement, actual refunds, invoices and bank reconciliation remain outside this first slice.
