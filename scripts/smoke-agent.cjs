// Real Agent smoke checks. Requires a Core account and a DashScope API key.
const assert = require('node:assert/strict')

const coreBase = process.env.PARKOPS_CORE_BASE_URL || 'http://127.0.0.1:8080'
const agentBase = process.env.PARKOPS_AGENT_URL || 'http://127.0.0.1:8090'
const username = process.env.PARKOPS_USERNAME
const password = process.env.PARKOPS_PASSWORD
if (!username || !password) throw new Error('Set PARKOPS_USERNAME and PARKOPS_PASSWORD')

async function jsonRequest(url, options = {}) {
  const response = await fetch(url, { ...options, signal: AbortSignal.timeout(60000) })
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

async function main() {
  const token = await login()
  const authorization = `Bearer ${token}`
  const request = { question: '查询我有权限的车库，并说明当前活动告警', sessionId: 'smoke-agent-20260922' }
  try {
    const response = await jsonRequest(`${agentBase}/api/agent/chat`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: authorization },
      body: JSON.stringify(request)
    })
    assert.ok(response.content && response.content.trim(), 'Agent sync response is empty')
    assert.ok(['OPERATION_QUERY', 'ROUTE'].includes(response.agentType), `Unexpected agent type: ${response.agentType}`)
    console.log(`PASS agent sync route=${response.agentType} content=${response.content.length} chars`)

    const streamResponse = await fetch(`${agentBase}/api/agent/chat/stream`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: authorization, Accept: 'text/event-stream' },
      body: JSON.stringify({ ...request, sessionId: 'smoke-agent-stream-20260922' }),
      signal: AbortSignal.timeout(120000)
    })
    assert.equal(streamResponse.status, 200, `Agent stream: HTTP ${streamResponse.status}`)
    const text = await streamResponse.text()
    const events = [...text.matchAll(/event:\s*([^\r\n]+)\r?\ndata:\s*([^\r\n]+)/g)]
      .map(match => ({ type: match[1], data: JSON.parse(match[2]) }))
    assert.ok(events.length > 0, 'Agent stream returned no SSE events')
    assert.ok(events.some(event => event.type === 'content' && event.data.content), 'Agent stream has no content event')
    assert.ok(events.some(event => event.type === 'done'), 'Agent stream has no done event')
    console.log(`PASS agent stream events=${events.length}`)
  } finally {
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
