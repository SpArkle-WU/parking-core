import request from '@/utils/request'

export function listSensor(query) {
  return request({
    url: '/business/sensor/list',
    method: 'get',
    params: query
  })
}

export function getSensor(id) {
  return request({
    url: '/business/sensor/' + id,
    method: 'get'
  })
}

export function addSensor(data) {
  return request({
    url: '/business/sensor',
    method: 'post',
    data: data
  })
}

export function updateSensor(data) {
  return request({
    url: '/business/sensor',
    method: 'put',
    data: data
  })
}

export function delSensor(ids) {
  return request({
    url: '/business/sensor/' + ids,
    method: 'delete'
  })
}

export function listSensorData(query) {
  return request({
    url: '/business/sensorData/list',
    method: 'get',
    params: query
  })
}

export function getAlarmList(garageId) {
  return request({
    url: '/business/sensorData/alarm/' + garageId,
    method: 'get'
  })
}
