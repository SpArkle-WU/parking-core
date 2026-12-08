// Read-only business smoke checks. Login/logout create normal authentication audit records.
// Usage: PARKOPS_USERNAME / PARKOPS_PASSWORD environment variables, optional PARKOPS_BASE_URL.
const assert = require('node:assert/strict')
const base = process.env.PARKOPS_BASE_URL || 'http://127.0.0.1:8080'
let token
async function call(path, method = 'GET', body, authenticated = true) {
  const response = await fetch(base + path, {
    method, headers: { 'Content-Type': 'application/json', ...(authenticated && token ? { Authorization: `Bearer ${token}` } : {}) },
    body: body === undefined ? undefined : JSON.stringify(body), signal: AbortSignal.timeout(15000)
  })
  assert.equal(response.status, 200, `${path}: HTTP ${response.status}`)
  return response.json()
}
async function main() {
  assert.ok(process.env.PARKOPS_USERNAME && process.env.PARKOPS_PASSWORD, 'Set PARKOPS_USERNAME and PARKOPS_PASSWORD')
  const denied = await call('/business/parkingGarage/list', 'GET', undefined, false)
  assert.equal(denied.code, 401, 'Anonymous business request must be denied')
  console.log('PASS anonymous access denied')
  const login = await call('/login', 'POST', { username: process.env.PARKOPS_USERNAME, password: process.env.PARKOPS_PASSWORD }, false)
  assert.equal(login.code, 200, `Login failed: ${login.msg}`)
  assert.ok(login.token)
  token = login.token
  try {
    for (const path of ['/getInfo', '/getRouters', '/business/parkingGarage/list', '/business/parkingArea/list', '/business/parkingSpot/list', '/business/device/list', '/business/sensor/list', '/business/billingRule/list', '/business/parkingOrder/list', '/business/parkingRecord/list', '/business/inspectionOrder/list', '/business/alarmEvent', '/business/bpmnInfo/list']) {
      const result = await call(path)
      assert.equal(result.code, 200, `${path}: ${result.msg}`)
      if (path.endsWith('/list') || path === '/business/alarmEvent') assert.ok(Array.isArray(result.rows), `${path}: missing rows`)
      console.log(`PASS ${path}`)
    }
    const ticket = await call('/business/socketTicket', 'POST')
    assert.equal(ticket.code, 200)
    assert.ok(ticket.data, 'Missing socket ticket')
    console.log('PASS authenticated WebSocket ticket')
  } finally {
    const logout = await call('/logout', 'POST')
    assert.equal(logout.code, 200)
    const deniedAfterLogout = await call('/getInfo')
    assert.equal(deniedAfterLogout.code, 401, 'Logged-out token remains usable')
    console.log('PASS logout invalidates token')
  }
}
main().catch(error => { console.error(error.message); process.exitCode = 1 })
