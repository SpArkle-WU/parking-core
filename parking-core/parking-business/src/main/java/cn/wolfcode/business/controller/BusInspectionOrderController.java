package cn.wolfcode.business.controller;

import cn.wolfcode.business.domain.BusInspectionOrder;
import cn.wolfcode.business.dto.AuditTaskDTO;
import cn.wolfcode.business.service.IBusInspectionOrderService;
import cn.wolfcode.business.vo.HistoryVO;
import cn.wolfcode.common.core.controller.BaseController;
import cn.wolfcode.common.core.domain.AjaxResult;
import cn.wolfcode.common.core.page.TableDataInfo;
import org.apache.commons.compress.utils.IOUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletResponse;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/business/inspectionOrder")
public class BusInspectionOrderController extends BaseController {

    @Autowired
    private IBusInspectionOrderService busInspectionOrderService;
    @Autowired private cn.wolfcode.business.service.InspectionExecutionService executionService;

    @GetMapping("/{id}/progress")
    public AjaxResult progress(@PathVariable Long id) { return success(executionService.progress(id)); }

    @org.springframework.security.access.prepost.PreAuthorize("@ss.hasPermi('business:inspectionOrder:execute')")
    @PostMapping("/{id}/execution/start")
    public AjaxResult startExecution(@PathVariable Long id, @RequestBody cn.wolfcode.business.dto.InspectionActionRequest request) {
        return success(executionService.start(id, request));
    }

    @org.springframework.security.access.prepost.PreAuthorize("@ss.hasPermi('business:inspectionOrder:execute')")
    @PostMapping("/{id}/execution/complete")
    public AjaxResult completeExecution(@PathVariable Long id, @RequestBody cn.wolfcode.business.dto.InspectionActionRequest request) {
        return success(executionService.complete(id, request));
    }

    @org.springframework.security.access.prepost.PreAuthorize("@ss.hasPermi('business:inspectionOrder:verify')")
    @PostMapping("/{id}/execution/verify")
    public AjaxResult verifyExecution(@PathVariable Long id, @RequestBody cn.wolfcode.business.dto.InspectionActionRequest request) {
        return success(executionService.verify(id, request));
    }

    @GetMapping("/list")
    public TableDataInfo list(BusInspectionOrder inspectionOrder) {
        startPage();
        List<BusInspectionOrder> list = busInspectionOrderService.selectOrderList(inspectionOrder);
        return getDataTable(list);
    }

    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id) {
        return success(busInspectionOrderService.getById(id));
    }

    @PostMapping
    public AjaxResult add(@RequestBody BusInspectionOrder inspectionOrder) {
        if (!busInspectionOrderService.save(inspectionOrder)) {
            return error("巡检工单创建失败");
        }
        return success("巡检工单创建成功", inspectionOrder);
    }

    @PostMapping("/confirmed-create")
    public AjaxResult confirmedCreate(@RequestBody BusInspectionOrder inspectionOrder) {
        return success("巡检工单已确认", busInspectionOrderService.createIdempotently(inspectionOrder));
    }

    @PutMapping
    public AjaxResult edit(@RequestBody BusInspectionOrder inspectionOrder) {
        return toAjax(busInspectionOrderService.updateById(inspectionOrder));
    }

    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids) {
        return toAjax(busInspectionOrderService.removeByIds(Arrays.asList(ids)));
    }

    @PostMapping("/submitAudit/{id}")
    public AjaxResult submitAudit(@PathVariable Long id, @RequestParam Long assigneeId) {
        return busInspectionOrderService.submitAudit(id, assigneeId);
    }

    @GetMapping("/processImage")
    public void processImage(@RequestParam String instanceId, HttpServletResponse response) throws Exception {
        try (InputStream is = busInspectionOrderService.getProcessImage(instanceId)) {
            response.setContentType("image/png");
            IOUtils.copy(is, response.getOutputStream());
            response.getOutputStream().flush();
        }
    }

    @PatchMapping("/{id}")
    public AjaxResult retract(@PathVariable Long id) {
        return busInspectionOrderService.retract(id);
    }

    @GetMapping("/todoTaskList")
    public TableDataInfo todoTaskList(BusInspectionOrder inspectionOrder) {
        startPage();
        List<BusInspectionOrder> list = busInspectionOrderService.todoTaskList(inspectionOrder);
        return getDataTable(list);
    }

    @GetMapping("/doneTaskList")
    public TableDataInfo doneTaskList(BusInspectionOrder inspectionOrder) {
        startPage();
        List<BusInspectionOrder> list = busInspectionOrderService.doneTaskList(inspectionOrder);
        return getDataTable(list);
    }

    @PatchMapping(headers = "cmd=audit")
    public AjaxResult completeTask(@RequestBody AuditTaskDTO auditTaskDTO) {
        return busInspectionOrderService.completeTask(auditTaskDTO);
    }

    @GetMapping("/historyTaskList")
    public AjaxResult historyTaskList(@RequestParam String instanceId) {
        List<HistoryVO> list = busInspectionOrderService.historyTaskList(instanceId);
        if (list.isEmpty()) return AjaxResult.warn("无审批历史");
        return AjaxResult.success(list);
    }
}
