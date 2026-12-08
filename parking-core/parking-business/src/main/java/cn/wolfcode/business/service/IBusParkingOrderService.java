package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.BusParkingOrder;
import cn.wolfcode.business.util.ParkingFeeUtil;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

public interface IBusParkingOrderService extends IService<BusParkingOrder> {
    List<BusParkingOrder> selectOrderList(BusParkingOrder order);
    BusParkingOrder createOrder(Long spotId, String plateNo);
    ParkingFeeUtil.FeeResult calculateExitFee(Long orderId);
    BusParkingOrder exitAndSettle(Long orderId, String payType);
}
