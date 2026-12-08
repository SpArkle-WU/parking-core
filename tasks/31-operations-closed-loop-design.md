# 停车运营闭环 P0～P2 设计

Status: implementing

## Goal

- 在现有告警、处置记录、巡检工单和 BPMN 基础上，设计异常自动建单派单、SLA、闭环时间线及 P1/P2 演进方案。
- 给出可实施的数据模型、状态机、接口、权限、幂等和迁移边界。

## Deliverable

- `docs/05-parking-operations-evolution.md`

## Decisions

- 告警状态、审批状态和现场执行状态分离。
- 自动建单与确定性派单不等于自动审批。
- 复用 `ops_alarm_event`、`ops_alarm_resolution`、`bus_inspection_order` 和现有 BPMN；不建设平行工单体系。
- 以 `ops_incident` 作为跨告警、车位异常、收费异常的统一运营事件，以不可变时间线保存闭环审计。
- 本轮只完成设计，不生成或执行迁移，不修改业务数据。

## Validation

- 已对照当前初始化 SQL、V001 告警迁移、告警处置持久化迁移及对应 Java 实体。
- 文档明确区分现有能力、计划能力和不可自动化动作。

## Implementation progress

- P0-1 started: added the reviewed migration draft for `ops_incident`, immutable `ops_incident_event`, relation table, menu permissions, Core entities, garage-scoped service and explicit state-transition APIs.
- Incident creation currently uses an explicit, permission-gated `from-alarm` command. Automatic event consumption and automatic dispatch remain P0-2 and are not enabled.
- Added the frontend incident center with authorized-garage filtering, explicit action controls and a read-only timeline drawer; the live alarm dashboard can create or reopen the idempotent incident for an active alarm.
- Assignment resolves the trusted user name in Core and rejects missing, disabled or garage-unauthorized assignees. Handle actions are restricted to the assigned user or administrator.
- Validation: affected Core reactor tests passed (35 tests, 4 optional MySQL tests skipped); focused incident tests passed (5/5); frontend Node tests passed (9/9); Vue production build passed with existing asset-size warnings.
- SQL was imported twice into a disposable `parkops_test_incident_*` schema: 3 incident tables, 7 menu rows and 7 administrator grants remained singular. The disposable schema was removed afterward.
- P0-2 implemented: added dispatch-rule persistence and admin-only maintenance, transactional `ACTIVE` alarm lifecycle events, after-commit automatic incident creation, deterministic garage/type/level dispatch, and a one-minute bounded compensation scan. Recovery events are ignored; no automatic approval or alarm closure is performed. Automation is disabled by default until both reviewed migrations are applied.
- P0-2 validation: focused backend tests passed (12/12); full Core clean verify passed (39 tests, 4 optional MySQL tests skipped); frontend Node tests passed (9/9); Vue production build passed with existing asset-size warnings.
- The current shell could not establish a TCP connection to the local MySQL service (`ERROR 2004`, socket unavailable), so this round did not repeat disposable-schema import verification. Existing P0-1 isolated import evidence remains valid; P0-2 SQL still requires isolated-database verification before enablement.
- P0-2 database acceptance evidence was supplied by the user: incident tables = 3, menu 3337 = 1, administrator grant 3337 = 1, dispatch rules = 0 (migration succeeded; no rule has been configured yet).
- P0-3 first slice implemented: `ops_sla_policy` migration, admin policy CRUD endpoints, incident-time SLA snapshots, idempotent response/resolve breach timeline events, and a bounded scheduled scanner. SLA automation and automatic reassignment are disabled by default.
- P0-3 focused Core test/compile validation passed after wiring the SLA policy dependency; full P0-3 migration import and browser acceptance remain pending. Configure at least one SLA policy before enabling the SLA scanner.
- Frontend regression validation after the P0-3 API additions passed: Node tests 9/9 and Vue production build completed successfully.
- The requested P0-3 migration execution could not be performed from this shell because the local MySQL client still fails to create a TCP socket (`ERROR 2004`, Windows socket error 10106). No P0-3 schema or configuration was written by this agent, and no automation switch was enabled.
- Pending: execute `运营事件SLA策略与超时升级.sql` in the approved database, restart services, refresh permissions, configure dispatch/SLA rules, and complete authenticated browser acceptance.
