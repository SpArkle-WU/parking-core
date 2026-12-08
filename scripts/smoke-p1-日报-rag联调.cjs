// P1 interface and failure-path smoke checks. The script never contains credentials.
const assert = require('node:assert/strict')

const coreBase = (process.env.PARKOPS_CORE_BASE_URL || 'http://127.0.0.1:8080').replace(/\/$/, '')
const agentBase = (process.env.PARKOPS_AGENT_URL || 'http://127.0.0.1:8090').replace(/\/$/, '')
const username = process.env.PARKOPS_USERNAME
const password = process.env.PARKOPS_PASSWORD
const garageId = Number(process.env.PARKOPS_GARAGE_ID || 1)
const date = process.env.PARKOPS_REPORT_DATE || new Date().toISOString().slice(0, 10)
const runLlm = process.env.PARKOPS_RUN_LLM === 'true'

async function request(url, options = {}) {
  const response = await fetch(url, { ...options, signal: AbortSignal.timeout(60000) })
  let body = null
  try { body = await response.json() } catch (ignored) {}
  return { response, body }
}

async function expectUnauthorized(url, options = {}) {
  const { response } = await request(url, options)
  assert.ok([401, 403].includes(response.status), `${url}: expected 401/403, got ${response.status}`)
}

async function login() {
  assert.ok(username && password, 'Set PARKOPS_USERNAME and PARKOPS_PASSWORD for authenticated P1 smoke checks')
  const { response, body } = await request(`${coreBase}/login`, {
    method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password })
  })
  assert.equal(response.status, 200, `login HTTP ${response.status}`)
  assert.equal(body.code, 200, `login failed: ${body.msg}`)
  assert.ok(body.token, 'login did not return token')
  return `Bearer ${body.token}`
}

async function main() {
  await expectUnauthorized(`${coreBase}/business/operations/daily-summary?garageId=${garageId}&date=${date}`)
  await expectUnauthorized(`${coreBase}/business/operations/daily-report/list?pageNum=1&pageSize=10`)
  await expectUnauthorized(`${agentBase}/api/agent/report/daily`, {
    method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ garageId, date })
  })
  console.log('PASS unauthenticated access is rejected')

  const authorization = await login()
  try {
    const headers = { Authorization: authorization }
    const summary = await request(`${coreBase}/business/operations/daily-summary?garageId=${garageId}&date=${date}`, { headers })
    assert.equal(summary.response.status, 200, `daily summary HTTP ${summary.response.status}`)
    assert.equal(summary.body.code, 200, `daily summary failed: ${summary.body.msg}`)
    console.log('PASS daily summary')

    const history = await request(`${coreBase}/business/operations/daily-report/list?pageNum=1&pageSize=10&garageId=${garageId}`, { headers })
    assert.equal(history.response.status, 200, `daily report history HTTP ${history.response.status}`)
    assert.equal(history.body.code, 200, `daily report history failed: ${history.body.msg}`)
    assert.ok(Array.isArray(history.body.rows), 'daily report history rows must be an array')
    console.log(`PASS daily report history rows=${history.body.rows.length}`)

    const invalid = await request(`${coreBase}/business/operations/daily-summary?garageId=-1&date=bad`, { headers })
    assert.notEqual(invalid.body && invalid.body.code, 200, 'invalid daily summary input was accepted')
    console.log('PASS invalid daily summary input is rejected')

    const missingAlarm = await request(`${coreBase}/business/alarmEvent/922337203685477000`, { headers })
    assert.notEqual(missingAlarm.body && missingAlarm.body.code, 200, 'missing alarm was accepted')
    console.log('PASS missing alarm returns a business error')

    const invalidDraft = await request(`${agentBase}/api/agent/inspection/confirm`, {
      method: 'POST', headers: { ...headers, 'Content-Type': 'application/json' },
      body: JSON.stringify({ confirmationToken: 'invalid-smoke-token' })
    })
    assert.notEqual(invalidDraft.response.status, 200, 'invalid inspection confirmation was accepted')
    console.log('PASS invalid inspection confirmation is rejected')

    if (runLlm) {
      const report = await request(`${agentBase}/api/agent/report/daily`, {
        method: 'POST', headers: { ...headers, 'Content-Type': 'application/json' },
        body: JSON.stringify({ garageId, date, focus: '设备风险' })
      })
      assert.equal(report.response.status, 200, `daily report HTTP ${report.response.status}`)
      assert.ok(report.body.report && report.body.report.trim(), 'daily report content is empty')
      assert.ok(report.body.reportId, 'daily report did not persist reportId')
      console.log(`PASS daily report persisted id=${report.body.reportId}`)
    } else {
      console.log('SKIP LLM daily report; set PARKOPS_RUN_LLM=true to execute model call')
    }
  } finally {
    await request(`${coreBase}/logout`, { method: 'POST', headers }).catch(() => {})
  }
}

main().catch(error => {
  console.error(error.message)
  process.exitCode = 1
})
