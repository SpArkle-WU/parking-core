import request from '@/utils/request'

export function listParkingGarages(query) {
  return request({ url: '/business/parkingGarage/list', method: 'get', params: query })
}
