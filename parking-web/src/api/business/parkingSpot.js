import request from '@/utils/request'

export function listSpot(query) {
  return request({
    url: '/business/parkingSpot/list',
    method: 'get',
    params: query
  })
}

export function getSpot(id) {
  return request({
    url: '/business/parkingSpot/' + id,
    method: 'get'
  })
}

export function addSpot(data) {
  return request({
    url: '/business/parkingSpot',
    method: 'post',
    data: data
  })
}

export function updateSpot(data) {
  return request({
    url: '/business/parkingSpot',
    method: 'put',
    data: data
  })
}

export function delSpot(ids) {
  return request({
    url: '/business/parkingSpot/' + ids,
    method: 'delete'
  })
}

export function getAvailableCount(garageId) {
  return request({
    url: '/business/parkingSpot/available/' + garageId,
    method: 'get'
  })
}

export function updateSpotStatus(spotId, status, plateNo) {
  return request({
    url: '/business/parkingSpot/status',
    method: 'put',
    params: { spotId, status, plateNo }
  })
}
