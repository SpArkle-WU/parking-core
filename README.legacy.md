> 历史存档：保留原云泊车海说明及既有修改。目录、功能及启动命令以当前 [README.md](README.md) 为准。

<div align="center">

# 泊巡智助 · 智慧停车运营与巡检 Agent 平台

**ParkOps Agent | Parking Operations and Inspection**

> 当前处于分阶段改造中，Agent 能力尚未交付。总体方案见 [设计文档](项目文档/01-ParkOps-Agent-总体设计方案.md)，实施状态与验证限制见 [阶段记录](docs/implementation-status.md)。以下赛事经历及原系统介绍属于云泊车海历史背景，不代表新增 Agent 功能已在赛事期间实现。

### 🏆 第十八届（2025）全国计算机设计大赛 · 物联网应用 · 城市管理赛道 · 国家级三等奖

### 项目简介:

云泊车海 是一套基于 Spring Boot + Activiti7 + WebSocket 开发的全栈智慧停车场管理平台,面向停车场运营场景，融合了物联网传感器数据采集、车位实时状态推送、停车计费引擎、工作流审批 等核心能力。系统采用 Spring Boot 微内核 + 多模块架构，后端基于RuoYi框架,前端基于 Vue 2 + Element UI 构建管理控制台，并提供原生微信小程序端实时看板。该系统荣获第十八届(2025)全国计算机设计大赛物联网-城市管理赛道 国家级三等奖.

</div>

<p align="center">
  <img alt="Java" src="https://img.shields.io/badge/Java-1.8-orange?logo=openjdk">
  <img alt="Spring Boot" src="https://img.shields.io/badge/Spring%20Boot-2.5.15-green?logo=springboot">
  <img alt="Vue" src="https://img.shields.io/badge/Vue-2.6-brightgreen?logo=vuedotjs">
  <img alt="MyBatis-Plus" src="https://img.shields.io/badge/MyBatis--Plus-3.4.3-blue?logo=mybatis">
  <img alt="Activiti" src="https://img.shields.io/badge/Activiti-7.0.0-red?logo=activiti">
  <img alt="Redis" src="https://img.shields.io/badge/Redis-6.0+-red?logo=redis">
  <img alt="License" src="https://img.shields.io/badge/License-MIT-blue?logo=opensourceinitiative">
</p>

> **仓库导航：** 源码与运行说明见本文件；完整业务与技术文档见 [`项目文档/`](项目文档) 与 [`vehicle-cove/docs/`](vehicle-cove/docs)。

---

### 目录

- [项目简介](#项目简介)
- [系统架构](#系统架构)
- [功能总览](#功能总览)
- [技术栈](#技术栈)
- [项目结构](#项目结构)
- [核心亮点](#核心亮点)
- [快速开始](#快速开始)
- [界面预览](#界面预览)
- [项目文档](#项目文档)
- [常见问题](#常见问题)
- [开源协议](#开源协议)

### 核心能力

| 能力域 | 说明 |
|--------|------|
| 物联网感知 | 传感器数据上报、在线状态监控、异常告警推送 |
| 实时推送 | WebSocket 全双工通信，车位状态秒级刷新 |
| 智能计费 | 跨天分段计费、昼夜差异化费率、缓存旁路一致性 |
| 工作流审批 | Activiti7 BPMN 流程引擎，套餐审核多级流转 |
| 权限管控 | Spring Security + JWT，RBAC 双重鉴权 |
| 多端覆盖 | Web 管理端 + 微信小程序看板 |

---

### 系统架构

```
                    ┌─────────────────────────────────────────┐
                    │              客户端层                    │
                    │   Vue 管理端   ·   微信小程序   ·   硬件   │
                    └──────────────┬──────────────────────────┘
                                   │  HTTP / WebSocket
                    ┌──────────────▼──────────────────────────┐
                    │           Spring Boot 2.5.15            │
                    │  ┌──────────────────────────────────┐   │
                    │  │        vehicle-cove-admin        │   │
                    │  │      (启动入口 / Controller)      │   │
                    │  └──────────────┬───────────────────┘   │
                    │  ┌──────────────▼───────────────────┐   │
                    │  │    vehicle-cove-framework        │   │
                    │  │  Security · Redis · MyBatis · AOP│   │
                    │  └──────────────┬───────────────────┘   │
                    │  ┌──────────────▼───────────────────┐   │
                    │  │    vehicle-cove-business         │   │
                    │  │  停车场 · 订单 · 传感器 · 计费       │  │
                    │  │  · Activiti7 · WebSocket Server  │   │
                    │  └──────────────┬───────────────────┘   │
                    └─────────────────┼───────────────────────┘
                                      │
                    ┌─────────────────▼───────────────────────┐
                    │              数据存储层                   │
                    │   MySQL 8.0   ·   Redis 6.0+   ·  Druid │
                    └─────────────────────────────────────────┘
```

---

### 功能总览

### 停车场运营

- **区域 / 车库 / 车位三级管理** — 树形结构组织停车场空间模型
- **车位状态实时看板** — 空闲 / 占用 / 维修三态可视，WebSocket 秒级推送
- **停车订单全生命周期** — 入场 → 停放 → 结算 → 离场，全程可追溯
- **智能计费引擎** — 支持跨天分段、昼夜差异化费率、会员折扣等复杂场景

### 物联网感知

- **传感器管理** — 设备注册、在线状态缓存（Redis TTL 5 分钟）
- **数据上报接口** — `HardwareApiController` 接收传感器心跳与感知数据
- **异常告警推送** — WebSocket 实时下发告警消息至管理端与小程序

### 工作流审批

- **套餐审核流程** — 店长初审 → 财务复审，Activiti7 BPMN 引擎驱动
- **流程可视化** — BPMN 流程图上传、部署、在线预览
- **审批节点管理** — 流程实例查询、任务签收、历史追溯

### 系统管理

- **用户 / 角色 / 菜单 / 部门** — RBAC 权限模型，按钮级细粒度控制
- **操作日志** — AOP 自动记录，操作审计可追溯
- **定时任务** — Quartz 调度引擎，Cron 表达式配置
- **代码生成器** — Velocity 模板引擎，一键生成 CRUD 全栈代码

---

### 技术栈

### 后端

| 分类 | 技术 | 版本 |
|------|------|------|
| 核心框架 | Spring Boot | 2.5.15 |
| 安全认证 | Spring Security + JWT | 5.7.14 |
| ORM 增强 | MyBatis-Plus | 3.4.3.4 |
| 工作流引擎 | Activiti | 7.0.0.SR1 |
| 实时通信 | WebSocket (JSR-356) | — |
| 缓存 | Redis (spring-boot-starter-data-redis) | 6.0+ |
| 定时任务 | Quartz | — |
| 数据库连接池 | Druid | 1.2.28 |
| 分页 | PageHelper | 1.4.7 |
| JSON | Fastjson2 | 2.0.62 |
| 接口文档 | Swagger / Springfox | 3.0.0 |
| 代码生成 | Velocity | 2.3 |
| 数据库 | MySQL | 8.0（兼容 5.7+） |
| 构建 | Maven 多模块 | — |

### 前端

| 分类 | 技术 | 版本 |
|------|------|------|
| 框架 | Vue | 2.6.12 |
| UI 库 | Element UI | 2.15.14 |
| 路由 | Vue Router | 3.4.9 |
| 状态管理 | Vuex | 3.6.0 |
| HTTP | Axios | 0.30.3 |
| 图表 | ECharts | 5.4.0 |
| 加密 | JSEncrypt | 3.0.0-rc.1 |
| 富文本 | Quill | 2.0.2 |
| 小程序 | 原生微信小程序 | — |

---

### 项目结构

> ⚠️ 注意：仓库根目录下先有一层 `vehicle-cove/` 容器目录，Maven 父工程与全部源码模块都在这一层内，请勿直接在仓库根目录执行 `mvn`。

```
vehicle-cove/                          # ① 仓库根目录
├── README.md                          # 本文件
├── 项目文档/                           # 业务与技术文档（中文整理版）
│   ├── 云泊车海技术文档.md
│   ├── 云泊车海项目介绍.html
│   └── 云泊车海面试点.html
└── vehicle-cove/                      # ② 真正的工程根目录（Maven 父工程在此）
    ├── vehicle-cove-admin/            # 启动入口 · Controller 层 · 配置文件
    ├── vehicle-cove-framework/        # 框架核心 · Security · Redis · MyBatis · AOP
    ├── vehicle-cove-business/         # 业务核心 · 停车场 · 订单 · 传感器 · 计费 · 工作流
    ├── vehicle-cove-system/           # 系统管理 · 用户 · 角色 · 菜单 · 部门 · 日志
    ├── vehicle-cove-quartz/           # 定时任务 · Quartz 调度
    ├── vehicle-cove-generator/        # 代码生成 · Velocity 模板
    ├── vehicle-cove-common/           # 通用工具 · 常量 · 注解 · 异常 · Redis 封装
    ├── vehicle-cove-ui/               # 前端管理端 · Vue 2 + Element UI
    ├── vehicle-cove-miniapp/          # 微信小程序 · 实时看板
    ├── bpmn/                          # BPMN 流程定义文件
    ├── sql/                           # 数据库初始化脚本
    ├── docs/                          # 工程内文档（含若依环境手册）
    ├── bin/                           # 运行脚本辅助目录
    ├── pom.xml                        # Maven 父工程
    ├── ry.sh / ry.bat                 # 服务启停脚本（Linux / Windows）
    └── LICENSE                        # MIT 开源协议
```

---

### 核心亮点

### 1. 物联网数据接入与实时推送

```
传感器 ──HTTP上报──▶ HardwareApiController ──▶ BusSensorDataService
                                                        │
                                    ┌───────────────────┤
                                    ▼                   ▼
                            Redis 缓存更新        WebSocket 推送
                          (TTL 5min)           ParkingWebSocketServer
                                                        │
                                    ┌───────────────────┤
                                    ▼                   ▼
                              Vue 管理端            微信小程序
```

- `HardwareApiController` 提供轻量级硬件上报接口
- `ParkingWebSocketServer` 基于 `ConcurrentHashMap` 管理 Session 连接池
- 传感器在线状态通过 Redis 缓存，TTL 5 分钟自动过期
- 告警消息实时推送至所有已连接客户端

### 2. 停车计费引擎

- **跨天分段计费**：`ParkingFeeUtil` 按天拆分计费区间，`splitByDay` 算法处理跨天
- **昼夜差异化费率**：白天 / 夜间不同单价，无缝切换
- **缓存旁路模式**：结算阶段绕过缓存直接读库，保证计费数据一致性
- **事务一致性**：订单状态变更与计费记录写入在同一事务内完成

### 3. Spring Security + JWT 双重鉴权

- `JwtAuthenticationTokenFilter` 拦截请求，校验并刷新 Token
- RBAC 权限模型：角色 → 菜单 → 按钮三级控制
- Token 滑动续期机制，避免频繁登录

### 4. Activiti7 工作流引擎

- BPMN 2.0 流程定义，3 个核心流程文件部署于 `vehicle-cove/bpmn/` 目录
- 套餐审核多级流转：店长初审 → 财务复审
- 流程图在线可视化预览

---

### 快速开始

### 环境要求

| 环境 | 版本要求 |
|------|----------|
| JDK | 1.8+ |
| Maven | 3.6+ |
| MySQL | 8.0（兼容 5.7+）|
| Redis | 6.0+ |
| Node.js | 14+（前端构建） |

### 后端启动

1. **克隆项目**

   ```bash
   # GitHub 主仓库
   git clone https://github.com/SpArkle-WU/vehicle-cove.git
   cd vehicle-cove/vehicle-cove        # 进入 Maven 父工程所在目录
   ```

   > Gitee 镜像（如访问 GitHub 较慢可用）：`https://gitee.com/zhihong-wu/vehicle-cove.git`

2. **创建数据库并执行脚本**

   创建数据库 `vehicle-cove-java73`，按顺序执行以下 SQL：

   ```bash
   sql/ry_20260417.sql                    # 基础表结构
   sql/quartz.sql                         # Quartz 定时任务表
   sql/vehicle-cove-java73.sql            # 业务表结构
   sql/vehicle-cove-java73_append.sql     # 业务补充数据
   sql/fix_menu_paths_migration.sql       # 菜单路径修复
   ```

3. **配置数据源**

   修改 `vehicle-cove-admin/src/main/resources/application-druid.yml`，配置 MySQL 和 Redis 连接信息：

   ```yaml
   spring:
     datasource:
       druid:
         master:
           url: jdbc:mysql://localhost:3306/vehicle-cove-java73?...
           username: root
           password: your_password
     redis:
       host: localhost
       port: 6379
   ```

4. **打包运行**

   ```bash
   mvn clean package -DskipTests
   java -jar vehicle-cove-admin/target/vehicle-cove-admin.jar
   ```

   > 服务端口以 `vehicle-cove-admin/src/main/resources/` 下的配置为准，启动日志中会打印访问地址。

### 前端启动

```bash
cd vehicle-cove-ui
npm install
npm run dev
```

访问 `http://localhost:80` 进入管理系统（开发服务器端口以 `vehicle-cove-ui/vue.config.js` 中的 `devServer` 配置为准）。

### 小程序启动

使用微信开发者工具打开 `vehicle-cove-miniapp/` 目录，修改 `utils/config.js` 中的后端地址即可。

### 默认账号

| 账号 | 密码 |
|------|------|
| admin | admin123 |

> ⚠️ 这是框架自带的初始化账号，正式部署前请务必修改密码，并同步检查 `application.yml` 中的 JWT 密钥等敏感配置。

---

### 界面预览

<!-- TODO: 建议补充界面截图到 vehicle-cove/docs/images/，并在本表格中插入图片引用 -->

> 系统包含以下核心界面，可通过 Web 管理端体验完整功能：

| 模块 | 说明 |
|------|------|
| 首页看板 | 车位统计、订单概览、传感器状态一览 |
| 停车场管理 | 区域 → 车库 → 车位三级管理，实时状态看板 |
| 订单管理 | 停车订单全生命周期，结算明细 |
| 传感器管理 | 设备列表、在线状态、数据曲线 |
| 工作流审批 | 套餐审核流程，BPMN 流程图预览 |
| 系统管理 | 用户、角色、菜单、部门、日志 |

---

### 项目文档

**业务与技术文档（仓库根目录）**

| 文档 | 说明 |
|------|------|
| [`项目文档/云泊车海技术文档.md`](项目文档/云泊车海技术文档.md) | 系统设计、模块划分与技术选型 |
| [`项目文档/云泊车海项目介绍.html`](项目文档/云泊车海项目介绍.html) | 项目介绍与核心亮点 |
| [`项目文档/云泊车海面试点.html`](项目文档/云泊车海面试点.html) | 项目可延伸的面试问答 |

**工程内文档（`vehicle-cove/docs/`）**

| 文档 | 说明 |
|------|------|
| [`vehicle-cove/docs/淘车湾平台.md`](vehicle-cove/docs/淘车湾平台.md) | 业务需求与设计文档 |
| [`vehicle-cove/docs/项目介绍.html`](vehicle-cove/docs/项目介绍.html) | 工程版项目介绍 |
| [`vehicle-cove/docs/项目面试点.html`](vehicle-cove/docs/项目面试点.html) | 工程版面试要点 |
| [`vehicle-cove/docs/若依环境使用手册.docx`](vehicle-cove/docs/若依环境使用手册.docx) | 若依框架环境搭建与使用手册 |

---

### 常见问题

**Q：为什么 `mvn` 命令在仓库根目录执行会失败？**
A：仓库根目录不是 Maven 工程根，需要先 `cd vehicle-cove/vehicle-cove`，父 `pom.xml` 在这一层。

**Q：SQL 脚本必须按顺序执行吗？**
A：建议严格按 README 第 2 步的顺序执行：先基础表结构，再 Quartz 表，然后业务表与补充数据，最后执行菜单路径修复脚本，避免菜单权限异常。

**Q：一定要装 Redis 吗？**
A：需要。登录态的 Token 缓存、传感器在线状态、计费相关的缓存旁路都依赖 Redis，Redis 未启动时相关功能会报错。

**Q：默认账号密码在哪里改？**
A：登录系统后在「系统管理 → 用户管理」中修改；同时建议同步修改配置文件中 JWT 密钥等敏感项。

**Q：前端 `npm install` 很慢怎么办？**
A：可切换国内镜像：`npm config set registry https://registry.npmmirror.com`。

**Q：小程序连不上后端？**
A：检查 `vehicle-cove-miniapp/utils/config.js` 中的后端地址是否为局域网可访问的 IP（不能用 `localhost`），并确认开发者工具已关闭域名校验。

---

### 开源协议

本项目基于 [MIT License](vehicle-cove/LICENSE) 开源，欢迎学习交流。

---

<div align="center">

**如果这个项目对你有帮助，欢迎 Star 支持一下**

</div>
