# parking-core 新库初始化

本目录初始化新库时只需执行 `parking-core-init.sql`。脚本自带创建和选择 `parking-core` 数据库的语句，也可以先手工创建同名空库，再执行整份脚本。数据库名带连字符，手写 SQL 引用时使用反引号：``USE `parking-core`;``。

需要演示 Agent 查询和设备诊断时，再按需执行 `parking-core-demo-data.sql`。该脚本只写入固定的本地演示记录，支持重复执行，不会被应用自动调用；不要把它当作生产数据迁移脚本。

## 导入

在 Navicat / DBeaver 中连接 MySQL，运行本目录的 `parking-core-init.sql`，编码选择 UTF-8。命令行也可以进入 MySQL 客户端后执行：

```sql
SOURCE D:/JavaProjects/vehicle-cove - 副本/parking-core/sql/parking-core-init.sql;
```

这是一次性空库初始化脚本，不是已有库的升级脚本。没有 DROP TABLE 或 DROP DATABASE；重复导入会因表已存在而报错，不要启用忽略错误继续执行。已存在业务数据的库继续使用仓库 `database/migrations/` 中的版本迁移脚本。

当前初始化已整合 V000、V000_1、V001 的最终结果，导入后不要再执行这些迁移。兼容目标为 MySQL 5.7.9+ / 8.x，本次已在本机 MySQL 完成真实导入验证；没有分别验证所有版本。

## 包含内容

- 系统账号、角色、部门、岗位、菜单、字典、配置和日志表。
- 车库、区域、车位、计费、停车订单、进出记录、设备、传感器、采样和巡检表。
- `sys_user_garage` 车库授权、`ops_alarm_event` 告警事件，及设备区域、传感器设备关联字段。
- 与当前依赖匹配的 Activiti 表结构及引擎版本记录，没有旧流程部署、任务或审批历史。
- Quartz 持久化调度表保留备用。当前调度配置使用默认内存模式，SQL 不会自动切换调度模式。

总计 67 张表。业务数据全部为空，不导入旧车辆、订单、采样、人员资料或历史日志。`bus_sensor_data.data_value` 为 VARCHAR(255)，与当前采样服务允许的长度一致。

菜单只指向当前存在的前端页面。业务页面为车位监控、流程管理，其余停车 API 的功能权限作为按钮权限保留，供角色配置使用；不创建尚未实现页面的菜单。

## 首次登录和连接

- 管理员账号：`admin`
- 初始开发密码：`ParkOps@12345`，数据库保存 BCrypt 哈希；首次登录后修改。
- 另有“停车运营员”角色，没有额外用户。新建普通用户后，需要分配功能角色，并通过车库授权接口指定数据范围。
- 初始车库为空，需要通过管理 API 创建业务资产。巡检流程尚未部署，提交巡检前由管理员在流程管理页面上传 `../bpmn/bus_device_inspection.bpmn20.xml`，流程类型选择设备巡检。

修改 `parking-admin/src/main/resources/application-druid.yml` 的主库连接地址、账号和密码。例如：

```yaml
url: jdbc:mysql://localhost:3306/parking-core?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&nullCatalogMeansCurrent=true
```

`nullCatalogMeansCurrent=true` 将 Activiti 元数据查询限制在当前库，避免同一服务器其他库的流程表影响初始化判断。本次没有修改应用连接配置，也没有创建或写入正式的 `parking-core` 库。切换数据库后应清理该应用独立 Redis 实例中的旧登录、菜单、字典及业务缓存，避免沿用旧库缓存。

## 验证记录

2026-09-17：在随机隔离 MySQL 库完整导入交付脚本，确认 67 张表、管理员、无孤立菜单、空业务表；核对全部 12 个业务实体对应的查询字段。使用项目实际 Activiti 依赖，在禁止自动建表的模式下成功启动流程引擎并部署现有巡检 BPMN。测试库已清理，原业务库未修改。

已删除被本脚本替代的 5 份旧文件：`ry_20260417.sql`、`vehicle-cove-java73.sql`、`vehicle-cove-java73_append.sql`、`fix_menu_paths_migration.sql`、`quartz.sql`。用于已有库升级的 `database/migrations/` 继续保留。
