package cn.wolfcode.business.controller;

import cn.wolfcode.business.domain.AlarmResolutionRecord;
import cn.wolfcode.business.service.AlarmResolutionRecordService;
import cn.wolfcode.common.core.controller.BaseController;
import cn.wolfcode.common.core.domain.AjaxResult;
import cn.wolfcode.common.core.page.TableDataInfo;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/business/alarmResolution")
public class AlarmResolutionRecordController extends BaseController {
    private final AlarmResolutionRecordService service;

    public AlarmResolutionRecordController(AlarmResolutionRecordService service) {
        this.service = service;
    }

    @PreAuthorize("@ss.hasPermi('business:alarmResolution:list')")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam(required = false) Long garageId,
                              @RequestParam(required = false) Long alarmId,
                              @RequestParam(required = false) String status) {
        startPage();
        return getDataTable(service.find(garageId, alarmId, status));
    }

    @PreAuthorize("@ss.hasPermi('business:alarmResolution:query')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable Long id) {
        return success(service.getById(id));
    }

    @PreAuthorize("@ss.hasPermi('business:alarmResolution:query')")
    @GetMapping("/{id}/progress")
    public AjaxResult progress(@PathVariable Long id) { return success(service.progress(id)); }

    @PreAuthorize("@ss.hasPermi('business:sensorData:alarm')")
    @PostMapping("/{id}/confirmed-inspection")
    public AjaxResult confirm(@PathVariable Long id, @RequestBody cn.wolfcode.business.domain.BusInspectionOrder draft) {
        return success(service.confirmInspection(id, draft));
    }

    @PreAuthorize("@ss.hasPermi('business:sensorData:alarm')")
    @PostMapping
    public AjaxResult create(@RequestBody AlarmResolutionRecord record) {
        return success(service.create(record));
    }

    @PreAuthorize("@ss.hasPermi('business:sensorData:alarm')")
    @PutMapping("/{id}/inspection-order/{orderId}")
    public AjaxResult linkInspectionOrder(@PathVariable Long id, @PathVariable Long orderId) {
        return success(service.linkInspectionOrder(id, orderId));
    }
}
