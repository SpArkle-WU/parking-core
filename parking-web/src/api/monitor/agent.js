import { getToken } from '@/utils/auth'

export async function getAgentMetrics() {
  const response = await fetch('/agent-api/api/agent/metrics', {
    method: 'GET',
    headers: { 'Authorization': `Bearer ${getToken()}` },
    credentials: 'same-origin'
  })
  if (!response.ok) throw new Error(`智能体监控服务请求失败（${response.status}）`)
  return response.json()
}
