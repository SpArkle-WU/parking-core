package cn.wolfcode.business.controller;

import cn.wolfcode.business.domain.OperationsDailyReport;
import cn.wolfcode.business.service.OperationsDailyReportService;
import cn.wolfcode.common.core.controller.BaseController;
import cn.wolfcode.common.core.domain.AjaxResult;
import cn.wolfcode.common.core.page.TableDataInfo;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/business/operations/daily-report")
public class OperationsDailyReportController extends BaseController {
    private final OperationsDailyReportService service;

    public OperationsDailyReportController(OperationsDailyReportService service) { this.service = service; }

    @PreAuthorize("@ss.hasPermi('business:operations:daily')")
    @PostMapping
    public AjaxResult save(@RequestBody SaveRequest request,
                           @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String ignored) {
        return success(service.save(request.garageId, LocalDate.parse(request.date), request.garageName,
                request.facts, request.reportContent, request.observedAt, request.generatedBy));
    }

    @PreAuthorize("@ss.hasPermi('business:operations:daily')")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam(required = false) Long garageId,
                              @RequestParam(required = false) String date) {
        startPage();
        return getDataTable(service.list(garageId, date == null || date.trim().isEmpty() ? null : LocalDate.parse(date)));
    }

    @PreAuthorize("@ss.hasPermi('business:operations:daily')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable Long id) { return success(service.detail(id)); }

    @Data
    public static class SaveRequest {
        private Long garageId;
        private String date;
        private String garageName;
        private JsonNode facts;
        private String reportContent;
        private java.time.LocalDateTime observedAt;
        private String generatedBy;
    }
}
