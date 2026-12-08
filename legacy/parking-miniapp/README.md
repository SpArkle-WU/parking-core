# 云泊车海微信小程序

这是一个与 `vehicle-cove` 后端配套的原生微信小程序示例工程，首屏为停车场实时看板，包含车位状态、余位统计、订单列表和传感器告警。

## 导入运行

1. 使用微信开发者工具打开 `vehicle-cove-miniapp` 目录。
2. 在 `utils/config.js` 中将 `API_BASE_URL` 改为后端可访问地址。真机调试不能使用 `localhost`，需要使用局域网 IP 或 HTTPS 域名，并在小程序后台配置 request/socket 合法域名。
3. 开发阶段可以保留 `USE_MOCK_FALLBACK: true`，接口不可用时页面会显示演示数据；联调时将 `USE_MOCK_FALLBACK` 改为 `false`。
4. 后端业务接口使用 JWT。可在“我的”页面填写已有 JWT，或将 token 写入本地存储后再请求受保护接口。

## 已接入接口

- `GET /business/parkingSpot/list`
- `GET /business/parkingSpot/available/{garageId}`
- `GET /business/parkingOrder/list`
- `POST /login`
- WebSocket `/ws/parking`

后端未启动、未配置 token 或返回 401 时，默认按配置回退到演示数据，方便先查看页面布局。
