# Stage 20: Agent P3-2 Optional Vector RAG

Owner: Codex. Status: verified

## Delivered

- Added a `KnowledgeEmbeddingClient` abstraction and a DashScope HTTP implementation.
- Added `LEXICAL` and `VECTOR` knowledge modes, with lexical mode remaining the default.
- Added lazy in-memory vector indexing and cosine-similarity retrieval for the existing Markdown knowledge base.
- Added automatic lexical fallback when the key, network, embedding response or vector dimensions are unavailable.
- Preserved the existing knowledge evidence contract: `citation`, `matchedTerms`, source and version.

## Verification

- Agent source compilation and executable packaging passed with Maven offline mode and tests skipped.
- No external vector database or new mandatory startup dependency was introduced.
- The default `LEXICAL` mode remains available when no embedding key or network is present.
