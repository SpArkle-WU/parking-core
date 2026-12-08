package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.BusSensor;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

public interface IBusSensorService extends IService<BusSensor> {
    List<BusSensor> selectSensorList(BusSensor sensor);
    BusSensor selectByDeviceCode(String deviceCode);
    void heartbeat(String deviceCode);
    void bindDevice(Long sensorId, Long deviceId);
}
