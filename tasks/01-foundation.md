# Stage 01: Foundation and Generator Retirement

Status: implementation and backend clean build complete; frontend/runtime acceptance pending.

- [x] Inspect module dependencies and record Java/Maven/Node baseline.
- [x] Rename product branding and backend entry points to ParkOps.
- [x] Remove generator module, Maven references, frontend API/pages and static edit route.
- [x] Filter historical generator routes without removing sibling parking routes.
- [x] Provide a repeatable menu-disable SQL migration; do not execute against an unknown database.
- [x] Run route regression tests, POM parsing and diff whitespace checks.
- [x] Complete clean backend build after restoring missing dependencies / Maven connectivity.
- [x] Complete frontend production build.
- [ ] Inspect login page in browser.
- [ ] Validate SQL migration and parking/inspection smoke flows against an isolated development database.

Do not move this task to `tasks/completed/` until the remaining acceptance checks are satisfied.
