package cn.wolfcode.business.service.impl;

import cn.wolfcode.business.domain.BusDevice;
import cn.wolfcode.business.mapper.BusDeviceMapper;
import cn.wolfcode.business.service.IBusDeviceService;
import cn.wolfcode.common.utils.SecurityUtils;
import cn.wolfcode.common.utils.StringUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import cn.wolfcode.business.security.GarageScopedService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;

@Service
@Transactional
public class BusDeviceServiceImpl extends GarageScopedService<BusDeviceMapper, BusDevice>
        implements IBusDeviceService {

    @Override
    public List<BusDevice> selectDeviceList(BusDevice device) {
        LambdaQueryWrapper<BusDevice> wrapper = new LambdaQueryWrapper<>();
        if (device.getGarageId() != null) {
            wrapper.eq(BusDevice::getGarageId, device.getGarageId());
        }
        if (StringUtils.isNotEmpty(device.getDeviceType())) {
            wrapper.eq(BusDevice::getDeviceType, device.getDeviceType());
        }
        if (StringUtils.isNotEmpty(device.getDeviceName())) {
            wrapper.like(BusDevice::getDeviceName, device.getDeviceName());
        }
        if (StringUtils.isNotEmpty(device.getStatus())) {
            wrapper.eq(BusDevice::getStatus, device.getStatus());
        }
        wrapper.orderByDesc(BusDevice::getCreateTime);
        return list(wrapper);
    }

    @Override
    public boolean save(BusDevice device) {
        if (device.getStatus() == null) {
            device.setStatus(BusDevice.STATUS_NORMAL);
        }
        if (device.getCreateBy() == null) {
            device.setCreateBy(SecurityUtils.getUsername());
        }
        if (device.getCreateTime() == null) {
            device.setCreateTime(new Date());
        }
        return super.save(device);
    }

    @Override
    public boolean updateById(BusDevice device) {
        device.setUpdateBy(SecurityUtils.getUsername());
        device.setUpdateTime(new Date());
        return super.updateById(device);
    }
}
