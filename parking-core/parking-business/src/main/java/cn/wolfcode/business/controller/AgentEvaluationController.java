package cn.wolfcode.business.controller;

import cn.wolfcode.business.domain.AgentEvaluationCase;
import cn.wolfcode.business.domain.AgentEvaluationRun;
import cn.wolfcode.business.service.AgentEvaluationService;
import cn.wolfcode.common.core.controller.BaseController;
import cn.wolfcode.common.core.domain.AjaxResult;
import cn.wolfcode.common.core.page.TableDataInfo;
import lombok.Data;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/business/agentEvaluation")
public class AgentEvaluationController extends BaseController {
    private final AgentEvaluationService service;

    public AgentEvaluationController(AgentEvaluationService service) { this.service = service; }

    @PreAuthorize("@ss.hasPermi('business:agentEvaluation:list')")
    @GetMapping("/case/list")
    public TableDataInfo caseList(AgentEvaluationCase query) { startPage(); return getDataTable(service.listCases(query)); }

    @PreAuthorize("@ss.hasPermi('business:agentEvaluation:query')")
    @GetMapping("/case/{id}")
    public AjaxResult getCase(@PathVariable Long id) { return success(service.getCase(id)); }

    @PreAuthorize("@ss.hasPermi('business:agentEvaluation:edit')")
    @PostMapping("/case")
    public AjaxResult addCase(@RequestBody AgentEvaluationCase value) { return success(service.saveCase(value)); }

    @PreAuthorize("@ss.hasPermi('business:agentEvaluation:edit')")
    @PutMapping("/case/{id}")
    public AjaxResult editCase(@PathVariable Long id, @RequestBody AgentEvaluationCase value) { value.setId(id); return success(service.updateCase(value)); }

    @PreAuthorize("@ss.hasPermi('business:agentEvaluation:edit')")
    @DeleteMapping("/case/{ids}")
    public AjaxResult removeCase(@PathVariable Long[] ids) { return toAjax(service.removeCases(Arrays.asList(ids))); }

    @PreAuthorize("@ss.hasPermi('business:agentEvaluation:list')")
    @GetMapping("/run/list")
    public TableDataInfo runList(AgentEvaluationRun query) { startPage(); return getDataTable(service.listRuns(query)); }

    @PreAuthorize("@ss.hasPermi('business:agentEvaluation:query')")
    @GetMapping("/run/{id}")
    public AjaxResult getRun(@PathVariable Long id) { return success(service.getRun(id)); }

    @PreAuthorize("@ss.hasPermi('business:agentEvaluation:query')")
    @GetMapping("/run/{id}/results")
    public AjaxResult results(@PathVariable Long id) { return success(service.listResults(id)); }

    @PreAuthorize("@ss.hasPermi('business:agentEvaluation:run')")
    @PostMapping("/run")
    public AjaxResult run(@RequestBody(required = false) RunRequest request,
                          @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return success(service.startRun(request == null ? null : request.getCaseIds(), authorization));
    }

    @Data
    public static class RunRequest { private List<Long> caseIds; }
}
