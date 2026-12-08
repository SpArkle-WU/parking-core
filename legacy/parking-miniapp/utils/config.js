module.exports = {
  // 真机请改成局域网 IP 或 HTTPS 域名，例如 API_BASE_URL: 'http://192.168.1.20:8080',
 //WS_BASE_URL: 'ws://192.168.1.20:8080'
 
	API_BASE_URL: 'http://localhost:8080',
  WS_BASE_URL: 'ws://localhost:8080',
  GARAGE_ID: 1,
  // 接口不可用时显示演示数据，联调或生产环境建议关闭
  USE_MOCK_FALLBACK: false,
  ENABLE_WEBSOCKET: true
}
