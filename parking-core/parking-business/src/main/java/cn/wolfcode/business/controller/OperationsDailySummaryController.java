package cn.wolfcode.business.controller;

import cn.wolfcode.business.dto.OperationsDailySummary;
import cn.wolfcode.business.service.OperationsDailySummaryService;
import cn.wolfcode.common.core.controller.BaseController;
import cn.wolfcode.common.core.domain.AjaxResult;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/business/operations")
public class OperationsDailySummaryController extends BaseController {
    private final OperationsDailySummaryService service;

    public OperationsDailySummaryController(OperationsDailySummaryService service) {
        this.service = service;
    }

    @PreAuthorize("@ss.hasPermi('business:operations:daily')")
    @GetMapping("/daily-summary")
    public AjaxResult dailySummary(@RequestParam Long garageId, @RequestParam String date) {
        return success(service.summarize(garageId, LocalDate.parse(date)));
    }
}
