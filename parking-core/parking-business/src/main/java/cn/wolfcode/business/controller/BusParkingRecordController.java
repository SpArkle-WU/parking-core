package cn.wolfcode.business.controller;

import cn.wolfcode.business.domain.BusParkingRecord;
import cn.wolfcode.business.service.IBusParkingRecordService;
import cn.wolfcode.common.core.controller.BaseController;
import cn.wolfcode.common.core.domain.AjaxResult;
import cn.wolfcode.common.core.page.TableDataInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;

@RestController
@RequestMapping("/business/parkingRecord")
public class BusParkingRecordController extends BaseController {

    @Autowired
    private IBusParkingRecordService busParkingRecordService;

    @PreAuthorize("@ss.hasPermi('business:parkingRecord:list')")
    @GetMapping("/list")
    public TableDataInfo list(BusParkingRecord record) {
        startPage();
        return getDataTable(busParkingRecordService.selectRecordList(record));
    }

    @PreAuthorize("@ss.hasPermi('business:parkingRecord:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id) {
        return success(busParkingRecordService.getById(id));
    }

    @PreAuthorize("@ss.hasPermi('business:parkingRecord:add')")
    @PostMapping
    public AjaxResult add(@RequestBody BusParkingRecord record) {
        return toAjax(busParkingRecordService.save(record));
    }

    @PreAuthorize("@ss.hasPermi('business:parkingRecord:remove')")
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids) {
        return toAjax(busParkingRecordService.removeByIds(Arrays.asList(ids)));
    }
}
