import request from '@/utils/request'

export function listAgentPrompts(query) {
  return request({ url: '/business/agentConfig/prompt/list', method: 'get', params: query })
}

export function addAgentPrompt(data) {
  return request({ url: '/business/agentConfig/prompt', method: 'post', data })
}

export function updateAgentPrompt(id, data) {
  return request({ url: '/business/agentConfig/prompt/' + id, method: 'put', data })
}

export function enableAgentPrompt(id) {
  return request({ url: '/business/agentConfig/prompt/' + id + '/enable', method: 'put' })
}

export function disableAgentPrompt(id) {
  return request({ url: '/business/agentConfig/prompt/' + id + '/disable', method: 'put' })
}

export function listAgentRuntimeConfigs() {
  return request({ url: '/business/agentConfig/runtime/list', method: 'get' })
}

export function updateAgentRuntimeConfig(agentType, data) {
  return request({ url: '/business/agentConfig/runtime/' + agentType, method: 'put', data })
}
