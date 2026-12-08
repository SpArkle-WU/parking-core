package cn.wolfcode.business.controller;

import cn.wolfcode.business.dto.IncidentActionRequest;
import cn.wolfcode.business.service.OperationsIncidentService;
import cn.wolfcode.business.service.IncidentDispatchRuleService;
import cn.wolfcode.business.domain.IncidentDispatchRule;
import cn.wolfcode.business.domain.IncidentSlaPolicy;
import cn.wolfcode.business.service.IncidentSlaPolicyService;
import cn.wolfcode.common.core.controller.BaseController;
import cn.wolfcode.common.core.domain.AjaxResult;
import cn.wolfcode.common.core.page.TableDataInfo;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/business/incident")
public class OperationsIncidentController extends BaseController {
    private final OperationsIncidentService service;
    private final IncidentDispatchRuleService dispatchRules;
    private final IncidentSlaPolicyService slaPolicies;

    public OperationsIncidentController(OperationsIncidentService service, IncidentDispatchRuleService dispatchRules,
                                        IncidentSlaPolicyService slaPolicies) {
        this.service = service;
        this.dispatchRules = dispatchRules;
        this.slaPolicies = slaPolicies;
    }

    @PreAuthorize("@ss.hasPermi('business:incident:list')")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam(required = false) Long garageId,
                              @RequestParam(required = false) String status,
                              @RequestParam(required = false) String level,
                              @RequestParam(required = false) Long assigneeId) {
        startPage();
        return getDataTable(service.find(garageId, status, level, assigneeId));
    }

    @PreAuthorize("@ss.hasPermi('business:incident:query')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable Long id) {
        return success(service.detail(id));
    }

    @PreAuthorize("@ss.hasPermi('business:incident:add')")
    @PostMapping("/from-alarm/{alarmId}")
    public AjaxResult createFromAlarm(@PathVariable Long alarmId, @RequestBody IncidentActionRequest request) {
        return success(service.createFromAlarm(alarmId, request));
    }

    @PreAuthorize("@ss.hasPermi('business:incident:assign')")
    @PostMapping("/{id}/assign")
    public AjaxResult assign(@PathVariable Long id, @RequestBody IncidentActionRequest request) {
        return success(service.assign(id, request));
    }

    @PreAuthorize("@ss.hasPermi('business:incident:handle')")
    @PostMapping("/{id}/accept")
    public AjaxResult accept(@PathVariable Long id, @RequestBody IncidentActionRequest request) {
        return success(service.accept(id, request));
    }

    @PreAuthorize("@ss.hasPermi('business:incident:handle')")
    @PostMapping("/{id}/start")
    public AjaxResult start(@PathVariable Long id, @RequestBody IncidentActionRequest request) {
        return success(service.start(id, request));
    }

    @PreAuthorize("@ss.hasPermi('business:incident:handle')")
    @PostMapping("/{id}/resolve")
    public AjaxResult resolve(@PathVariable Long id, @RequestBody IncidentActionRequest request) {
        return success(service.resolve(id, request));
    }

    @PreAuthorize("@ss.hasPermi('business:incident:verify')")
    @PostMapping("/{id}/verify")
    public AjaxResult verify(@PathVariable Long id, @RequestBody IncidentActionRequest request) {
        return success(service.verify(id, request));
    }

    @PreAuthorize("@ss.hasPermi('business:incident:close')")
    @PostMapping("/{id}/close")
    public AjaxResult close(@PathVariable Long id, @RequestBody IncidentActionRequest request) {
        return success(service.close(id, request));
    }

    @PreAuthorize("@ss.hasPermi('business:incident:close')")
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable Long id, @RequestBody IncidentActionRequest request) {
        return success(service.cancel(id, request));
    }

    @PreAuthorize("@ss.hasPermi('business:incident:dispatchRule')")
    @GetMapping("/dispatch-rule/list")
    public AjaxResult dispatchRuleList(@RequestParam(required = false) Long garageId) {
        return success(dispatchRules.find(garageId));
    }

    @PreAuthorize("@ss.hasPermi('business:incident:dispatchRule')")
    @PostMapping("/dispatch-rule")
    public AjaxResult saveDispatchRule(@RequestBody IncidentDispatchRule rule) {
        return success(dispatchRules.saveRule(rule));
    }

    @PreAuthorize("@ss.hasPermi('business:incident:dispatchRule')")
    @DeleteMapping("/dispatch-rule/{id}")
    public AjaxResult removeDispatchRule(@PathVariable Long id) {
        dispatchRules.removeRule(id);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('business:incident:slaPolicy')")
    @GetMapping("/sla-policy/list")
    public AjaxResult slaPolicyList(@RequestParam(required = false) Long garageScopeId) {
        return success(slaPolicies.find(garageScopeId));
    }

    @PreAuthorize("@ss.hasPermi('business:incident:slaPolicy')")
    @PostMapping("/sla-policy")
    public AjaxResult saveSlaPolicy(@RequestBody IncidentSlaPolicy policy) {
        return success(slaPolicies.savePolicy(policy));
    }

    @PreAuthorize("@ss.hasPermi('business:incident:slaPolicy')")
    @DeleteMapping("/sla-policy/{id}")
    public AjaxResult removeSlaPolicy(@PathVariable Long id) {
        slaPolicies.removePolicy(id);
        return success();
    }
}
