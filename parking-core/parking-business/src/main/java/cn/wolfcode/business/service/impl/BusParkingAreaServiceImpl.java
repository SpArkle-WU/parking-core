package cn.wolfcode.business.service.impl;

import cn.wolfcode.business.domain.BusParkingArea;
import cn.wolfcode.business.mapper.BusParkingAreaMapper;
import cn.wolfcode.business.service.IBusParkingAreaService;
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
public class BusParkingAreaServiceImpl extends GarageScopedService<BusParkingAreaMapper, BusParkingArea>
        implements IBusParkingAreaService {

    @Override
    public List<BusParkingArea> selectAreaList(BusParkingArea area) {
        LambdaQueryWrapper<BusParkingArea> wrapper = new LambdaQueryWrapper<>();
        if (area.getGarageId() != null) {
            wrapper.eq(BusParkingArea::getGarageId, area.getGarageId());
        }
        if (StringUtils.isNotEmpty(area.getAreaName())) {
            wrapper.like(BusParkingArea::getAreaName, area.getAreaName());
        }
        if (StringUtils.isNotEmpty(area.getAreaCode())) {
            wrapper.eq(BusParkingArea::getAreaCode, area.getAreaCode());
        }
        wrapper.orderByAsc(BusParkingArea::getFloor);
        wrapper.orderByAsc(BusParkingArea::getAreaCode);
        return list(wrapper);
    }

    @Override
    public boolean save(BusParkingArea area) {
        if (area.getCreateBy() == null) {
            area.setCreateBy(SecurityUtils.getUsername());
        }
        if (area.getCreateTime() == null) {
            area.setCreateTime(new Date());
        }
        return super.save(area);
    }

    @Override
    public boolean updateById(BusParkingArea area) {
        area.setUpdateBy(SecurityUtils.getUsername());
        area.setUpdateTime(new Date());
        return super.updateById(area);
    }
}
