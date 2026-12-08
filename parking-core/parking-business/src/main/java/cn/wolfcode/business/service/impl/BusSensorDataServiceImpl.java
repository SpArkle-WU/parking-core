package cn.wolfcode.business.service.impl;

import cn.wolfcode.business.domain.BusParkingSpot;
import cn.wolfcode.business.domain.BusSensor;
import cn.wolfcode.business.domain.BusSensorData;
import cn.wolfcode.business.mapper.BusSensorDataMapper;
import cn.wolfcode.business.mapper.BusSensorMapper;
import cn.wolfcode.business.service.IBusSensorDataService;
import cn.wolfcode.business.service.IBusParkingSpotService;
import cn.wolfcode.business.websocket.ParkingWebSocketServer;
import cn.wolfcode.business.constant.ParkingCacheConstants;
import cn.wolfcode.common.core.redis.RedisCache;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import cn.wolfcode.business.security.GarageScopedService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
@Transactional
public class BusSensorDataServiceImpl extends GarageScopedService<BusSensorDataMapper, BusSensorData>
        implements IBusSensorDataService {

    private static final Logger log = LoggerFactory.getLogger(BusSensorDataServiceImpl.class);

    @Autowired
    private BusSensorMapper busSensorMapper;

    @Autowired
    private BusSensorDataMapper busSensorDataMapper;

    @Autowired
    private IBusParkingSpotService busParkingSpotService;

    @Autowired
    private RedisCache redisCache;

    @Autowired
    private cn.wolfcode.business.service.AlarmEventService alarmEvents;

    @Override
    public List<BusSensorData> selectDataList(BusSensorData sensorData) {
        LambdaQueryWrapper<BusSensorData> wrapper = new LambdaQueryWrapper<>();
        if (sensorData.getSensorId() != null) {
            wrapper.eq(BusSensorData::getSensorId, sensorData.getSensorId());
        }
        if (sensorData.getGarageId() != null) {
            wrapper.eq(BusSensorData::getGarageId, sensorData.getGarageId());
        }
        if (sensorData.getSensorType() != null) {
            wrapper.eq(BusSensorData::getSensorType, sensorData.getSensorType());
        }
        if (sensorData.getAlarmLevel() != null) {
            wrapper.eq(BusSensorData::getAlarmLevel, sensorData.getAlarmLevel());
        }
        if (sensorData.getReportTime() != null) {
            wrapper.ge(BusSensorData::getReportTime, sensorData.getReportTime());
        }
        wrapper.orderByDesc(BusSensorData::getReportTime);
        return list(wrapper);
    }

    /**
     * 硬件传感器数据接入核心方法
     * ESP8266/ESP32通过HTTP POST上报传感器数据
     * 流程: 根据deviceCode查找传感器 -> 判断告警级别 -> 保存数据 -> 更新传感器状态 -> WebSocket推送告警
     */
    @Override
    public void receiveSensorData(String deviceCode, String dataValue, String extraData) {
        BusSensor sensor = busSensorMapper.lockByCode(deviceCode);

        if (sensor == null) {
            throw new IllegalArgumentException("传感器不存在");
        }

        String alarmLevel = evaluateAlarmLevel(sensor, dataValue);
        if (dataValue == null || dataValue.length() > 255) throw new IllegalArgumentException("采样值无效");
        if (BusSensor.TYPE_INFRARED.equals(sensor.getSensorType()) && !"0".equals(dataValue) && !"1".equals(dataValue)) {
            throw new IllegalArgumentException("红外采样仅支持 0 或 1");
        }

        BusSensorData sensorData = new BusSensorData();
        sensorData.setSensorId(sensor.getId());
        sensorData.setGarageId(sensor.getGarageId());
        sensorData.setSensorType(sensor.getSensorType());
        sensorData.setDataValue(dataValue);
        sensorData.setExtraData(extraData);
        sensorData.setAlarmLevel(alarmLevel);
        sensorData.setReportTime(new Date());
        sensorData.setCreateTime(new Date());
        busSensorDataMapper.insert(sensorData);
        boolean eventChanged = alarmEvents.record(sensor, dataValue, alarmLevel, sensorData.getReportTime());

        if (!BusSensor.STATUS_FAULT.equals(sensor.getStatus())) sensor.setStatus(BusSensor.STATUS_ONLINE);
        sensor.setLastReportTime(new Date());
        busSensorMapper.updateById(sensor);

        redisCache.setCacheObject(
                ParkingCacheConstants.SENSOR_ONLINE_KEY + sensor.getId(),
                System.currentTimeMillis(),
                5,
                java.util.concurrent.TimeUnit.MINUTES
        );

        if (eventChanged) {
            Map<String, Object> alarmData = new HashMap<>();
            alarmData.put("sensorId", sensor.getId());
            alarmData.put("sensorName", sensor.getSensorName());
            alarmData.put("sensorType", sensor.getSensorType());
            alarmData.put("location", sensor.getLocation());
            alarmData.put("dataValue", dataValue);
            alarmData.put("alarmLevel", alarmLevel);
            alarmData.put("status", BusSensorData.ALARM_NORMAL.equals(alarmLevel) ? "RECOVERED" : "ACTIVE");
            alarmData.put("garageId", sensor.getGarageId());
            alarmData.put("reportTime", sensorData.getReportTime());
            ParkingWebSocketServer.sendSensorAlarm(alarmData);
            log.warn("传感器告警: sensor={}, type={}, value={}, level={}",
                    sensor.getSensorName(), sensor.getSensorType(), dataValue, alarmLevel);
        }

        if (BusSensor.TYPE_INFRARED.equals(sensor.getSensorType()) && sensor.getSpotId() != null) {
            garageAccess.forHardware(sensor.getGarageId(), () -> handleInfraredSensorData(sensor, dataValue));
        }
    }

    /**
     * 红外对管数据处理: 检测车位占用状态
     * dataValue: "1"=有车(占用), "0"=无车(空闲)
     */
    private void handleInfraredSensorData(BusSensor sensor, String dataValue) {
        String spotStatus = "1".equals(dataValue)
                ? BusParkingSpot.STATUS_OCCUPIED
                : BusParkingSpot.STATUS_FREE;

        busParkingSpotService.updateSpotStatus(
                sensor.getSpotId(), spotStatus, null, "sensor_device");
    }

    /**
     * 根据传感器类型和阈值判断告警级别
     */
    private String evaluateAlarmLevel(BusSensor sensor, String dataValue) {
        if (dataValue == null) throw new IllegalArgumentException("采样值不能为空");
        if (BusSensor.TYPE_SMOKE.equals(sensor.getSensorType())
                && sensor.getThresholdAlarm() == null && sensor.getThresholdWarn() == null) {
            if (!"0".equals(dataValue) && !"1".equals(dataValue)) throw new IllegalArgumentException("烟雾采样仅支持 0 或 1");
            return "1".equals(dataValue) ? BusSensorData.ALARM_DANGER : BusSensorData.ALARM_NORMAL;
        }
        if (sensor.getThresholdAlarm() == null && sensor.getThresholdWarn() == null) {
            return BusSensorData.ALARM_NORMAL;
        }

        BigDecimal value;
        try {
            value = new BigDecimal(dataValue);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("阈值采样必须为数值");
        }

        if (sensor.getThresholdAlarm() != null
                && value.compareTo(sensor.getThresholdAlarm()) >= 0) {
            return BusSensorData.ALARM_EMERGENCY;
        }
        if (sensor.getThresholdWarn() != null
                && value.compareTo(sensor.getThresholdWarn()) >= 0) {
            return BusSensorData.ALARM_WARNING;
        }
        return BusSensorData.ALARM_NORMAL;
    }

    @Override
    public List<BusSensorData> selectAlarmList(Long garageId) {
        LambdaQueryWrapper<BusSensorData> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BusSensorData::getGarageId, garageId);
        wrapper.ne(BusSensorData::getAlarmLevel, BusSensorData.ALARM_NORMAL);
        wrapper.orderByDesc(BusSensorData::getReportTime);
        wrapper.last("LIMIT 100");
        return list(wrapper);
    }
}
