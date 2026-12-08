import request from '@/utils/request'

export function listAlarmEvents(query) {
  return request({
    url: '/business/alarmEvent',
    method: 'get',
    params: query
  })
}

export function closeAlarmEvent(id, reason) {
  return request({ url: '/business/alarmEvent/' + id + '/close', method: 'post', data: { reason } })
}
