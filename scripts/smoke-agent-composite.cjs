// Real composite Agent smoke checks. Requires a Core account and a DashScope API key.
const assert = require('node:assert/strict')

const coreBase = process.env.PARKOPS_CORE_BASE_URL || 'http://127.0.0.1:8080'
const agentBase = process.env.PARKOPS_AGENT_URL || 'http://127.0.0.1:8090'
const username = process.env.PARKOPS_USERNAME
const password = process.env.PARKOPS_PASSWORD
if (!username || !password) throw new Error('Set PARKOPS_USERNAME and PARKOPS_PASSWORD')

async function login() {
  const response = await fetch(`${coreBase}/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password }),
    signal: AbortSignal.timeout(60000)
  })
  const body = await response.json()
  assert.equal(response.status, 200, `login HTTP ${response.status}`)
  assert.equal(body.code, 200, `Login failed: ${body.msg}`)
  return body.token
}

async function main() {
  const token = await login()
  const authorization = `Bearer ${token}`
  const question = '同时查询我有权限的云泊中心示范车库（garageId=1001）和当前活动告警，分析设备 1302、传感器 1402 的异常原因，并给出处置规程的资料来源和版本。'
  const body = JSON.stringify({ question, sessionId: 'smoke-composite-20260922' })
  try {
    const response = await fetch(`${agentBase}/api/agent/chat`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: authorization },
      body,
      signal: AbortSignal.timeout(180000)
    })
    const result = await response.json()
    assert.equal(response.status, 200, `Agent sync HTTP ${response.status}`)
    console.log(`agent sync type=${result.agentType} content=${JSON.stringify(result.content || '').slice(0, 240)}`)
    assert.equal(result.agentType, 'ROUTE', `Composite response type: ${result.agentType}`)
    assert.ok(result.content && result.content.includes('结果审核'), 'Composite response has no review section')
    console.log(`PASS composite sync content=${result.content.length} chars`)

    const streamResponse = await fetch(`${agentBase}/api/agent/chat/stream`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Authorization: authorization, Accept: 'text/event-stream' },
      body: JSON.stringify({ question, sessionId: 'smoke-composite-stream-20260922' }),
      signal: AbortSignal.timeout(240000)
    })
    assert.equal(streamResponse.status, 200, `Composite stream HTTP ${streamResponse.status}`)
    const raw = await streamResponse.text()
    const events = [...raw.matchAll(/event:\s*([^\r\n]+)\r?\ndata:\s*([^\r\n]+)/g)]
      .map(match => ({ type: match[1], data: JSON.parse(match[2]) }))
    const agentTypes = new Set(events.map(event => event.data.agentType).filter(Boolean))
    assert.ok(agentTypes.has('REVIEW'), 'Composite stream has no REVIEW agent')
    assert.ok([...agentTypes].filter(type => type !== 'REVIEW').length >= 2,
      `Composite stream specialists: ${[...agentTypes].join(',')}`)
    assert.ok(events.some(event => event.type === 'done' && event.data.agentType === 'REVIEW'),
      'Composite stream has no review done event')
    console.log(`PASS composite stream agents=${[...agentTypes].join(',')} events=${events.length}`)
  } finally {
    await fetch(`${coreBase}/logout`, {
      method: 'POST',
      headers: { Authorization: authorization },
      signal: AbortSignal.timeout(60000)
    }).catch(() => {})
  }
}

main().catch(error => {
  console.error(error.message)
  process.exitCode = 1
})
