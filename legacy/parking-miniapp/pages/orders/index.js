const { request } = require('../../utils/request')

Page({
  data: { orders: [], loading: false, demoMode: false },
  onShow() { this.loadOrders() },
  onPullDownRefresh() { this.loadOrders().finally(() => wx.stopPullDownRefresh()) },
  loadOrders() {
    this.setData({ loading: true })
    return request({ url: '/business/parkingOrder/list', params: { pageNum: 1, pageSize: 20 } }).then(result => {
      const rows = result.rows || (result.data && result.data.rows) || []
      this.setData({ orders: rows.map(item => Object.assign({}, item, { statusText: this.statusText(item.status), payText: item.payStatus === '1' || item.payStatus === 1 ? '已支付' : '待支付' })), demoMode: !!result.demo })
    }).catch(error => wx.showToast({ title: error.message || '订单加载失败', icon: 'none' })).finally(() => this.setData({ loading: false }))
  },
  statusText(status) { return ({ '0': '进行中', '1': '已完成', '2': '已取消' })[status] || '未知' },
  openOrder(event) {
    const item = event.currentTarget.dataset.item
    const fee = item.totalFee === undefined ? '--' : '¥' + item.totalFee
    wx.showModal({ title: item.orderNo || '停车订单', content: '车牌：' + (item.plateNo || '--') + '\n车位：' + (item.spotCode || item.spotId || '--') + '\n费用：' + fee, showCancel: false })
  }
})
