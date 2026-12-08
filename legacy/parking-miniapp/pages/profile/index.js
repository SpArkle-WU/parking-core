const { request, login } = require('../../utils/request')

Page({
  data: { token: '', username: 'admin', password: '', loggedIn: false, submitting: false },
  onShow() { this.syncToken() },
  syncToken() { const token = wx.getStorageSync('vehiclecove_token') || ''; this.setData({ token, loggedIn: !!token }) },
  onUsernameInput(event) { this.setData({ username: event.detail.value }) },
  onPasswordInput(event) { this.setData({ password: event.detail.value }) },
  onTokenInput(event) { this.setData({ token: event.detail.value }) },
  saveToken() {
    const token = (this.data.token || '').trim()
    if (!token) return wx.showToast({ title: '请输入 JWT', icon: 'none' })
    wx.setStorageSync('vehiclecove_token', token)
    getApp().globalData.token = token
    this.setData({ loggedIn: true })
    wx.showToast({ title: 'Token 已保存', icon: 'success' })
  },
  login() {
    if (!this.data.username || !this.data.password) return wx.showToast({ title: '请输入账号和密码', icon: 'none' })
    this.setData({ submitting: true })
    login(this.data.username, this.data.password).then(result => {
      const token = result.token || (result.data && result.data.token)
      if (!token) throw new Error('登录响应中没有 token')
      wx.setStorageSync('vehiclecove_token', token)
      getApp().globalData.token = token
      this.setData({ token, loggedIn: true, password: '' })
      wx.showToast({ title: '登录成功', icon: 'success' })
    }).catch(error => wx.showToast({ title: error.message || '登录失败', icon: 'none' })).finally(() => this.setData({ submitting: false }))
  },
  logout() {
    wx.removeStorageSync('vehiclecove_token')
    getApp().globalData.token = ''
    this.setData({ token: '', loggedIn: false })
    wx.showToast({ title: '已退出', icon: 'success' })
  }
})
