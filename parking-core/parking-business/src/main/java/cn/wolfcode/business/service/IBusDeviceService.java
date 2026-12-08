package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.BusDevice;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

public interface IBusDeviceService extends IService<BusDevice> {
    List<BusDevice> selectDeviceList(BusDevice device);
}
