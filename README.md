# 泊巡智助 · ParkOps Agent

智慧停车运营与巡检 Agent 平台，在云泊车海停车系统基础上分阶段改造。
当前已完成无关业务清理、工程命名整理、资产与告警后端，以及 Supervisor 路由编排、请求级 Agent 结果交接、只读运营查询 Agent、设备诊断 Agent、本地知识检索 Agent、巡检草稿/确认/审批交接流程、结果审核 Agent 和前端智能工作台闭环。Spring AI 1.1.2 只读 MCP Server 与 Agent MCP Client 已完成真实握手、7 个工具发现、匿名拒绝和带 Core 登录态的业务工具调用验证；向量化 RAG 与真实模型评测仍在后续阶段。

## 工程结构

```text
parking-core/              Maven 父工程 cn.wolfcode:parking-core:3.9.2
  parking-admin/           Spring Boot 启动入口与管理 API
  parking-business/        停车、设备、传感器、巡检和流程管理
  parking-common/          通用工具
  parking-framework/       安全认证和框架配置
  parking-system/          用户、角色、菜单与日志
  parking-quartz/          定时任务
  bpmn/                    设备巡检流程定义
  sql/                     parking-core 新库完整初始化 SQL 与导入说明
parking-web/               Vue 2 管理端
packing-agent/             Java 17 / Spring Boot 3 独立 Agent 服务
parking-mcp-server/       Java 17 / Spring AI MCP 只读工具服务
database/migrations/       分阶段升级 SQL，尚未自动执行
scripts/                   构建脚本
docs/                      实施记录
tasks/                     阶段验收清单
legacy/parking-miniapp/    原小程序存档，不属于当前交付
```

Java 包名 `cn.wolfcode`、配置前缀 `vehiclecove` 和旧数据库名称保留，以兼容现有业务配置。工作副本根目录保持用户提供的路径，逻辑项目名为 `parkops-agent`。

## 后端构建

本地启动和接口检查见 [开发说明](docs/local-development.md)，提供 `scripts/start-local.ps1`、`scripts/smoke-api.cjs` 与 `scripts/smoke-mcp.cjs`。

使用 JDK 17 运行构建，源代码编译目标为 Java 8。在仓库根目录执行（路径按本机安装位置调整）：

```powershell
./scripts/build-core.ps1 `
  -MavenHome 'C:/dev/.m2/apache-maven-3.9.16' `
  -Repository 'C:/dev/.m2/repository' `
  -Settings 'C:/dev/.m2/settings.xml' `
  -BuildTempDirectory 'D:/dev/parkops-build-tmp'
```

脚本修复当前进程缺失的 Windows 环境变量，并执行 `clean verify`。临时目录建议与仓库同盘且使用英文路径。
IDE 重新导入 [parking-core/pom.xml](parking-core/pom.xml)，启动类为 `cn.wolfcode.ParkingCoreApplication`。

新库执行 [parking-core-init.sql](parking-core/sql/parking-core-init.sql)，步骤和初始账号见 [导入说明](parking-core/sql/README.md)。已整合现阶段迁移，新库不再重复执行 V000/V000_1/V001。

应用配置位于 `parking-core/parking-admin/src/main/resources/`。配置独立开发数据库、Redis 和上传目录后，可在仓库根目录启动：

```powershell
java -jar parking-core/parking-admin/target/parking-admin.jar
```

Core 与 Agent 也可以从仓库根目录一键启动：

```powershell
./scripts/start-all.ps1
# 需要前端时：
./scripts/start-all.ps1 -WithFrontend
# MCP 模式同时启动只读 MCP Server：
./scripts/start-all.ps1 -WithMcp
```

两个模块仍以独立进程运行，脚本统一启动、端口展示和退出回收。

设置 `$env:PARKOPS_MYSQL_TEST='true'` 可额外执行隔离 MySQL 集成测试，自动创建并清理随机测试库。此测试不等于完整应用联调。已有旧业务流程应先在原版本结办或归档，再执行升级 SQL；旧库须应用 V001，新库使用上述完整初始化脚本即可。

## 前端

```powershell
cd parking-web
npm ci
npm test
npm run build:prod
npm run dev
```

前端代理目标默认 `http://localhost:8080`，Agent 代理目标为 `http://localhost:8090`。登录后可从侧边栏进入“智能工作台”；模型调用需要配置 `AI_DASHSCOPE_API_KEY`。完整验收状态见实施记录。

## 项目资料

- [总体设计方案](项目文档/01-ParkOps-Agent-总体设计方案.md)
- [实施记录与验证结果](docs/implementation-status.md)
- [资产关联、告警事件与车库权限接口](docs/03-parking-operations.md)
- [Agent P1-1 只读运营查询](docs/04-agent-readonly.md)
- [历史项目说明](README.legacy.md)
- [上游许可证](parking-core/LICENSE)

原云泊车海赛事经历与后续 Agent 开发分别记录，不将后续能力描述为赛事期间已实现。
