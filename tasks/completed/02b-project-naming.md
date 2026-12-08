# Stage 02b: Project Naming

Status: complete, 2026-09-17.

- [x] Move backend to parking-core and frontend to parking-web.
- [x] Rename six backend directories/artifacts to parking-* and parent to parking-core.
- [x] Update reactor modules, parent coordinates and internal dependencies together.
- [x] Update build script and existing launcher artifact references.
- [x] Archive miniapp under legacy/parking-miniapp, preserve upstream license and old README.
- [x] Write current README with valid project layout and startup paths.
- [x] Offline clean verify succeeds for all seven Maven projects, seven Java tests pass.
- [x] Six frontend route tests pass from the new directory.
- [x] Inspect executable JAR for new module names and correct entry point.

The workspace root is unchanged. Java packages, database names and configuration prefixes remain compatible with existing configuration. Database integration and frontend runtime acceptance remain in their existing pending tasks.
Optional cleanup of the ignored retired generator build directory was blocked by automatic command review; that directory remains excluded from the Maven reactor.
