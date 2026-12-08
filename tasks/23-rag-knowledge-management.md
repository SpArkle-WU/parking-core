# Stage 23: RAG 知识库文档管理

Owner: Codex. Status: verified

## Delivered

- Added Markdown document metadata and lifecycle management in `parking-business`.
- Added upload, review, publish, offline and delete APIs under `/business/knowledge`.
- Added storage isolation under `vehiclecove.profile/knowledge`; only `published` is exposed to Agent through `PARKOPS_KNOWLEDGE_EXTERNAL_PATH`.
- Added the Vue management page and API client for document upload and lifecycle actions.
- Added `database/migrations/RAG知识库文档管理.sql`, including the document table and administrator menu permissions.

## Lifecycle

`PENDING_REVIEW -> DRAFT -> PUBLISHED -> OFFLINE`; rejected documents are marked `FAILED` and remain out of the Agent published directory.

## Verification

- `scripts/build-core.ps1` with `C:\dev\.m2\repository`: passed, all 7 modules built, 31 tests passed and 4 existing database tests skipped by configuration.
- `node --test tests`: passed, 9 frontend route/SSE tests.
- `git diff --check`: passed for the implementation files.
- `npm test` was not usable because the host `npm.cmd` process failed to start with a Windows module error; direct Node execution passed the existing tests.

## Remaining acceptance

- Execute the Chinese migration once in the initialized `parking-core` database.
- Set `PARKOPS_KNOWLEDGE_EXTERNAL_PATH` to `<vehiclecove.profile>/knowledge/published` in the Agent process.
- Perform authenticated upload -> review -> publish -> Agent retrieval -> offline smoke testing.
