package cn.wolfcode.business.security;

import cn.wolfcode.business.domain.*;
import cn.wolfcode.business.mapper.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Component;
import java.util.Objects;

@Component
public class AssetIntegrity {
    private final BusParkingGarageMapper garages;
    private final BusParkingAreaMapper areas;
    private final BusParkingSpotMapper spots;
    private final BusDeviceMapper devices;
    private final BusSensorMapper sensors;
    private final AlarmEventMapper alarms;

    public AssetIntegrity(BusParkingGarageMapper garages, BusParkingAreaMapper areas,
                          BusParkingSpotMapper spots, BusDeviceMapper devices,
                          BusSensorMapper sensors, AlarmEventMapper alarms) {
        this.garages=garages; this.areas=areas; this.spots=spots;
        this.devices=devices; this.sensors=sensors; this.alarms=alarms;
    }

    private Long value(Object entity, Object previous, String name) {
        BeanWrapperImpl bean = new BeanWrapperImpl(entity);
        if (!bean.isReadableProperty(name)) return null;
        Long result = (Long) bean.getPropertyValue(name);
        return result != null || previous == null ? result : (Long) new BeanWrapperImpl(previous).getPropertyValue(name);
    }

    public void validate(Object entity, Object previous) {
        if (entity instanceof BusParkingGarage) return;
        Long garageId = value(entity, previous, "garageId");
        if (garageId == null || garages.selectById(garageId) == null) throw new IllegalArgumentException("车库不存在");
        Long areaId = value(entity, previous, "areaId");
        if (areaId != null) {
            BusParkingArea area = areas.selectById(areaId);
            if (area == null || !garageId.equals(area.getGarageId())) throw new IllegalArgumentException("区域不属于该车库");
        }
        Long spotId = value(entity, previous, "spotId");
        if (spotId != null) {
            BusParkingSpot spot = spots.selectById(spotId);
            if (spot == null || !garageId.equals(spot.getGarageId())
                    || (areaId != null && !areaId.equals(spot.getAreaId()))) throw new IllegalArgumentException("车位不属于该车库或区域");
        }
        Long deviceId = value(entity, previous, "deviceId");
        if (deviceId != null) {
            BusDevice device = devices.selectById(deviceId);
            if (device == null || !garageId.equals(device.getGarageId())
                    || (areaId != null && !areaId.equals(device.getAreaId()))) throw new IllegalArgumentException("设备不属于该车库或区域");
        }
        if (entity instanceof BusSensor && previous != null
                && !Objects.equals(deviceId, ((BusSensor) previous).getDeviceId())) {
            Long id = ((BusSensor) previous).getId();
            if (alarms.selectCount(new LambdaQueryWrapper<AlarmEvent>().eq(AlarmEvent::getSensorId, id)
                    .eq(AlarmEvent::getStatus, "ACTIVE")) > 0) throw new IllegalArgumentException("活动告警处理完成前不可重新绑定设备");
        }
        if (entity instanceof BusDevice && previous != null && !Objects.equals(areaId, ((BusDevice) previous).getAreaId())) {
            if (sensors.selectCount(new LambdaQueryWrapper<BusSensor>().eq(BusSensor::getDeviceId, ((BusDevice) previous).getId())) > 0) {
                throw new IllegalArgumentException("设备已关联传感器，不可直接调整区域");
            }
        }
    }

    public void beforeDelete(Object entity) {
        if (entity instanceof BusDevice && sensors.selectCount(new LambdaQueryWrapper<BusSensor>()
                .eq(BusSensor::getDeviceId, ((BusDevice) entity).getId())) > 0) {
            throw new IllegalArgumentException("请先解除设备与传感器的关联");
        }
        if (entity instanceof BusParkingArea) {
            Long id = ((BusParkingArea) entity).getId();
            if (devices.selectCount(new LambdaQueryWrapper<BusDevice>().eq(BusDevice::getAreaId, id)) > 0
                    || sensors.selectCount(new LambdaQueryWrapper<BusSensor>().eq(BusSensor::getAreaId, id)) > 0
                    || spots.selectCount(new LambdaQueryWrapper<BusParkingSpot>().eq(BusParkingSpot::getAreaId, id)) > 0) {
                throw new IllegalArgumentException("区域仍关联设备、传感器或车位");
            }
        }
    }
}
