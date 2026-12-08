package cn.wolfcode.business.controller;

import cn.wolfcode.business.domain.BusSensor;
import cn.wolfcode.business.service.IBusSensorDataService;
import cn.wolfcode.business.service.IBusSensorService;
import cn.wolfcode.common.core.domain.AjaxResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 硬件接入控制器
 * 供ESP8266/ESP32等物联网设备通过HTTP POST上报传感器数据
 * 不需要JWT认证,使用设备API Key鉴权
 *
 * 硬件端调用示例(ESP8266 Arduino):
 *   HTTP POST /api/hardware/sensor/upload
 *   Header:  X-Device-Code: SENSOR_MAC_ADDR
 *   Header:  X-Device-Key: sensor api_key
 *   Body:    {"value":"25.6","extra":"{\"temp\":25.6,\"humi\":60}"}
 *
 * 红外对管车位检测示例:
 *   value="1" 表示有车占用, value="0" 表示无车空闲
 */
@RestController
@RequestMapping("/api/hardware")
public class HardwareApiController {

    private static final Logger log = LoggerFactory.getLogger(HardwareApiController.class);

    @Autowired
    private IBusSensorDataService busSensorDataService;

    @Autowired
    private IBusSensorService busSensorService;

    /**
     * 传感器数据上报接口
     * 硬件设备通过此接口上报实时采集数据
     */
    @PostMapping("/sensor/upload")
    public AjaxResult uploadSensorData(
            @RequestHeader(value = "X-Device-Code", required = false) String deviceCode,
            @RequestHeader(value = "X-Device-Key", required = false) String deviceKey,
            @RequestBody Map<String, String> payload) {

        if (!authenticateDevice(deviceCode, deviceKey)) {
            return AjaxResult.error("设备认证失败");
        }

        String dataValue = payload.get("value");
        String extraData = payload.get("extra");

        if (dataValue == null) {
            return AjaxResult.error("数据值不能为空");
        }

        log.info("收到传感器数据: deviceCode={}, value={}", deviceCode, dataValue);

        try {
            busSensorDataService.receiveSensorData(deviceCode, dataValue, extraData);
            return AjaxResult.success("数据上报成功");
        } catch (Exception e) {
            log.error("传感器数据处理失败: deviceCode={}", deviceCode, e);
            return AjaxResult.error("数据处理失败: " + e.getMessage());
        }
    }

    /**
     * 批量传感器数据上报
     */
    @PostMapping("/sensor/batchUpload")
    public AjaxResult batchUpload(
            @RequestHeader(value = "X-Device-Code", required = false) String deviceCode,
            @RequestHeader(value = "X-Device-Key", required = false) String deviceKey,
            @RequestBody Map<String, Object> payload) {

        if (!authenticateDevice(deviceCode, deviceKey)) {
            return AjaxResult.error("设备认证失败");
        }

        Object values = payload.get("values");
        if (values instanceof java.util.List) {
            @SuppressWarnings("unchecked")
            java.util.List<Map<String, String>> dataList = (java.util.List<Map<String, String>>) values;
            int successCount = 0;
            for (Map<String, String> data : dataList) {
                try {
                    if (data.get("value") == null) {
                        continue;
                    }
                    busSensorDataService.receiveSensorData(
                            deviceCode,
                            data.get("value"),
                            data.get("extra"));
                    successCount++;
                } catch (Exception e) {
                    log.error("批量数据处理失败: {}", e.getMessage());
                }
            }
            return AjaxResult.success("批量数据上报完成,成功" + successCount + "条,共" + dataList.size() + "条");
        }
        return AjaxResult.error("数据格式错误");
    }

    /**
     * 设备心跳检测
     */
    @GetMapping("/heartbeat")
    public AjaxResult heartbeat(@RequestHeader(value = "X-Device-Code", required = false) String deviceCode,
                                @RequestHeader(value = "X-Device-Key", required = false) String deviceKey) {
        if (!authenticateDevice(deviceCode, deviceKey)) {
            return AjaxResult.error("设备认证失败");
        }
        log.debug("设备心跳: {}", deviceCode);
        busSensorService.heartbeat(deviceCode);
        return AjaxResult.success("OK");
    }

    private boolean authenticateDevice(String deviceCode, String deviceKey) {
        if (deviceCode == null || deviceCode.trim().isEmpty()
                || deviceKey == null || deviceKey.trim().isEmpty()) {
            return false;
        }
        BusSensor sensor = busSensorService.selectByDeviceCode(deviceCode);
        return sensor != null && deviceKey.equals(sensor.getApiKey());
    }
}
