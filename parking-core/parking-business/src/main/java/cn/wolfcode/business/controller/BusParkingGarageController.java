package cn.wolfcode.business.controller;

import cn.wolfcode.business.domain.BusParkingGarage;
import cn.wolfcode.business.service.IBusParkingGarageService;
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
@RequestMapping("/business/parkingGarage")
public class BusParkingGarageController extends BaseController {

    @Autowired
    private IBusParkingGarageService busParkingGarageService;

    @PreAuthorize("@ss.hasPermi('business:parkingGarage:list')")
    @GetMapping("/list")
    public TableDataInfo list(BusParkingGarage garage) {
        startPage();
        return getDataTable(busParkingGarageService.selectGarageList(garage));
    }

    @PreAuthorize("@ss.hasPermi('business:parkingGarage:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id) {
        return success(busParkingGarageService.getById(id));
    }

    @PreAuthorize("@ss.hasPermi('business:parkingGarage:add')")
    @PostMapping
    public AjaxResult add(@RequestBody BusParkingGarage garage) {
        return toAjax(busParkingGarageService.save(garage));
    }

    @PreAuthorize("@ss.hasPermi('business:parkingGarage:edit')")
    @PutMapping
    public AjaxResult edit(@RequestBody BusParkingGarage garage) {
        return toAjax(busParkingGarageService.updateById(garage));
    }

    @PreAuthorize("@ss.hasPermi('business:parkingGarage:remove')")
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids) {
        return toAjax(busParkingGarageService.removeByIds(Arrays.asList(ids)));
    }
}
