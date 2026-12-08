package cn.wolfcode.business.controller;

import cn.wolfcode.business.domain.BusSensor;
import cn.wolfcode.business.service.IBusSensorService;
import cn.wolfcode.common.core.controller.BaseController;
import cn.wolfcode.common.core.domain.AjaxResult;
import cn.wolfcode.common.core.page.TableDataInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/business/sensor")
public class BusSensorController extends BaseController {

    @Autowired
    private IBusSensorService busSensorService;

    @PreAuthorize("@ss.hasPermi('business:sensor:list')")
    @GetMapping("/list")
    public TableDataInfo list(BusSensor sensor) {
        startPage();
        List<BusSensor> list = busSensorService.selectSensorList(sensor);
        return getDataTable(list);
    }

    @PreAuthorize("@ss.hasPermi('business:sensor:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id) {
        return success(busSensorService.getById(id));
    }

    @PreAuthorize("@ss.hasPermi('business:sensor:add')")
    @PostMapping
    public AjaxResult add(@RequestBody BusSensor sensor) {
        return toAjax(busSensorService.save(sensor));
    }

    @PreAuthorize("@ss.hasPermi('business:sensor:edit')")
    @PutMapping
    public AjaxResult edit(@RequestBody BusSensor sensor) {
        return toAjax(busSensorService.updateById(sensor));
    }

    @PreAuthorize("@ss.hasPermi('business:sensor:remove')")
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids) {
        return toAjax(busSensorService.removeByIds(Arrays.asList(ids)));
    }
    @PreAuthorize("@ss.hasPermi('business:sensor:edit')")
    @PutMapping("/{id}/device")
    public AjaxResult bindDevice(@PathVariable Long id, @RequestBody DeviceBinding request) {
        busSensorService.bindDevice(id, request.getDeviceId());
        return success("设备绑定成功");
    }

    @lombok.Data
    public static class DeviceBinding { private Long deviceId; }
}