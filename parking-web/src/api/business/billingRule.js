import request from '@/utils/request'

export function listRule(query) {
  return request({
    url: '/business/billingRule/list',
    method: 'get',
    params: query
  })
}

export function getRule(id) {
  return request({
    url: '/business/billingRule/' + id,
    method: 'get'
  })
}

export function addRule(data) {
  return request({
    url: '/business/billingRule',
    method: 'post',
    data: data
  })
}

export function updateRule(data) {
  return request({
    url: '/business/billingRule',
    method: 'put',
    data: data
  })
}

export function delRule(ids) {
  return request({
    url: '/business/billingRule/' + ids,
    method: 'delete'
  })
}
