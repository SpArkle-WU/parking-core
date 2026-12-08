// Authenticated MCP smoke checks. Requires PARKOPS_USERNAME and PARKOPS_PASSWORD.
const assert = require('node:assert/strict')

const coreBase = process.env.PARKOPS_CORE_BASE_URL || 'http://127.0.0.1:8080'
const mcpBase = process.env.PARKOPS_MCP_URL || 'http://127.0.0.1:8091'
const username = process.env.PARKOPS_USERNAME
const password = process.env.PARKOPS_PASSWORD

if (!username || !password) throw new Error('Set PARKOPS_USERNAME and PARKOPS_PASSWORD')

async function jsonRequest(url, options = {}) {
  const response = await fetch(url, { ...options, signal: AbortSignal.timeout(15000) })
  const body = await response.json()
  assert.equal(response.status, 200, `${url}: HTTP ${response.status}`)
  return body
}

async function login() {
  const result = await jsonRequest(`${coreBase}/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password })
  })
  assert.equal(result.code, 200, `Login failed: ${result.msg}`)
  assert.ok(result.token, 'Login did not return a token')
  return result.token
}

async function openSse() {
  const controller = new AbortController()
  const response = await fetch(`${mcpBase}/sse`, {
    headers: { Accept: 'text/event-stream' },
    signal: controller.signal
  })
  assert.equal(response.status, 200, `MCP SSE: HTTP ${response.status}`)
  const reader = response.body.getReader()
  let buffer = ''

  async function nextEvent(timeoutMs = 15000) {
    const deadline = Date.now() + timeoutMs
    while (Date.now() < deadline) {
      const boundary = buffer.indexOf('\n\n')
      if (boundary >= 0) {
        const raw = buffer.slice(0, boundary)
        buffer = buffer.slice(boundary + 2)
        const event = {}
        for (const line of raw.split(/\r?\n/)) {
          const separator = line.indexOf(':')
          if (separator < 0) continue
          const key = line.slice(0, separator)
          const value = line.slice(separator + 1).replace(/^\s/, '')
          event[key] = event[key] ? `${event[key]}\n${value}` : value
        }
        return event
      }
      const remaining = Math.max(1, deadline - Date.now())
      const result = await Promise.race([
        reader.read(),
        new Promise((_, reject) => setTimeout(() => reject(new Error('MCP SSE response timeout')), remaining))
      ])
      if (result.done) throw new Error('MCP SSE connection closed')
      buffer += Buffer.from(result.value).toString('utf8')
    }
    throw new Error('MCP SSE response timeout')
  }

  const endpointEvent = await nextEvent()
  assert.equal(endpointEvent.event, 'endpoint', 'MCP SSE did not publish an endpoint')
  const endpoint = new URL(endpointEvent.data, mcpBase).href
  return { controller, nextEvent, endpoint }
}

async function main() {
  const token = await login()
  const authorization = `Bearer ${token}`
  const sse = await openSse()
  let requestId = 0

  async function rpc(method, params, requestAuthorization = authorization) {
    const id = ++requestId
    const headers = { 'Content-Type': 'application/json' }
    if (requestAuthorization) headers.Authorization = requestAuthorization
    const response = await fetch(sse.endpoint, {
      method: 'POST',
      headers,
      body: JSON.stringify({ jsonrpc: '2.0', id, method, params }),
      signal: AbortSignal.timeout(15000)
    })
    assert.ok(response.status === 200 || response.status === 202, `${method}: HTTP ${response.status}`)
    while (true) {
      const event = await sse.nextEvent()
      if (!event.data) continue
      const message = JSON.parse(event.data)
      if (message.id === id) {
        if (message.error) throw new Error(`${method}: ${message.error.message}`)
        return message.result
      }
    }
  }

  try {
    await rpc('initialize', {
      protocolVersion: '2024-11-05',
      capabilities: {},
      clientInfo: { name: 'parkops-smoke', version: '1.0.0' }
    })
    await fetch(sse.endpoint, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: authorization },
      body: JSON.stringify({ jsonrpc: '2.0', method: 'notifications/initialized', params: {} }),
      signal: AbortSignal.timeout(15000)
    })
    const listed = await rpc('tools/list', {})
    const names = listed.tools.map(tool => tool.name).sort()
    assert.deepEqual(names, [
      'listActiveAlarms', 'listDevices', 'listGarages', 'listParkingSpots',
      'listSensorData', 'listSensors', 'searchKnowledge'
    ])
    console.log(`PASS MCP tools/list (${names.length} tools)`)

    let anonymousDenied = false
    try {
      const anonymousResult = await rpc('tools/call', { name: 'listGarages', arguments: {} }, null)
      anonymousDenied = /缺少有效登录凭据|登录凭据|authorization|Unauthorized/i.test(
        JSON.stringify(anonymousResult)
      )
    } catch (error) {
      anonymousDenied = /缺少有效登录凭据|登录凭据|authorization|Unauthorized/i.test(error.message)
    }
    assert.equal(anonymousDenied, true, 'Anonymous MCP business tool was not denied')
    console.log('PASS anonymous MCP business tool denied')

    const garageResult = await rpc('tools/call', { name: 'listGarages', arguments: {} })
    const garages = JSON.parse(garageResult.content[0].text)
    assert.ok(Array.isArray(garages) && garages.length > 0, 'listGarages did not return demo rows')
    console.log(`PASS authenticated listGarages (${garages.length} rows)`)
    const garageId = garages[0].garageId ?? garages[0].id
    assert.ok(Number.isInteger(Number(garageId)) && Number(garageId) > 0, 'Garage row has no valid ID')

    async function callRows(name, args) {
      const result = await rpc('tools/call', { name, arguments: args })
      const rows = JSON.parse(result.content[0].text)
      assert.ok(Array.isArray(rows) && rows.length > 0, `${name} did not return demo rows`)
      console.log(`PASS authorized ${name} garageId=${garageId} (${rows.length} rows)`)
      return rows
    }

    await callRows('listParkingSpots', { garageId: Number(garageId) })
    await callRows('listDevices', { garageId: Number(garageId) })
    const sensors = await callRows('listSensors', { garageId: Number(garageId) })
    const sensorId = sensors[0].sensorId ?? sensors[0].id
    assert.ok(Number.isInteger(Number(sensorId)) && Number(sensorId) > 0, 'Sensor row has no valid ID')
    await callRows('listSensorData', { garageId: Number(garageId), sensorId: Number(sensorId) })
    await callRows('listActiveAlarms', { garageId: Number(garageId) })
  } finally {
    sse.controller.abort()
    await jsonRequest(`${coreBase}/logout`, {
      method: 'POST',
      headers: { Authorization: authorization }
    }).catch(() => {})
  }
}

main().catch(error => {
  console.error(error.message)
  process.exitCode = 1
})
