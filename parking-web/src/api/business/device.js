import request from '@/utils/request'

export function listDevice(query) {
  return request({
    url: '/business/device/list',
    method: 'get',
    params: query
  })
}

export function getDevice(id) {
  return request({
    url: '/business/device/' + id,
    method: 'get'
  })
}

export function addDevice(data) {
  return request({
    url: '/business/device',
    method: 'post',
    data: data
  })
}

export function updateDevice(data) {
  return request({
    url: '/business/device',
    method: 'put',
    data: data
  })
}

export function delDevice(ids) {
  return request({
    url: '/business/device/' + ids,
    method: 'delete'
  })
}
