$headers = @{
  "X-Device-Code" = "IR-A002"
  "X-Device-Key" = "parking-demo-sensor-key-002"
}

Invoke-RestMethod `
  -Uri "http://localhost:8080/api/hardware/sensor/upload" `
  -Method Post `
  -Headers $headers `
  -ContentType "application/json" `
  -Body '{"value":"0","extra":"{\"occupied\":false}"}'

# value=0 表示车位空闲，应该触发：
#1. 传感器数据写入 bus_sensor_data；
#2. A002 车位状态更新；
#3. WebSocket 推送车位变化；
#4. 网页端和小程序实时刷新