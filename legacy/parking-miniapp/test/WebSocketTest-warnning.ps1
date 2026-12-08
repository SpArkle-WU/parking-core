$headers = @{
  "X-Device-Code" = "SMOKE-B001"
  "X-Device-Key" = "parking-demo-sensor-key-003"
}

Invoke-RestMethod `
  -Uri "http://localhost:8080/api/hardware/sensor/upload" `
  -Method Post `
  -Headers $headers `
  -ContentType "application/json" `
  -Body '{"value":"60","extra":"{\"unit\":\"ppm\"}"}'

#测试告警