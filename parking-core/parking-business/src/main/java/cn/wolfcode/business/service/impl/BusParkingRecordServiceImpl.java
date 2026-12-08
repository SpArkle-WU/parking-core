package cn.wolfcode.business.service.impl;

import cn.wolfcode.business.domain.BusParkingRecord;
import cn.wolfcode.business.mapper.BusParkingRecordMapper;
import cn.wolfcode.business.service.IBusParkingRecordService;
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
public class BusParkingRecordServiceImpl extends GarageScopedService<BusParkingRecordMapper, BusParkingRecord>
        implements IBusParkingRecordService {

    @Override
    public List<BusParkingRecord> selectRecordList(BusParkingRecord record) {
        LambdaQueryWrapper<BusParkingRecord> wrapper = new LambdaQueryWrapper<>();
        if (record.getGarageId() != null) {
            wrapper.eq(BusParkingRecord::getGarageId, record.getGarageId());
        }
        if (record.getSpotId() != null) {
            wrapper.eq(BusParkingRecord::getSpotId, record.getSpotId());
        }
        if (StringUtils.isNotEmpty(record.getPlateNo())) {
            wrapper.like(BusParkingRecord::getPlateNo, record.getPlateNo());
        }
        if (StringUtils.isNotEmpty(record.getRecordType())) {
            wrapper.eq(BusParkingRecord::getRecordType, record.getRecordType());
        }
        if (StringUtils.isNotEmpty(record.getSearchBeginTime())) {
            wrapper.ge(BusParkingRecord::getCaptureTime, record.getSearchBeginTime());
        }
        if (StringUtils.isNotEmpty(record.getSearchEndTime())) {
            wrapper.le(BusParkingRecord::getCaptureTime, record.getSearchEndTime() + " 23:59:59");
        }
        wrapper.orderByDesc(BusParkingRecord::getCaptureTime);
        return list(wrapper);
    }

    @Override
    public boolean save(BusParkingRecord record) {
        if (record.getCaptureTime() == null) {
            record.setCaptureTime(new Date());
        }
        if (StringUtils.isEmpty(record.getCreateBy())) {
            record.setCreateBy(SecurityUtils.getUsername());
        }
        if (record.getCreateTime() == null) {
            record.setCreateTime(new Date());
        }
        return super.save(record);
    }
}
