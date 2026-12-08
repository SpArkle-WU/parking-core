package cn.wolfcode.business.service.impl;

import cn.wolfcode.business.domain.BusParkingGarage;
import cn.wolfcode.business.mapper.BusParkingGarageMapper;
import cn.wolfcode.business.service.IBusParkingGarageService;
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
public class BusParkingGarageServiceImpl extends GarageScopedService<BusParkingGarageMapper, BusParkingGarage>
        implements IBusParkingGarageService {

    @Override
    public List<BusParkingGarage> selectGarageList(BusParkingGarage garage) {
        LambdaQueryWrapper<BusParkingGarage> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.isNotEmpty(garage.getGarageName())) {
            wrapper.like(BusParkingGarage::getGarageName, garage.getGarageName());
        }
        if (StringUtils.isNotEmpty(garage.getStatus())) {
            wrapper.eq(BusParkingGarage::getStatus, garage.getStatus());
        }
        if (StringUtils.isNotEmpty(garage.getAddress())) {
            wrapper.like(BusParkingGarage::getAddress, garage.getAddress());
        }
        wrapper.orderByDesc(BusParkingGarage::getCreateTime);
        return list(wrapper);
    }

    @Override
    public boolean save(BusParkingGarage garage) {
        if (garage.getStatus() == null) {
            garage.setStatus(BusParkingGarage.STATUS_NORMAL);
        }
        if (garage.getCreateBy() == null) {
            garage.setCreateBy(SecurityUtils.getUsername());
        }
        if (garage.getCreateTime() == null) {
            garage.setCreateTime(new Date());
        }
        return super.save(garage);
    }

    @Override
    public boolean updateById(BusParkingGarage garage) {
        garage.setUpdateBy(SecurityUtils.getUsername());
        garage.setUpdateTime(new Date());
        return super.updateById(garage);
    }
}
