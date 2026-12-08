import request from '@/utils/request'

export function getRevenueOverview(params) {
  return request({ url: '/business/revenue/overview', method: 'get', params }).then(response => response.data)
}

export function listReconciliationCases(params) {
  return request({ url: '/business/revenue/reconciliation/list', method: 'get', params }).then(response => response.data)
}

export function runReconciliation(params) {
  return request({ url: '/business/revenue/reconciliation/run', method: 'post', params }).then(response => response.data)
}

export function createRevenueIncident(id, data) {
  return request({ url: `/business/revenue/reconciliation/${id}/incident`, method: 'post', data }).then(response => response.data)
}
