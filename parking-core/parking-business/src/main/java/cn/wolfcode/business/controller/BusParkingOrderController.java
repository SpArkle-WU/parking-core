package cn.wolfcode.business.controller;

import cn.wolfcode.business.domain.BusParkingOrder;
import cn.wolfcode.business.service.IBusParkingOrderService;
import cn.wolfcode.business.util.ParkingFeeUtil;
import cn.wolfcode.common.core.controller.BaseController;
import cn.wolfcode.common.core.domain.AjaxResult;
import cn.wolfcode.common.core.page.TableDataInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/business/parkingOrder")
public class BusParkingOrderController extends BaseController {

    @Autowired
    private IBusParkingOrderService busParkingOrderService;

    @PreAuthorize("@ss.hasPermi('business:parkingOrder:list')")
    @GetMapping("/list")
    public TableDataInfo list(BusParkingOrder order) {
        startPage();
        List<BusParkingOrder> list = busParkingOrderService.selectOrderList(order);
        return getDataTable(list);
    }

    @PreAuthorize("@ss.hasPermi('business:parkingOrder:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id) {
        return success(busParkingOrderService.getById(id));
    }

    @PreAuthorize("@ss.hasPermi('business:parkingOrder:entry')")
    @PostMapping("/entry")
    public AjaxResult entry(@RequestParam Long spotId, @RequestParam String plateNo) {
        BusParkingOrder order = busParkingOrderService.createOrder(spotId, plateNo);
        return AjaxResult.success(order);
    }

    @PreAuthorize("@ss.hasPermi('business:parkingOrder:query')")
    @GetMapping("/calculate/{orderId}")
    public AjaxResult calculateFee(@PathVariable Long orderId) {
        ParkingFeeUtil.FeeResult result = busParkingOrderService.calculateExitFee(orderId);
        return AjaxResult.success(result);
    }

    @PreAuthorize("@ss.hasPermi('business:parkingOrder:settle')")
    @PutMapping("/exit/{orderId}")
    public AjaxResult exitAndSettle(@PathVariable Long orderId,
                                    @RequestParam(defaultValue = "1") String payType) {
        BusParkingOrder order = busParkingOrderService.exitAndSettle(orderId, payType);
        return AjaxResult.success(order);
    }
}
