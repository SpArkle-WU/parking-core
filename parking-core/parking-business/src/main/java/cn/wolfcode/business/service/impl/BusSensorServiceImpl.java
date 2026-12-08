package cn.wolfcode.business.service.impl;

import cn.wolfcode.business.domain.BusSensor;
import cn.wolfcode.business.mapper.BusSensorMapper;
import cn.wolfcode.business.service.IBusSensorService;
import cn.wolfcode.common.utils.SecurityUtils;
import cn.wolfcode.common.utils.StringUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import cn.wolfcode.business.security.GarageScopedService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class BusSensorServiceImpl extends GarageScopedService<BusSensorMapper, BusSensor>
        implements IBusSensorService {

    @org.springframework.beans.factory.annotation.Autowired
    private cn.wolfcode.business.security.AssetIntegrity integrity;
    @org.springframework.beans.factory.annotation.Autowired
    private cn.wolfcode.business.mapper.AlarmEventMapper alarms;

    @Override
    public void bindDevice(Long sensorId, Long deviceId) {
        BusSensor sensor = baseMapper.lockById(sensorId);
        if (sensor == null) throw new IllegalArgumentException("传感器不存在");
        garageAccess.require(sensor.getGarageId());
        if (java.util.Objects.equals(sensor.getDeviceId(), deviceId)) return;
        if (alarms.selectCount(new LambdaQueryWrapper<cn.wolfcode.business.domain.AlarmEvent>()
                .eq(cn.wolfcode.business.domain.AlarmEvent::getSensorId, sensorId)
                .eq(cn.wolfcode.business.domain.AlarmEvent::getStatus, "ACTIVE")) > 0) {
            throw new IllegalArgumentException("活动告警处理完成前不可重新绑定设备");
        }
        sensor.setDeviceId(deviceId);
        integrity.validate(sensor, null);
        baseMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<BusSensor>()
                .eq(BusSensor::getId, sensorId).set(BusSensor::getDeviceId, deviceId)
                .set(BusSensor::getUpdateBy, SecurityUtils.getUsername()).set(BusSensor::getUpdateTime, new Date()));
    }

    @Override
    public List<BusSensor> selectSensorList(BusSensor sensor) {
        LambdaQueryWrapper<BusSensor> wrapper = new LambdaQueryWrapper<>();
        if (sensor.getGarageId() != null) {
            wrapper.eq(BusSensor::getGarageId, sensor.getGarageId());
        }
        if (sensor.getAreaId() != null) {
            wrapper.eq(BusSensor::getAreaId, sensor.getAreaId());
        }
        if (StringUtils.isNotEmpty(sensor.getSensorType())) {
            wrapper.eq(BusSensor::getSensorType, sensor.getSensorType());
        }
        if (StringUtils.isNotEmpty(sensor.getSensorName())) {
            wrapper.like(BusSensor::getSensorName, sensor.getSensorName());
        }
        if (StringUtils.isNotEmpty(sensor.getStatus())) {
            wrapper.eq(BusSensor::getStatus, sensor.getStatus());
        }
        if (StringUtils.isNotEmpty(sensor.getDeviceCode())) {
            wrapper.eq(BusSensor::getDeviceCode, sensor.getDeviceCode());
        }
        wrapper.orderByDesc(BusSensor::getCreateTime);
        return list(wrapper);
    }

    @Override
    public BusSensor selectByDeviceCode(String deviceCode) {
        LambdaQueryWrapper<BusSensor> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BusSensor::getDeviceCode, deviceCode);
        return baseMapper.selectOne(wrapper);
    }

    @Override
    public boolean save(BusSensor sensor) {
        if (sensor.getApiKey() == null || sensor.getApiKey().isEmpty()) {
            sensor.setApiKey(UUID.randomUUID().toString().replace("-", ""));
        }
        if (sensor.getStatus() == null) {
            sensor.setStatus(BusSensor.STATUS_OFFLINE);
        }
        if (sensor.getCreateBy() == null) {
            sensor.setCreateBy(SecurityUtils.getUsername());
        }
        if (sensor.getCreateTime() == null) {
            sensor.setCreateTime(new Date());
        }
        return super.save(sensor);
    }

    @Override
    public boolean updateById(BusSensor sensor) {
        baseMapper.lockById(sensor.getId());
        sensor.setUpdateBy(SecurityUtils.getUsername());
        sensor.setUpdateTime(new Date());
        return super.updateById(sensor);
    }

    @Override
    public void heartbeat(String deviceCode) {
        BusSensor sensor = baseMapper.lockByCode(deviceCode);
        if (sensor == null) throw new IllegalArgumentException("传感器不存在");
        sensor.setLastReportTime(new Date());
        if (!BusSensor.STATUS_FAULT.equals(sensor.getStatus())) sensor.setStatus(BusSensor.STATUS_ONLINE);
        baseMapper.updateById(sensor);
    }
}
