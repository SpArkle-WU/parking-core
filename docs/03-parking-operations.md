# 资产关联、告警事件与车库权限

## 数据升级

先在独立业务库执行 `database/migrations/V001__parking_operations.sql`，再部署新版本。脚本新增 `bus_device.area_id`、`bus_sensor.device_id`、`sys_user_garage` 和 `ops_alarm_event`，不会推断旧数据的设备关联，也不会将历史采样批量转成事件。

MySQL DDL 自动提交；此脚本按版本执行一次，不能重复执行 ALTER。原业务库尚未应用本脚本；本轮迁移验证使用自动创建并清理的随机测试库。

## 资产关联

- 设备新增/编辑接口支持 `areaId`；传感器支持 `deviceId`。存在关联时校验车库一致，以及已指定区域的一致性。
- 专用绑定接口：`PUT /business/sensor/{id}/device`，请求 `{"deviceId":123}`；传 `{"deviceId":null}` 解除关联。沿用 `business:sensor:edit` 权限，并校验传感器车库权限。
- 活动告警期间不能更改设备绑定；已绑定传感器的设备不能直接迁移区域或删除。
- 记录所属车库不可通过普通更新接口直接变更。新建记录不能指定已有 ID。

## 告警生命周期

采样以传感器行锁串行处理，同一传感器的 `THRESHOLD` 规则最多保留一个活动事件。数据库通过生成列和唯一索引再次保证活动事件唯一。

- 异常首次出现：创建 `ACTIVE` 事件，保存资产快照、等级和首次时间。
- 持续异常：更新最后时间、数值、等级和采样次数，保持事件 ID。
- 正常采样：转为 `RECOVERED`，记录恢复时间。
- 人工关闭：转为 `CLOSED`，记录操作人、原因和时间；不会伪造恢复时间。后续再次异常会新建事件。
- 无法解析的阈值采样拒绝入库，不会当作正常数据恢复已有告警。无阈值的二值烟雾传感器按 0/1 判断。
- 首次异常、等级变化和恢复才推送通知，且在事务提交后发送；相同等级持续上报只累积次数。

事件接口：

| 方法与路径 | 用途 | 功能权限 |
| --- | --- | --- |
| GET /business/alarmEvent?garageId=2&status=ACTIVE | 分页查询，可省略过滤参数 | business:sensorData:alarm |
| GET /business/alarmEvent/{id} | 事件详情 | business:sensorData:alarm |
| POST /business/alarmEvent/{id}/close | 请求体 `{"reason":"已完成现场确认"}` | business:sensor:edit |

原 `/business/sensorData/alarm/{garageId}` 保留为异常采样历史查询；新事件接口不与采样历史混用。本阶段不自动生成巡检工单，也未实现告警关联工单字段。

## 车库权限

功能权限仍由现有 RBAC 控制，新增的数据权限进一步限制可访问车库。系统管理员（用户 ID 1）拥有全车库范围；其他用户默认无授权，不能通过省略 garageId 获取全部数据。

- `PUT /business/garageAccess/{userId}/{garageId}`：管理员授予访问范围，重复调用幂等。
- `DELETE /business/garageAccess/{userId}/{garageId}`：管理员撤销访问范围。
- 当前停车 CRUD 入口、采样与事件查询使用服务层范围校验；列表在 SQL 中过滤，详情、更新、批量删除校验记录原始所属车库，缓存命中前也检查权限。
- 巡检提交、撤回、审批、历史和流程图检查车库范围；审批人需要车库授权。通用流程定义部署与删除限制管理员操作。
- 新增 Agent 工具应调用这些受控业务接口，不直接暴露 Mapper 或 IService 的通用批处理/自定义 SQL 方法。

## 实时推送与在线状态

WebSocket 仍使用 `/ws/parking`。客户端先通过已有登录身份调用 `POST /business/socketTicket` 取得有效期 30 秒的一次性票据，再通过首条消息 `{"ticket":"..."}` 认证。JWT 不放入 URL。未认证连接收不到业务广播；每次推送重新检查登录缓存、功能权限和车库授权，退出登录或撤销授权后不再推送。

心跳更新传感器最近联系时间，离线设备恢复在线，但不会清除已有故障状态。定时任务每分钟将超过 5 分钟无联系的在线传感器标为离线。心跳和采样共用现有 `lastReportTime` 字段；实时观测值的新鲜度应读取采样自身 `reportTime`。

## 验证范围

执行 `scripts/build-core.ps1` 运行常规测试；额外设置 `$env:PARKOPS_MYSQL_TEST='true'` 可运行真实 MySQL 集成测试。测试读取当前开发库的连接凭据，但仅在随机 `parkops_test_*` 数据库中建表和运行，完成后清理测试库。

已覆盖权限拒绝与撤销、跨车库关联、混合范围批量删除、硬件范围上下文清理、告警合并与恢复、通知去重、WebSocket 授权、心跳故障保留。MySQL 测试验证真实迁移、并发合并、恢复后新建、人工关闭和 SQL 数据范围过滤。

部署到业务库的迁移、登录后端到端巡检和真实硬件联调不属于本轮已通过的验证。后续阶段仍需完善审批与现场执行状态分离、Agent 工单确认及幂等提交。
