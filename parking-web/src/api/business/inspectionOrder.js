import request from '@/utils/request'

export function getInspectionProgress(id) {
  return request({ url: `/business/inspectionOrder/${id}/progress`, method: 'get' })
}

export function inspectionExecutionAction(id, action, data) {
  if (!['start', 'complete', 'verify'].includes(action)) throw new Error('不支持的巡检操作')
  return request({ url: `/business/inspectionOrder/${id}/execution/${action}`, method: 'post', data })
}

export function listOrder(query) {
  return request({
    url: '/business/inspectionOrder/list',
    method: 'get',
    params: query
  })
}

export function getOrder(id) {
  return request({
    url: '/business/inspectionOrder/' + id,
    method: 'get'
  })
}

export function addOrder(data) {
  return request({
    url: '/business/inspectionOrder',
    method: 'post',
    data: data
  })
}

export function updateOrder(data) {
  return request({
    url: '/business/inspectionOrder',
    method: 'put',
    data: data
  })
}

export function delOrder(ids) {
  return request({
    url: '/business/inspectionOrder/' + ids,
    method: 'delete'
  })
}

export function submitAudit(id, assigneeId) {
  return request({
    url: '/business/inspectionOrder/submitAudit/' + id,
    method: 'post',
    params: { assigneeId }
  })
}

export function todoTaskList(query) {
  return request({
    url: '/business/inspectionOrder/todoTaskList',
    method: 'get',
    params: query
  })
}

export function doneTaskList(query) {
  return request({
    url: '/business/inspectionOrder/doneTaskList',
    method: 'get',
    params: query
  })
}

export function completeTask(data) {
  return request({
    url: '/business/inspectionOrder',
    method: 'patch',
    headers: { cmd: 'audit' },
    data: data
  })
}

export function retractOrder(id) {
  return request({
    url: '/business/inspectionOrder/' + id,
    method: 'patch'
  })
}

export function historyTaskList(instanceId) {
  return request({
    url: '/business/inspectionOrder/historyTaskList',
    method: 'get',
    params: { instanceId }
  })
}
