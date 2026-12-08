import request from '@/utils/request'

export function listKnowledge(query) {
  return request({ url: '/business/knowledge/list', method: 'get', params: query })
}

export function uploadKnowledge(data) {
  return request({
    url: '/business/knowledge/upload',
    method: 'post',
    data,
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

export function reviewKnowledge(id, approved, reason) {
  return request({ url: '/business/knowledge/' + id + '/review', method: 'put', params: { approved, reason } })
}

export function publishKnowledge(id) {
  return request({ url: '/business/knowledge/' + id + '/publish', method: 'put' })
}

export function offlineKnowledge(id) {
  return request({ url: '/business/knowledge/' + id + '/offline', method: 'put' })
}

export function delKnowledge(id) {
  return request({ url: '/business/knowledge/' + id, method: 'delete' })
}
