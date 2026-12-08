import request from '@/utils/request'

export function listIncidents(query) {
  return request({ url: '/business/incident/list', method: 'get', params: query })
}

export function getIncident(id) {
  return request({ url: '/business/incident/' + id, method: 'get' }).then(response => response.data)
}

export function createIncidentFromAlarm(alarmId, data) {
  return request({ url: '/business/incident/from-alarm/' + alarmId, method: 'post', data }).then(response => response.data)
}

export function actOnIncident(id, action, data) {
  return request({ url: `/business/incident/${id}/${action}`, method: 'post', data }).then(response => response.data)
}

export function listDispatchRules(garageId) {
  return request({ url: '/business/incident/dispatch-rule/list', method: 'get', params: { garageId } }).then(response => response.data)
}

export function saveDispatchRule(data) {
  return request({ url: '/business/incident/dispatch-rule', method: 'post', data }).then(response => response.data)
}

export function removeDispatchRule(id) {
  return request({ url: '/business/incident/dispatch-rule/' + id, method: 'delete' })
}

export function listSlaPolicies(garageScopeId) {
  return request({ url: '/business/incident/sla-policy/list', method: 'get', params: { garageScopeId } }).then(response => response.data)
}

export function saveSlaPolicy(data) {
  return request({ url: '/business/incident/sla-policy', method: 'post', data }).then(response => response.data)
}

export function removeSlaPolicy(id) {
  return request({ url: '/business/incident/sla-policy/' + id, method: 'delete' })
}
