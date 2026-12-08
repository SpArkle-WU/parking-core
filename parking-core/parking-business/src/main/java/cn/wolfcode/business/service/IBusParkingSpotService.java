package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.BusParkingSpot;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;
import java.util.Map;

public interface IBusParkingSpotService extends IService<BusParkingSpot> {

    List<BusParkingSpot> selectSpotList(BusParkingSpot spot);

    Map<String, Object> getGarageAvailableCount(Long garageId);

    void updateSpotStatus(Long spotId, String status, String plateNo);

    /**
     * Updates a spot from a trusted system integration such as a sensor or an order.
     */
    void updateSpotStatus(Long spotId, String status, String plateNo, String operator);
}
