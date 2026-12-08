const config = require('./config')
const { mockRequest } = require('./mock')

function request(options) {
  const token = wx.getStorageSync('vehiclecove_token') || ''
  const url = config.API_BASE_URL + options.url
  return new Promise((resolve, reject) => {
    wx.request({
      url,
      method: options.method || 'GET',
      data: options.data || options.params || {},
      timeout: options.timeout || 8000,
      header: Object.assign({ 'content-type': 'application/json' }, token ? { Authorization: 'Bearer ' + token } : {}, options.header || {}),
      success(res) {
        const body = res.data || {}
        if (res.statusCode >= 200 && res.statusCode < 300 && (body.code === undefined || body.code === 200)) {
          resolve(body)
          return
        }
        reject(new Error(body.msg || ('HTTP ' + res.statusCode)))
      },
      fail: reject
    })
  }).catch(error => {
    if (config.USE_MOCK_FALLBACK && options.mockFallback !== false) {
      return mockRequest(options.url).then(data => Object.assign(data, { demo: true }))
    }
    return Promise.reject(error)
  })
}

function login(username, password) {
  return request({ url: '/login', method: 'POST', data: { username, password }, timeout: 10000, mockFallback: false })
}

module.exports = { request, login }
