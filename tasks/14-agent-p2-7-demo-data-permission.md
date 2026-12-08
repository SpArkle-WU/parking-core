# Stage 14: Agent P2-7 Demo Data Permission Chain

Owner: Codex. Status: verified

## Scope

- Use the already imported development fixture data; do not import a second SQL fixture.
- Verify the authenticated MCP path for garages, parking spots, devices, sensors, sensor samples and active alarms.
- Keep anonymous business calls denied and keep the Core service responsible for garage scope authorization.

## Delivered

- Extended `scripts/smoke-mcp.cjs` to use the real garage ID returned by `listGarages` and verify all five scoped read tools.
- The script now requires non-empty fixture rows and derives the sensor ID from `listSensors` before querying samples.
- Future SQL fixture files must use Chinese names that describe the data, for example `智能体演示车库设备传感器告警数据.sql`. No new SQL file is added in this stage because the user has already imported the existing fixture.
- Fixed `BusSensorDataServiceImpl.selectDataList` so it relies on the controller's pagination instead of appending a second `LIMIT` clause.

## Verification

- `node --check scripts/smoke-mcp.cjs`: passed.
- `scripts/build-core.ps1 -BuildTempDirectory D:\dev\parkops-build-tmp -Offline`: passed; 7 modules, 31 tests passed, 0 failures, 0 errors, 4 integration tests skipped by configuration.
- Same-session runtime verification passed with no service errors: MCP discovered 7 tools, anonymous business access was denied, and authenticated calls returned 2 garages, 3 parking spots, 2 devices, 2 sensors, 1 sensor sample and 1 active alarm.
- The first runtime attempt exposed and the second attempt confirmed the fix for the duplicate `LIMIT` in the sensor sample query.

## Reproduction

Run from the repository root with the imported data and valid credentials:

```powershell
$env:PARKOPS_USERNAME = 'admin'
$env:PARKOPS_PASSWORD = '<password>'
node scripts/smoke-mcp.cjs
```

Expected output includes passes for `listGarages`, `listParkingSpots`, `listDevices`, `listSensors`, `listSensorData` and `listActiveAlarms`, plus anonymous denial.
