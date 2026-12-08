import { getToken } from '@/utils/auth'

const { createSseParser } = require('@/utils/sseParser.cjs')

export async function chatAgent(data) {
  const response = await fetch('/agent-api/api/agent/chat', {
    method: 'post',
    headers: {
      'Content-Type': 'application/json;charset=utf-8',
      'Authorization': `Bearer ${getToken()}`
    },
    body: JSON.stringify(data),
    credentials: 'same-origin'
  })
  if (!response.ok) throw await responseError(response)
  return response.json()
}

async function responseError(response) {
  let message = `Agent 服务请求失败（${response.status}）`
  try {
    const body = await response.json()
    message = body.message || message
  } catch (ignored) {}
  const error = new Error(message)
  error.status = response.status
  return error
}

export async function streamAgent(data, onEvent, signal) {
  if (typeof fetch !== 'function' || typeof TextDecoder !== 'function') {
    const error = new Error('当前浏览器不支持流式响应')
    error.code = 'STREAM_UNSUPPORTED'
    throw error
  }
  const response = await fetch('/agent-api/api/agent/chat/stream', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json;charset=utf-8',
      'Authorization': `Bearer ${getToken()}`
    },
    body: JSON.stringify(data),
    credentials: 'same-origin',
    signal
  })
  if (!response.ok) {
    throw await responseError(response)
  }
  if (!response.body || typeof response.body.getReader !== 'function') {
    const error = new Error('当前浏览器不支持流式响应')
    error.code = 'STREAM_UNSUPPORTED'
    throw error
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder('utf-8')
  const parser = createSseParser(onEvent)
  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    parser.push(decoder.decode(value, { stream: true }))
  }
  parser.push(decoder.decode())
  parser.finish()
}

export async function createInspectionDraft(data) {
  return requestInspection('/draft', data)
}

export async function confirmInspectionDraft(confirmationToken) {
  return requestInspection('/confirm', { confirmationToken })
}

export async function submitInspectionAudit(data) {
  return requestInspection('/submit-audit', data)
}

export async function updateInspectionDraft(data) {
  return requestInspection('/draft/update', data)
}

export async function cancelInspectionDraft(confirmationToken) {
  return requestInspection('/draft/cancel', { confirmationToken })
}

export async function getInspectionDraftStatus(confirmationToken) {
  return requestInspection('/draft/status', { confirmationToken })
}

export async function resolveAlarm(data) {
  return requestAgent('/api/agent/alarm-resolution', data)
}

export async function generateDailyReport(data) {
  return requestAgent('/api/agent/report/daily', data)
}

export async function generateSessionSummary(data) {
  return requestAgent('/api/agent/session/summary', data)
}

export async function getSessionHistory(sessionId) {
  const response = await fetch(`/agent-api/api/agent/session/${encodeURIComponent(sessionId)}`, {
    headers: { 'Authorization': `Bearer ${getToken()}` },
    credentials: 'same-origin'
  })
  if (!response.ok) throw await responseError(response)
  return response.json()
}

export async function listSessionHistory() {
  const response = await fetch('/agent-api/api/agent/session', {
    headers: { 'Authorization': `Bearer ${getToken()}` },
    credentials: 'same-origin'
  })
  if (!response.ok) throw await responseError(response)
  return response.json()
}

export async function deleteSessionHistory(sessionId) {
  const response = await fetch(`/agent-api/api/agent/session/${encodeURIComponent(sessionId)}`, {
    method: 'DELETE',
    headers: { 'Authorization': `Bearer ${getToken()}` },
    credentials: 'same-origin'
  })
  if (!response.ok) throw await responseError(response)
}

export async function renameSessionHistory(sessionId, title) {
  const response = await fetch(`/agent-api/api/agent/session/${encodeURIComponent(sessionId)}/title`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json;charset=utf-8', 'Authorization': `Bearer ${getToken()}` },
    body: JSON.stringify({ title }),
    credentials: 'same-origin'
  })
  if (!response.ok) throw await responseError(response)
}

async function requestInspection(path, data) {
  return requestAgent(`/api/agent/inspection${path}`, data)
}

async function requestAgent(path, data) {
  const response = await fetch(`/agent-api${path}`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json;charset=utf-8',
      'Authorization': `Bearer ${getToken()}`
    },
    body: JSON.stringify(data),
    credentials: 'same-origin'
  })
  if (!response.ok) throw await responseError(response)
  return response.json()
}
