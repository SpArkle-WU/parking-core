package cn.wolfcode.business.controller;

import cn.wolfcode.business.domain.BusBillingRule;
import cn.wolfcode.business.service.IBusBillingRuleService;
import cn.wolfcode.common.core.controller.BaseController;
import cn.wolfcode.common.core.domain.AjaxResult;
import cn.wolfcode.common.core.page.TableDataInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/business/billingRule")
public class BusBillingRuleController extends BaseController {

    @Autowired
    private IBusBillingRuleService busBillingRuleService;

    @PreAuthorize("@ss.hasPermi('business:billingRule:list')")
    @GetMapping("/list")
    public TableDataInfo list(BusBillingRule rule) {
        startPage();
        List<BusBillingRule> list = busBillingRuleService.selectRuleList(rule);
        return getDataTable(list);
    }

    @PreAuthorize("@ss.hasPermi('business:billingRule:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id) {
        return success(busBillingRuleService.getById(id));
    }

    @PreAuthorize("@ss.hasPermi('business:billingRule:add')")
    @PostMapping
    public AjaxResult add(@RequestBody BusBillingRule rule) {
        return toAjax(busBillingRuleService.save(rule));
    }

    @PreAuthorize("@ss.hasPermi('business:billingRule:edit')")
    @PutMapping
    public AjaxResult edit(@RequestBody BusBillingRule rule) {
        return toAjax(busBillingRuleService.updateById(rule));
    }

    @PreAuthorize("@ss.hasPermi('business:billingRule:remove')")
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids) {
        return toAjax(busBillingRuleService.removeByIds(Arrays.asList(ids)));
    }
}
