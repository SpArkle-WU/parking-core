import request from '@/utils/request'

export function listDailyReports(query) {
  return request({ url: '/business/operations/daily-report/list', method: 'get', params: query })
}

export function getDailyReport(id) {
  return request({ url: '/business/operations/daily-report/' + id, method: 'get' }).then(response => response.data)
}

export function getOperationsSummary(garageId, date) {
  return request({ url: '/business/operations/daily-summary', method: 'get', params: { garageId, date } }).then(response => response.data)
}
