import request from '@/utils/request'

export function listEvaluationCases(query) {
  return request({ url: '/business/agentEvaluation/case/list', method: 'get', params: query })
}

export function addEvaluationCase(data) {
  return request({ url: '/business/agentEvaluation/case', method: 'post', data })
}

export function updateEvaluationCase(id, data) {
  return request({ url: '/business/agentEvaluation/case/' + id, method: 'put', data })
}

export function deleteEvaluationCases(ids) {
  return request({ url: '/business/agentEvaluation/case/' + ids, method: 'delete' })
}

export function listEvaluationRuns(query) {
  return request({ url: '/business/agentEvaluation/run/list', method: 'get', params: query })
}

export function getEvaluationRun(id) {
  return request({ url: '/business/agentEvaluation/run/' + id, method: 'get' })
}

export function getEvaluationResults(id) {
  return request({ url: '/business/agentEvaluation/run/' + id + '/results', method: 'get' })
}

export function startEvaluation(caseIds) {
  return request({ url: '/business/agentEvaluation/run', method: 'post', data: { caseIds }, headers: { repeatSubmit: false } })
}
