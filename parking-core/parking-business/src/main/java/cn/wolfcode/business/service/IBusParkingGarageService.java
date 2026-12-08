package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.BusParkingGarage;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

public interface IBusParkingGarageService extends IService<BusParkingGarage> {
    List<BusParkingGarage> selectGarageList(BusParkingGarage garage);
}
