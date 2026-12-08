package cn.wolfcode.business.service.impl;

import cn.wolfcode.business.domain.*;
import cn.wolfcode.business.mapper.*;
import cn.wolfcode.business.service.IBusBillingRuleService;
import cn.wolfcode.business.service.IBusParkingOrderService;
import cn.wolfcode.business.service.IBusParkingSpotService;
import cn.wolfcode.business.util.ParkingFeeUtil;
import cn.wolfcode.common.utils.SecurityUtils;
import cn.wolfcode.common.utils.StringUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import cn.wolfcode.business.security.GarageScopedService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
@Transactional
public class BusParkingOrderServiceImpl extends GarageScopedService<BusParkingOrderMapper, BusParkingOrder>
        implements IBusParkingOrderService {

    @Autowired
    private BusParkingOrderMapper busParkingOrderMapper;
    @Autowired
    private BusParkingSpotMapper busParkingSpotMapper;
    @Autowired
    private IBusBillingRuleService busBillingRuleService;
    @Autowired
    private IBusParkingSpotService busParkingSpotService;

    @Override
    public List<BusParkingOrder> selectOrderList(BusParkingOrder order) {
        LambdaQueryWrapper<BusParkingOrder> wrapper = new LambdaQueryWrapper<>();
        if (order.getGarageId() != null) {
            wrapper.eq(BusParkingOrder::getGarageId, order.getGarageId());
        }
        if (order.getSpotId() != null) {
            wrapper.eq(BusParkingOrder::getSpotId, order.getSpotId());
        }
        if (StringUtils.isNotEmpty(order.getPlateNo())) {
            wrapper.like(BusParkingOrder::getPlateNo, order.getPlateNo());
        }
        if (StringUtils.isNotEmpty(order.getOrderNo())) {
            wrapper.like(BusParkingOrder::getOrderNo, order.getOrderNo());
        }
        if (StringUtils.isNotEmpty(order.getStatus())) {
            wrapper.eq(BusParkingOrder::getStatus, order.getStatus());
        }
        if (StringUtils.isNotEmpty(order.getPayStatus())) {
            wrapper.eq(BusParkingOrder::getPayStatus, order.getPayStatus());
        }
        if (StringUtils.isNotEmpty(order.getSearchBeginTime())) {
            wrapper.ge(BusParkingOrder::getEntryTime, order.getSearchBeginTime());
        }
        if (StringUtils.isNotEmpty(order.getSearchEndTime())) {
            wrapper.le(BusParkingOrder::getEntryTime, order.getSearchEndTime() + " 23:59:59");
        }
        wrapper.orderByDesc(BusParkingOrder::getEntryTime);
        return list(wrapper);
    }

    @Override
    public BusParkingOrder createOrder(Long spotId, String plateNo) {
        BusParkingSpot spot = busParkingSpotMapper.selectById(spotId);
        if (spot == null) {
            throw new RuntimeException("车位不存在");
        }
        garageAccess.require(spot.getGarageId());
        if (!BusParkingSpot.STATUS_FREE.equals(spot.getStatus())
                && !BusParkingSpot.STATUS_RESERVED.equals(spot.getStatus())) {
            throw new RuntimeException("车位当前不可用,状态: " + spot.getStatus());
        }

        BusParkingOrder order = new BusParkingOrder();
        order.setOrderNo(ParkingFeeUtil.generateOrderNo());
        order.setGarageId(spot.getGarageId());
        order.setSpotId(spotId);
        order.setPlateNo(plateNo);
        order.setEntryTime(new Date());
        order.setTotalFee(BigDecimal.ZERO);
        order.setPaidFee(BigDecimal.ZERO);
        order.setPayStatus(BusParkingOrder.PAY_UNPAID);
        order.setStatus(BusParkingOrder.STATUS_ACTIVE);
        order.setCreateBy(SecurityUtils.getUsername());
        order.setCreateTime(new Date());

        BusBillingRule rule = busBillingRuleService.getActiveRuleBySpotType(
                spot.getGarageId(), spot.getSpotType());
        if (rule != null) {
            order.setRuleId(rule.getId());
        }

        busParkingOrderMapper.insert(order);

        busParkingSpotService.updateSpotStatus(
                spot.getId(), BusParkingSpot.STATUS_OCCUPIED, plateNo, SecurityUtils.getUsername());

        return order;
    }

    @Override
    public ParkingFeeUtil.FeeResult calculateExitFee(Long orderId) {
        BusParkingOrder order = getById(orderId);
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        if (!BusParkingOrder.STATUS_ACTIVE.equals(order.getStatus())) {
            throw new RuntimeException("非进行中订单无法计费");
        }

        BusBillingRule rule = null;
        if (order.getRuleId() != null) {
            rule = busBillingRuleService.getById(order.getRuleId());
        }
        if (rule == null) {
            BusParkingSpot spot = busParkingSpotMapper.selectById(order.getSpotId());
            rule = busBillingRuleService.getActiveRuleBySpotType(
                    order.getGarageId(), spot != null ? spot.getSpotType() : BusParkingSpot.SPOT_TYPE_NORMAL);
        }
        if (rule == null) {
            throw new RuntimeException("未找到计费规则");
        }

        Date exitTime = new Date();
        return ParkingFeeUtil.calculateFee(order.getEntryTime(), exitTime, rule);
    }

    @Override
    public BusParkingOrder exitAndSettle(Long orderId, String payType) {
        BusParkingOrder order = getById(orderId);
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        if (!BusParkingOrder.STATUS_ACTIVE.equals(order.getStatus())) {
            throw new RuntimeException("非进行中订单无法结算");
        }

        ParkingFeeUtil.FeeResult feeResult = calculateExitFee(orderId);

        order.setExitTime(new Date());
        order.setParkingDuration(feeResult.getTotalMinutes());
        order.setTotalFee(feeResult.getFee());
        order.setPaidFee(feeResult.getFee());
        order.setPayStatus(BusParkingOrder.PAY_PAID);
        order.setPayTime(new Date());
        order.setPayType(payType);
        order.setStatus(BusParkingOrder.STATUS_COMPLETED);
        order.setUpdateBy(SecurityUtils.getUsername());
        order.setUpdateTime(new Date());
        order.setRemark(feeResult.getDetail());
        busParkingOrderMapper.updateById(order);

        busParkingSpotService.updateSpotStatus(
                order.getSpotId(), BusParkingSpot.STATUS_FREE, null, SecurityUtils.getUsername());

        return order;
    }
}
