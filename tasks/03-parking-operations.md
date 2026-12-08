# Stage 03: Asset Binding, Alarm Events and Garage Access

Status: implementation and automated verification complete; deployment and application acceptance pending.

## 2026-09-19 runtime continuation

Owner: Codex. Status: implementing. Current root: D:/JavaProjects/parking-core.

- Confirmed the user has imported the 67-table parking-core database and changed the master datasource; all business tables checked are empty.
- Added nullCatalogMeansCurrent=true without replacing the user's other connection settings.
- Started the existing packaged backend against current source configuration, with Activiti schema updates disabled; startup succeeded.
- Live HTTP checks passed for login, routes, 11 business lists, socket ticket issuance, anonymous denial and logout token invalidation.
- Added scripts/start-local.ps1 and scripts/smoke-api.cjs; syntax checks passed. Instructions: docs/local-development.md.
- Frontend development compilation succeeded; HTML returned HTTP 200. All 16 API checks passed both directly and through /dev-api at http://127.0.0.1:5173.
- Startup and basic connectivity are verified. Browser interactions and seeded mutation flows remain unverified; overall stage remains implementing.

- [x] Add explicit V001 migration for asset references, garage grants and alarm events.
- [x] Validate garage and area consistency, binding changes and referenced-asset deletion.
- [x] Persist ACTIVE, RECOVERED and CLOSED events with row locking and a unique active-event constraint.
- [x] Restrict current business CRUD, cached queries and inspection access to granted garages.
- [x] Authenticate WebSocket receivers with one-time tickets and recheck grants for each push.
- [x] Preserve sensor fault status during contact updates and expire stale online status.
- [x] Pass clean verify: 31 tests, including 4 disposable MySQL integration tests.
- [x] Pass frontend production build; bundle size warnings remain.
- [ ] Apply migrations to a separate populated development database and verify application startup.
- [ ] Verify login, binding, alarm handling, grant revocation and inspection in the browser with hardware simulation.

API contracts and validation boundaries: docs/03-parking-operations.md.
The original business database was not upgraded. Alarm-to-work-order linkage and Agent implementation belong to the next phase.
