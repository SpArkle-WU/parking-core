# Agent 阶段四：RAG 质量

Owner: Codex. Status: verified（离线与 HTTP 契约测试；真实 ES/Embedding 评测待执行）

## 目标与范围

- ES BM25 与 kNN 独立召回，按来源、版本、章节去重并 RRF 融合；加入可解释规则重排。
- 配置各路相关性阈值；成功但低相关不触发无条件词法回退，返回明确无答案状态。
- 保留本地词法开发基线和检索故障回退，不引入微服务或新的重排模型。
- 固定知识问答评测集，验证 Top-K 召回、引用正确/相关和无答案判断；区分替身、真实 ES、真实 Embedding/生成模型。
- 不修改原始兄弟仓库，不执行业务库迁移，不删除已有 ES 索引。

## 验收

检索算法与阈值单测、真实客户端 HTTP 契约测试、固定语料评测、Agent 受影响模块构建。真实 ES 可用时使用独立临时索引验证并仅清理本次测试索引；未执行的模型质量评测不冒称通过。

## 已完成实现

- `ElasticsearchKnowledgeVectorStore` 并行执行 BM25 `multi_match` 与 kNN，分别按 `min-bm25-score`、`min-vector-similarity` 过滤；BM25 对标题/章节加权，kNN 使用 `similarity` 阈值。
- `KnowledgeRetrievalPolicy` 以 `source/version/section` 去重，使用带权 RRF（默认常数 60）融合，并按标题命中、词项覆盖、设备类型和版本做确定性重排；证据正文和 citation 必须与当前语料一致。
- `KnowledgeSearchResult` 区分 `UNAVAILABLE`、单路降级和“成功但无相关答案”；ES 可用但两路均为空时不会回退到低质量本地结果。ES 不可用时才回退词法检索，并设置 `degraded=true`。
- 索引按语料指纹生成 `*-rag-v2-*` 不可变代次，检索不删除配置的共享索引；刷新语料只创建新代次。
- 工具结果新增 `noAnswer`、`retrievalMode`、`degraded` 和受控 `reason`；知识提示词禁止在无答案时用模型常识补造。
- 固定评测集位于 `packing-agent/src/main/resources/evaluation/knowledge-evaluation.json`，包含 14 个可回答问题和 6 个不可回答问题；评测计算 `Recall@K`、引用准确率、引用有效率和无答案准确率。

## 验证证据（2026-10-14）

Agent 离线 `clean verify` 通过，**52 项测试**全部通过，失败/错误/跳过均为 0。新增测试覆盖：

- `KnowledgeRetrievalPolicyTest`：阈值、版本/设备规则、RRF 去重和重排。
- `ElasticsearchKnowledgeHybridTest`：BM25/kNN 双路 HTTP 请求、单路失败降级、低相似度拒绝、无 Embedding 时 BM25、篡改正文拒绝、无删除索引。
- `LocalKnowledgeQualityTest`：固定问题集 Top-K 召回、引用完整性、无答案判断、ES 正常空结果不回退、ES 不可用回退。

本地词法基线实测结果：`Recall@1=0.9333`、`Recall@3=1.0`、`Recall@4=1.0`；三档引用有效率和无答案准确率均为 `1.0`。`Recall@3/4` 的返回窗口引用准确率为 `0.75`，表示必要证据已召回但窗口仍包含部分额外证据；这些是固定本地语料的回归指标，不是线上 SLA。

测试使用本地 HTTP、Embedding 函数替身和本地 Markdown 语料，不消耗模型 Token。没有在本轮启动真实 Elasticsearch 或调用真实 Embedding Key；真实 ES 的 `scripts/smoke-knowledge-es.cjs` 仍是后续运行验收，不把替身指标当作生产质量指标。

## 运行配置

```yaml
parkops.agent.knowledge.mode: ELASTICSEARCH
parkops.agent.knowledge.min-bm25-score: 1.0
parkops.agent.knowledge.min-vector-similarity: 0.65
parkops.agent.knowledge.min-lexical-coverage: 0.25
parkops.agent.knowledge.rrf-constant: 60
parkops.agent.knowledge.rerank-window: 16
```

环境变量分别为 `PARKOPS_KNOWLEDGE_MIN_BM25_SCORE`、`PARKOPS_KNOWLEDGE_MIN_VECTOR_SIMILARITY`、`PARKOPS_KNOWLEDGE_MIN_LEXICAL_COVERAGE`、`PARKOPS_KNOWLEDGE_RRF_CONSTANT` 和 `PARKOPS_KNOWLEDGE_RERANK_WINDOW`。阈值需要用真实语料和线上查询日志校准，不能将当前固定集得分直接当作业务 SLA。
