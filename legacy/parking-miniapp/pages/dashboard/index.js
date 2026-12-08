const config = require('../../utils/config')
const { request } = require('../../utils/request')

Page({
  data: {
    garageName: '云泊车海中央广场停车场',
    stats: { total: 0, available: 0, occupied: 0, maintenance: 0, reserved: 0 },
    spots: [],
    lastUpdated: '--:--',
    loading: false,
    demoMode: false,
    alertMessage: '',
    wsConnected: false
  },

  onLoad() {
    this.loadDashboard()
    this.connectSocket()
  },

  onPullDownRefresh() {
    this.loadDashboard().finally(() => wx.stopPullDownRefresh())
  },

  onUnload() {
    this.socketClosedByPage = true
    if (this.socketTask) this.socketTask.close()
  },

  loadDashboard() {
    this.setData({ loading: true })
    return Promise.all([
      request({ url: '/business/parkingSpot/list', method: 'GET', params: { garageId: config.GARAGE_ID, pageNum: 1, pageSize: 100 } }),
      request({ url: '/business/parkingSpot/available/' + config.GARAGE_ID })
    ]).then(([spots, available]) => {
      const rows = spots.rows || (spots.data && spots.data.rows) || []
      const count = available.data || available
      this.setData({
        spots: rows.map(item => Object.assign({}, item, { statusText: this.statusText(item.status), statusClass: this.statusClass(item.status) })),
        stats: Object.assign(this.data.stats, count),
        lastUpdated: this.formatTime(new Date()),
        demoMode: !!(spots.demo || available.demo)
      })
    }).catch(error => {
      wx.showToast({ title: error.message || '加载失败', icon: 'none' })
    }).finally(() => this.setData({ loading: false }))
  },

  connectSocket() {
    if (!config.ENABLE_WEBSOCKET || config.USE_MOCK_FALLBACK || !config.WS_BASE_URL) return
    const token = wx.getStorageSync('vehiclecove_token') || ''
    this.socketTask = wx.connectSocket({
      url: config.WS_BASE_URL + '/ws/parking',
      header: token ? { Authorization: 'Bearer ' + token } : {}
    })
    this.socketTask.onOpen(() => this.setData({ wsConnected: true }))
    this.socketTask.onClose(() => {
      this.setData({ wsConnected: false })
      if (!this.socketClosedByPage) setTimeout(() => this.connectSocket(), 5000)
    })
    this.socketTask.onError(() => this.setData({ wsConnected: false }))
    this.socketTask.onMessage(event => {
      try {
        const message = JSON.parse(event.data)
        if (message.type === 'spotStatusChange') this.updateSpot(message.data)
        if (message.type === 'availableCountChange' && message.data && message.data.counts) this.setData({ stats: Object.assign(this.data.stats, message.data.counts), lastUpdated: this.formatTime(new Date()) })
        if (message.type === 'sensorAlarm') this.showAlarm(message.data)
      } catch (e) {
        console.warn('无法解析停车场实时消息', e)
      }
    })
  },

  updateSpot(data) {
    const spots = this.data.spots.map(spot => spot.id === data.spotId ? Object.assign({}, spot, data, { statusText: this.statusText(data.status), statusClass: this.statusClass(data.status) }) : spot)
    this.setData({ spots, lastUpdated: this.formatTime(new Date()) })
  },

  showAlarm(data) {
    const text = (data && data.sensorName ? data.sensorName + '：' : '') + ((data && (data.dataValue || data.data_value)) || '检测到异常')
    this.setData({ alertMessage: text })
    wx.showToast({ title: '传感器告警', icon: 'none' })
  },

  onSpotTap(event) {
    const spot = event.currentTarget.dataset.spot
    wx.showModal({ title: spot.spotCode || '车位详情', content: '状态：' + (spot.statusText || this.statusText(spot.status)) + (spot.plateNo ? '\n车牌：' + spot.plateNo : ''), showCancel: false })
  },

  statusText(status) {
    return ({ '0': '空闲', '1': '占用', '2': '维修', '3': '预约' })[status] || '未知'
  },

  statusClass(status) {
    return ({ '0': 'free', '1': 'occupied', '2': 'maintenance', '3': 'reserved' })[status] || 'free'
  },

  formatTime(date) {
    return [date.getHours(), date.getMinutes()].map(value => String(value).padStart(2, '0')).join(':')
  },

  goOrders() {
    wx.switchTab({ url: '/pages/orders/index' })
  }
})
