package cn.wolfcode.business.controller;

import cn.wolfcode.business.domain.BusParkingArea;
import cn.wolfcode.business.service.IBusParkingAreaService;
import cn.wolfcode.common.core.controller.BaseController;
import cn.wolfcode.common.core.domain.AjaxResult;
import cn.wolfcode.common.core.page.TableDataInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;

@RestController
@RequestMapping("/business/parkingArea")
public class BusParkingAreaController extends BaseController {

    @Autowired
    private IBusParkingAreaService busParkingAreaService;

    @PreAuthorize("@ss.hasPermi('business:parkingArea:list')")
    @GetMapping("/list")
    public TableDataInfo list(BusParkingArea area) {
        startPage();
        return getDataTable(busParkingAreaService.selectAreaList(area));
    }

    @PreAuthorize("@ss.hasPermi('business:parkingArea:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id) {
        return success(busParkingAreaService.getById(id));
    }

    @PreAuthorize("@ss.hasPermi('business:parkingArea:add')")
    @PostMapping
    public AjaxResult add(@RequestBody BusParkingArea area) {
        return toAjax(busParkingAreaService.save(area));
    }

    @PreAuthorize("@ss.hasPermi('business:parkingArea:edit')")
    @PutMapping
    public AjaxResult edit(@RequestBody BusParkingArea area) {
        return toAjax(busParkingAreaService.updateById(area));
    }

    @PreAuthorize("@ss.hasPermi('business:parkingArea:remove')")
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids) {
        return toAjax(busParkingAreaService.removeByIds(Arrays.asList(ids)));
    }
}
