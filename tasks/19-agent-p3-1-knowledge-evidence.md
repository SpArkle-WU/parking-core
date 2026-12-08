# Stage 19: Agent P3-1 Knowledge Evidence Contract

Owner: Codex. Status: verified

## Delivered

- Added stable knowledge citations containing title, section, version and source file.
- Added matched query terms to each retrieval result so downstream Agents can distinguish evidence from inference.
- Added bounded Chinese operations synonyms and heading-weighted deterministic ranking.
- Updated knowledge, diagnosis, inspection and review prompts to require the citation field.
- Kept the local Markdown implementation and MCP tool name unchanged; no external vector dependency was introduced.

## Verification

- Agent source compilation passed with Maven offline mode.
- Existing frontend behavior remains unchanged; the MCP `searchKnowledge` result is backward-compatible JSON with additional fields.
- `git diff --check`: passed.
