package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.BusParkingArea;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

public interface IBusParkingAreaService extends IService<BusParkingArea> {
    List<BusParkingArea> selectAreaList(BusParkingArea area);
}
