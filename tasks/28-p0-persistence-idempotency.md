# P0 持久化与幂等

状态：implemented / runtime-blocked

## 已完成

- 新增 `ops_alarm_resolution`，保存告警快照、设备诊断、知识引用、处置状态、确认人和巡检工单关联。
- Core 新增 `/business/alarmResolution` 查询、创建和关联接口，并复用车库权限校验。
- Core 新增 `/business/inspectionOrder/confirmed-create`，以唯一 `order_no` 作为数据库幂等屏障。
- Agent 引入 Redis 草稿存储，使用 TTL、确认锁和确认结果缓存；服务重启后草稿不再依赖 JVM 内存。
- Agent 确认流程会先获取 Redis 锁，再调用幂等工单接口，成功后关联处置记录并缓存结果。
- Agent 写入处置记录沿用既有 `business:sensorData:alarm` 告警权限，车库运营人员无需额外申请新写权限。
- 新增中文 SQL：`database/migrations/告警处置记录与巡检草稿幂等.sql`。

## 验证

- Core `parking-business` 离线 package：通过。
- Agent 依赖解析、Java 17 编译和离线 package：通过；新增 Redis Starter 已写入 C 盘 Maven 仓库。
- SQL 隔离导入：未完成。当前 Windows Winsock 错误 10106 阻止 MySQL 建立 TCP socket，未修改正式库。
- 运行联调：未完成。相同 Winsock 10106 阻止 Core 连接 MySQL 和 Agent 建立 loopback HTTP 客户端。

## 使用前操作

1. 导入 `告警处置记录与巡检草稿幂等.sql`。
2. 确认 Agent Redis 配置：`PARKOPS_REDIS_HOST`、`PARKOPS_REDIS_PORT`、`PARKOPS_REDIS_DATABASE`、`PARKOPS_REDIS_PASSWORD`。
3. 重启 Core、Agent 和前端后重新登录。
