App({
  globalData: {
    userInfo: null,
    token: ''
  },
  onLaunch() {
    this.globalData.token = wx.getStorageSync('vehiclecove_token') || ''
    this.globalData.userInfo = wx.getStorageSync('vehiclecove_user') || null
  }
})
