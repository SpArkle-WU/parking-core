package cn.wolfcode.business.controller;

import cn.wolfcode.business.domain.AlarmEvent;
import cn.wolfcode.business.service.AlarmEventService;
import cn.wolfcode.common.core.controller.BaseController;
import cn.wolfcode.common.core.domain.AjaxResult;
import cn.wolfcode.common.core.page.TableDataInfo;
import lombok.Data;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/business/alarmEvent")
public class AlarmEventController extends BaseController {
    private final AlarmEventService service;
    public AlarmEventController(AlarmEventService service) { this.service = service; }

    @PreAuthorize("@ss.hasPermi('business:sensorData:alarm')")
    @GetMapping
    public TableDataInfo list(@RequestParam(required = false) Long garageId,
                             @RequestParam(required = false) String status) {
        startPage();
        List<AlarmEvent> rows = service.find(garageId, status);
        return getDataTable(rows);
    }

    @PreAuthorize("@ss.hasPermi('business:sensorData:alarm')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable Long id) { return success(service.getById(id)); }

    @PreAuthorize("@ss.hasPermi('business:sensor:edit')")
    @PostMapping("/{id}/close")
    public AjaxResult close(@PathVariable Long id, @RequestBody CloseRequest request) {
        service.close(id, request.getReason());
        return success("告警已关闭");
    }
    @Data public static class CloseRequest { private String reason; }
}