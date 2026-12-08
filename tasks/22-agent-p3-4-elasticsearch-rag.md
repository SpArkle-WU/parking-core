# Stage 22: Agent P3-4 Elasticsearch Single-Path RAG

Owner: Codex. Status: verified

## Delivered

- Added optional `ELASTICSEARCH` knowledge mode.
- Added an Elasticsearch REST vector store using the existing JDK HTTP client.
- Added automatic index mapping and bulk indexing for bundled and external Markdown snippets.
- Added kNN vector retrieval as the normal path, preserving citation and matched terms.
- Added lexical fallback when Elasticsearch, Embedding, indexing or query execution is unavailable.
- Kept the default `LEXICAL` mode and the in-memory `VECTOR` mode available.

## Environment

```powershell
$env:PARKOPS_KNOWLEDGE_MODE = 'ELASTICSEARCH'
$env:PARKOPS_ELASTICSEARCH_URL = 'http://127.0.0.1:9201'
$env:PARKOPS_ELASTICSEARCH_INDEX = 'parkops-knowledge'
$env:PARKOPS_ELASTICSEARCH_USERNAME = ''
$env:PARKOPS_ELASTICSEARCH_PASSWORD = ''
# Or use PARKOPS_ELASTICSEARCH_API_KEY for a hosted cluster.
```

The DashScope key and embedding model continue to come from `AI_DASHSCOPE_API_KEY`
and `PARKOPS_EMBEDDING_MODEL`.

## Acceptance

- Agent source compilation and packaging pass.
- ES mode does not invoke the in-memory vector index.
- A failed ES/Embedding call falls back to lexical retrieval.
- No model-visible write or index-management tool is added.

## Verification

- `scripts/build-agent.ps1 -Offline -BuildTempDirectory D:\dev\parkops-build-tmp` passed.
- Agent compiled 50 main source files; existing 12 tests passed and the executable JAR was repackaged.
- `git diff --check` passed.
- After the Windows restart, native Elasticsearch 8.18.8 started successfully with the project configuration and reported a green single-node cluster.
- `scripts/smoke-knowledge-es.cjs` passed against `http://127.0.0.1:9201`: DashScope Embedding, ES mapping, bulk indexing, kNN retrieval and citation evidence were all verified.
- Agent started in `ELASTICSEARCH` mode on port 8092 and its actuator health returned `UP`. A full authenticated Agent conversation was not repeated because Core was not started in this focused check; the protocol-level knowledge path is verified independently.
- Added `scripts/smoke-knowledge-es.cjs` for repeatable protocol-level validation after ES is available.

## Local Elasticsearch package

- Configured `elasticsearch-8.18.8/config/elasticsearch.yml` for a loopback-only single node on port 9201; port 9200 is occupied by the existing cpolar process.
- Added a 1 GB development heap file under `config/jvm.options.d/parkops.options`.
- Added `scripts/start-elasticsearch.ps1`; Docker is not required for this local setup.
- The package launcher and config were checked successfully. Runtime startup reached Elasticsearch node initialization, then was blocked by the host's existing Windows Winsock 10106 loopback error; `netsh winsock reset` followed by a Windows restart is required before live HTTP/kNN acceptance.
