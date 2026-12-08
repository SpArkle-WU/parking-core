package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.BusParkingRecord;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

public interface IBusParkingRecordService extends IService<BusParkingRecord> {
    List<BusParkingRecord> selectRecordList(BusParkingRecord record);
}
