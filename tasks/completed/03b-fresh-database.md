# Stage 03b: Fresh Parking Database

- [x] Consolidate current schema and required system seeds into parking-core/sql/parking-core-init.sql.
- [x] Remove five obsolete initialization scripts from the editable copy.
- [x] Exclude retired business tables, generator tables, personal records and workflow history.
- [x] Seed available UI routes and all 41 current controller permission strings.
- [x] Verify complete import into a disposable MySQL schema and all 12 business entity field mappings.
- [x] Start Activiti with schema creation disabled and deploy the current inspection BPMN in the disposable database.
- [x] Document development credentials, connection settings and one-time initialization semantics.

67 tables; no writes to the original business database or the requested parking-core database. Application configuration is unchanged.
