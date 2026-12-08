import request from '@/utils/request'

// 查询流程定义明细列表
export function listBpmnInfo(query) {
  return request({
    url: '/business/bpmnInfo/list',
    method: 'get',
    params: query
  })
}

// 新增流程定义明细
export function addBpmnInfo(data) {
  return request({
    url: '/business/bpmnInfo',
    method: 'post',
    data: data,
    // 👇 必须加这个！不加就报上面的错
    headers: {
      'Content-Type': 'multipart/form-data'
    }
  })
}

// 流程文件查看 readResource
export function readResource(id,type) {
  return request({
    url: '/business/bpmnInfo/' + id + "/resources/" + type,
    method: 'get',
  })
}

// 流程撤销  cancelBpmnInfo
export function cancelBpmnInfo(id) {
  return request({
    url: '/business/bpmnInfo/' + id ,
    method: 'delete',
  })
}