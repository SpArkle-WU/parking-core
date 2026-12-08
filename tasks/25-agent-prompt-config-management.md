# P1 Agent Prompt 与配置管理

状态：verified

## 目标

- Core 持久化 Prompt 版本与 Agent 运行参数。
- 若依后台管理 Prompt 草稿、启用版本和 Agent 启停/模型参数。
- Agent 定时读取启用配置；Core 不可用或没有启用 Prompt 时回退 classpath 默认值。

## 验收条件

- 同一 Agent 同时最多一个启用 Prompt。
- Prompt 编辑、启用和停用受后台权限控制。
- Agent 启停、模型、Temperature、最大 Token 和工具模式可应用于请求。
- 中文迁移脚本包含表结构、初始数据、菜单和管理员权限。
- Core、Agent、前端受影响构建通过。

## 验证证据

- Agent Maven test：12 项通过，失败 0，错误 0。
- Core Maven package：parking-core、parking-common、parking-system、parking-business 全部成功。
- 前端：9 项 Node 测试通过，生产构建成功。
- `git diff --check`：通过。

## 限制

- API Key 继续只从环境变量读取，不进入数据库。
- 配置快照接口默认只允许回环地址；容器或跨主机部署时 Core 与 Agent 必须配置相同的 `PARKOPS_AGENT_CONFIG_TOKEN`。
- 运行配置缓存每 60 秒刷新；调用超时仍由 Agent 服务全局网络超时控制。
