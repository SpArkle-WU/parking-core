package cn.wolfcode.business.controller;

import cn.wolfcode.business.domain.BusDevice;
import cn.wolfcode.business.service.IBusDeviceService;
import cn.wolfcode.common.core.controller.BaseController;
import cn.wolfcode.common.core.domain.AjaxResult;
import cn.wolfcode.common.core.page.TableDataInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/business/device")
public class BusDeviceController extends BaseController {

    @Autowired
    private IBusDeviceService busDeviceService;

    @PreAuthorize("@ss.hasPermi('business:device:list')")
    @GetMapping("/list")
    public TableDataInfo list(BusDevice device) {
        startPage();
        List<BusDevice> list = busDeviceService.selectDeviceList(device);
        return getDataTable(list);
    }

    @PreAuthorize("@ss.hasPermi('business:device:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id) {
        return success(busDeviceService.getById(id));
    }

    @PreAuthorize("@ss.hasPermi('business:device:add')")
    @PostMapping
    public AjaxResult add(@RequestBody BusDevice device) {
        return toAjax(busDeviceService.save(device));
    }

    @PreAuthorize("@ss.hasPermi('business:device:edit')")
    @PutMapping
    public AjaxResult edit(@RequestBody BusDevice device) {
        return toAjax(busDeviceService.updateById(device));
    }

    @PreAuthorize("@ss.hasPermi('business:device:remove')")
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids) {
        return toAjax(busDeviceService.removeByIds(Arrays.asList(ids)));
    }
}
