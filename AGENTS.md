# ParkOps Agent

## Workspace

This repository is the editable parking-project copy. The original sibling repository must not be modified.
The copy has moved to `D:/JavaProjects/parking-core`; the nested `parking-core/` directory is the Maven backend.
The approved architecture is in `项目文档/01-ParkOps-Agent-总体设计方案.md`.
Implementation evidence and limitations are in `docs/implementation-status.md`.
Current runtime continuation and acceptance evidence: `tasks/03-parking-operations.md`; local startup instructions: `docs/local-development.md`.

## Current Structure

- `parking-core/`: Java 8 source / Spring Boot 2 parking backend, Maven reactor with parking-* modules.
- `parking-web/`: Vue 2 management UI.
- `packing-agent/`: independent Java 17 / Spring Boot 3 / Spring AI service; never depend on parking-core Java modules.
- `legacy/parking-miniapp/`: original miniapp, excluded from current delivery.
- `database/migrations/`: explicit, reviewed business database upgrades; do not assume execution.
- `tasks/`: staged implementation and acceptance criteria.
- `scripts/`: reproducible local build entry points.

## Progress

| Stage | Status |
| --- | --- |
| 01 Foundation, branding, generator retirement | Backend and frontend builds passed; runtime checks pending |
| 02 Legacy business pruning | Backend build and 7 Java tests passed; database integration checks pending |
| 02b Physical directory and Maven coordinate naming | Complete; offline clean verify and frontend route tests passed |
| 03 Asset binding, alarm events, garage access | Backend implemented; 31 tests passed including 4 isolated MySQL tests; deployment and full runtime acceptance pending |
| 03b Fresh database SQL | Complete; 67-table import, business field mappings and Activiti deployment verified in disposable MySQL schemas |
| 04 Agent service, tools, RAG, confirmed inspection workflow | P1-1 read-only service implemented; model evaluation, RAG and confirmed writes pending |

The user has imported the full initialization SQL into the new `parking-core` database. Runtime startup and basic HTTP checks passed on 2026-09-19; see the current task for remaining acceptance. Do not reapply V001 to this initialized database.

Keep legacy configuration prefixes and Java package names until their consumers are migrated together.
Preserve upstream attribution and existing user edits. Distinguish planned capabilities from implemented ones.

## Build Environment

Use `scripts/build-core.ps1` with explicit MavenHome, Repository, Settings and an ASCII BuildTempDirectory on the repository drive (see `docs/implementation-status.md`). The script repairs missing Windows process variables; the earlier DNS failure was caused by the shell environment. Full `clean verify` passed on 2026-09-17 with 31 tests, no failures, with PARKOPS_MYSQL_TEST=true. V001 has only been applied to disposable test schemas; upgrade an isolated business database before starting this backend.
