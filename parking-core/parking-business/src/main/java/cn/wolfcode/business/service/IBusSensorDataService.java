package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.BusSensorData;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

public interface IBusSensorDataService extends IService<BusSensorData> {
    List<BusSensorData> selectDataList(BusSensorData sensorData);
    void receiveSensorData(String deviceCode, String dataValue, String extraData);
    List<BusSensorData> selectAlarmList(Long garageId);
}
