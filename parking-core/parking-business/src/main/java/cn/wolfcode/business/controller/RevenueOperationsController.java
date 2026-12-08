package cn.wolfcode.business.controller;

import cn.wolfcode.business.dto.IncidentActionRequest;
import cn.wolfcode.business.service.RevenueOperationsService;
import cn.wolfcode.common.core.controller.BaseController;
import cn.wolfcode.common.core.domain.AjaxResult;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/business/revenue")
public class RevenueOperationsController extends BaseController {
    private final RevenueOperationsService service;

    public RevenueOperationsController(RevenueOperationsService service) {
        this.service = service;
    }

    @PreAuthorize("@ss.hasPermi('business:revenue:query')")
    @GetMapping("/overview")
    public AjaxResult overview(@RequestParam Long garageId, @RequestParam String startDate,
                               @RequestParam String endDate) {
        return success(service.overview(garageId, LocalDate.parse(startDate), LocalDate.parse(endDate)));
    }

    @PreAuthorize("@ss.hasPermi('business:revenue:query')")
    @GetMapping("/reconciliation/list")
    public AjaxResult cases(@RequestParam Long garageId, @RequestParam(required = false) String status) {
        return success(service.cases(garageId, status));
    }

    @PreAuthorize("@ss.hasPermi('business:revenue:reconcile')")
    @PostMapping("/reconciliation/run")
    public AjaxResult reconcile(@RequestParam Long garageId, @RequestParam String startDate,
                                @RequestParam String endDate) {
        return success(service.reconcile(garageId, LocalDate.parse(startDate), LocalDate.parse(endDate)));
    }

    @PreAuthorize("@ss.hasPermi('business:revenue:createIncident')")
    @PostMapping("/reconciliation/{id}/incident")
    public AjaxResult createIncident(@PathVariable Long id, @RequestBody IncidentActionRequest request) {
        return success(service.createIncident(id, request));
    }
}
