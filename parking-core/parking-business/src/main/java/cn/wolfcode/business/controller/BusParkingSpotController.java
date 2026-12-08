package cn.wolfcode.business.controller;

import cn.wolfcode.business.domain.BusParkingSpot;
import cn.wolfcode.business.service.IBusParkingSpotService;
import cn.wolfcode.common.core.controller.BaseController;
import cn.wolfcode.common.core.domain.AjaxResult;
import cn.wolfcode.common.core.page.TableDataInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/business/parkingSpot")
public class BusParkingSpotController extends BaseController {

    @Autowired
    private IBusParkingSpotService busParkingSpotService;

    @PreAuthorize("@ss.hasPermi('business:parkingSpot:list')")
    @GetMapping("/list")
    public TableDataInfo list(BusParkingSpot spot) {
        startPage();
        List<BusParkingSpot> list = busParkingSpotService.selectSpotList(spot);
        return getDataTable(list);
    }

    @PreAuthorize("@ss.hasPermi('business:parkingSpot:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id) {
        return success(busParkingSpotService.getById(id));
    }

    @PreAuthorize("@ss.hasPermi('business:parkingSpot:add')")
    @PostMapping
    public AjaxResult add(@RequestBody BusParkingSpot spot) {
        return toAjax(busParkingSpotService.save(spot));
    }

    @PreAuthorize("@ss.hasPermi('business:parkingSpot:edit')")
    @PutMapping
    public AjaxResult edit(@RequestBody BusParkingSpot spot) {
        return toAjax(busParkingSpotService.updateById(spot));
    }

    @PreAuthorize("@ss.hasPermi('business:parkingSpot:remove')")
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids) {
        return toAjax(busParkingSpotService.removeByIds(Arrays.asList(ids)));
    }

    @PreAuthorize("@ss.hasPermi('business:parkingSpot:list')")
    @GetMapping("/available/{garageId}")
    public AjaxResult getAvailableCount(@PathVariable Long garageId) {
        Map<String, Object> data = busParkingSpotService.getGarageAvailableCount(garageId);
        return AjaxResult.success(data);
    }

    @PreAuthorize("@ss.hasPermi('business:parkingSpot:status')")
    @PutMapping("/status")
    public AjaxResult updateStatus(@RequestParam Long spotId,
                                   @RequestParam String status,
                                   @RequestParam(required = false) String plateNo) {
        busParkingSpotService.updateSpotStatus(spotId, status, plateNo);
        return AjaxResult.success("车位状态更新成功");
    }
}
