# Agent 阶段二：降低不必要的模型调用

Status: verified

## 目标

- 车位、设备和告警的确定性只读问题不再经过模型。
- 知识版本、章节和原文在资料唯一明确时直接返回已加载内容。
- 简单只读请求不执行 `ReviewAgent`，诊断、巡检和复合意图仍保留审核。
- 能按请求查看模型推理轮次、工具调用次数和 Fast Path 决策。

## 已实现

- `DeterministicQueryRouter` 使用严格整句白名单识别，复合、歧义和深度分析请求回退模型。
- `FastPathExecutor` 通过 `ParkingBusinessOperations` 调用受 Core 权限保护的车位、设备、告警和车库接口；知识查询通过 `LocalKnowledgeBase` 精确匹配标题/来源、版本和章节，避免向量检索与聊天模型。
- `AgentSupervisor.requiresReview` 保持单一 `OPERATION_QUERY`/`KNOWLEDGE` 不审核，设备诊断、巡检和多意图继续审核。
- `ChatModelCallCounter` 挂接 Spring AI observation，按一次 provider inference 计数，工具返回触发的下一轮也会计入；本地和 MCP 工具回调分别计数。
- 同步响应、SSE 最终事件和受保护统计查询接口均提供请求统计；取消、异常和鉴权失败有明确终态，已生成内容仍按既有会话逻辑保存。

## 验证

```text
scripts/build-agent.ps1 -Offline
Tests run: 35, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

测试包括真实 DashScope ChatModel 的同步和流式工具循环（HTTP 边界为替身）、并发隔离、Fast Path 零模型调用、知识直返、ReviewAgent 条件、请求失败及流式取消。没有执行真实模型 Key、Core、Redis 或 Elasticsearch 联调；统计数据目前保存在 Agent 进程内存，最多保留 500 条终态记录。
