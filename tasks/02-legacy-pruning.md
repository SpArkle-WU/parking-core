# Stage 02: Legacy Business Pruning

Status: source changes, frontend tests and seven Java unit tests complete; runtime acceptance pending.

- [x] Inspect shared workflow and customer dependencies.
- [x] Remove trial drive, customer sales management, leave, car packages, appointments and service settlements across backend/frontend.
- [x] Remove obsolete Mapper XML and BPMN sources; preserve inspection DTOs and history models.
- [x] Decouple shared workflow management from car-package tables.
- [x] Reject removing deployments with running instances or history; use non-cascading deletion.
- [x] Restrict workflow management to inspection type 3; support historical menus without requiring a database reset.
- [x] Supply non-destructive menu/dictionary migration, not executed.
- [x] Run frontend route regression suite and source reference checks.
- [x] Compile and execute seven workflow service unit tests after Maven dependency resolution is restored.
- [ ] Run isolated database migration and inspection integration checks.
- [x] Rename physical module directories and Maven coordinates after clean build acceptance (see completed/02b-project-naming.md).

Existing legacy workflow instances must be settled or archived through the original version before upgrading a populated database. This code change does not cancel or delete those instances.
The original miniapp is archived under legacy/parking-miniapp and excluded from current delivery.
