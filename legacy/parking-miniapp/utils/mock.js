function mockRequest(path) {
  if (path.indexOf('/available/') >= 0) {
    return Promise.resolve({
      code: 200,
      data: { total: 12, available: 7, occupied: 2, maintenance: 1, reserved: 2 }
    })
  }
  if (path.indexOf('/parkingOrder/list') >= 0) {
    return Promise.resolve({
      code: 200,
      rows: [
        { id: 1, orderNo: 'P202608210001', plateNo: '辽A12345', spotCode: 'A002', entryTime: '2026-08-21 08:30:00', parkingDuration: 90, totalFee: 5, paidFee: 0, payStatus: '0', status: '0' },
        { id: 2, orderNo: 'P202608200001', plateNo: '辽B67890', spotCode: 'B001', entryTime: '2026-08-20 14:00:00', exitTime: '2026-08-20 16:00:00', parkingDuration: 120, totalFee: 5, paidFee: 5, payStatus: '1', status: '1' }
      ],
      total: 2
    })
  }
  return Promise.resolve({
    code: 200,
    rows: [
      { id: 1, spotCode: 'A001', status: '0', plateNo: '' },
      { id: 2, spotCode: 'A002', status: '1', plateNo: '辽A12345' },
      { id: 3, spotCode: 'A003', status: '0', plateNo: '' },
      { id: 4, spotCode: 'A004', status: '2', plateNo: '' },
      { id: 5, spotCode: 'B001', status: '0', plateNo: '' },
      { id: 6, spotCode: 'B002', status: '3', plateNo: '' },
      { id: 7, spotCode: 'V001', status: '0', plateNo: '' },
      { id: 8, spotCode: 'C001', status: '0', plateNo: '' }
    ],
    total: 8
  })
}

module.exports = { mockRequest }
