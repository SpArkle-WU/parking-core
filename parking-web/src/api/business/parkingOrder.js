import request from '@/utils/request'

export function listOrder(query) {
  return request({
    url: '/business/parkingOrder/list',
    method: 'get',
    params: query
  })
}

export function getOrder(id) {
  return request({
    url: '/business/parkingOrder/' + id,
    method: 'get'
  })
}

export function entryOrder(spotId, plateNo) {
  return request({
    url: '/business/parkingOrder/entry',
    method: 'post',
    params: { spotId, plateNo }
  })
}

export function calculateFee(orderId) {
  return request({
    url: '/business/parkingOrder/calculate/' + orderId,
    method: 'get'
  })
}

export function exitAndSettle(orderId, payType) {
  return request({
    url: '/business/parkingOrder/exit/' + orderId,
    method: 'put',
    params: { payType }
  })
}
