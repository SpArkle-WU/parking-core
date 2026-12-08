# Stage 21: Agent P3-3 Knowledge Directory Refresh

Owner: Codex. Status: implemented; runtime refresh acceptance pending

## Scope

- Keep the bundled classpath Markdown knowledge base as the default.
- Optionally load additional `.md` files from `PARKOPS_KNOWLEDGE_EXTERNAL_PATH`.
- Detect external file additions, edits, removals and size/timestamp changes on the next search.
- Invalidate the in-memory vector index whenever the source set changes.
- Keep retrieval evidence fields and lexical fallback behavior unchanged.

## Acceptance

- Agent compiles and packages offline.
- Empty or missing external directory does not prevent startup.
- External Markdown changes are reflected without restarting the Agent.
- No write tool or model-visible refresh operation is added.
