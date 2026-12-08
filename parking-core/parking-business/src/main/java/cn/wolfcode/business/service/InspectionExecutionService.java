package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.BusInspectionOrder;
import cn.wolfcode.business.domain.InspectionExecution;
import cn.wolfcode.business.dto.InspectionActionRequest;
import cn.wolfcode.business.dto.InspectionCheckItem;
import cn.wolfcode.business.mapper.BusInspectionOrderMapper;
import cn.wolfcode.business.mapper.InspectionExecutionMapper;
import cn.wolfcode.business.security.GarageAccess;
import cn.wolfcode.common.utils.SecurityUtils;
import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** Field execution is independent of the legacy BPMN approval status. */
@Service
public class InspectionExecutionService {
    private final InspectionExecutionMapper executions;
    private final BusInspectionOrderMapper orders;
    private final GarageAccess access;
    public InspectionExecutionService(InspectionExecutionMapper executions, BusInspectionOrderMapper orders, GarageAccess access) {
        this.executions = executions; this.orders = orders; this.access = access;
    }

    public BusInspectionOrder authorizedOrder(Long id) {
        if (id == null || id <= 0) throw new IllegalArgumentException("工单ID必须为正数");
        BusInspectionOrder order = orders.selectById(id);
        if (order == null) throw new IllegalArgumentException("巡检工单不存在");
        access.require(order.getGarageId());
        return order;
    }

    public Map<String, Object> progress(Long id) {
        BusInspectionOrder order = authorizedOrder(id);
        InspectionExecution execution = executions.selectById(id);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order", order);
        result.put("approvalStatus", approval(order.getStatus()));
        result.put("executionStatus", execution == null ? "NOT_RECORDED" : execution.getExecutionStatus());
        result.put("verificationStatus", execution == null ? "NOT_RECORDED" : execution.getVerificationStatus());
        result.put("execution", execution);
        result.put("inspectionItems", execution == null ? Collections.emptyList() : JSON.parseArray(execution.getInspectionItems()));
        return result;
    }

    public void requireEvidenceUnchanged(BusInspectionOrder previous, BusInspectionOrder input) {
        InspectionExecution execution = executions.selectById(previous.getId());
        if (execution == null || execution.getResolutionId() == null) return;
        if (input.getGarageId() != null && !Objects.equals(previous.getGarageId(), input.getGarageId())
                || input.getDeviceId() != null && !Objects.equals(previous.getDeviceId(), input.getDeviceId())
                || input.getOrderNo() != null && !Objects.equals(previous.getOrderNo(), input.getOrderNo())
                || input.getDescription() != null && !Objects.equals(previous.getDescription(), input.getDescription())
                || input.getInspectionType() != null && !Objects.equals(previous.getInspectionType(), input.getInspectionType())
                || input.getPriority() != null && !Objects.equals(previous.getPriority(), input.getPriority())
                || input.getInspectionResult() != null || input.getInspectionItems() != null)
            throw new IllegalArgumentException("告警工单证据已经人工确认，不允许通过通用编辑变更");
    }

    public void requireDeletable(Long id) {
        InspectionExecution execution = executions.selectById(id);
        if (execution != null && execution.getResolutionId() != null) throw new IllegalArgumentException("关联告警处置的工单需保留追溯记录，不允许删除");
    }

    public void initialize(BusInspectionOrder order, Long resolutionId, Long alarmId, List<InspectionCheckItem> items) {
        validateItems(items);
        InspectionExecution existing = executions.selectById(order.getId());
        if (existing != null) {
            if (!Objects.equals(existing.getResolutionId(), resolutionId) || !Objects.equals(existing.getAlarmId(), alarmId)
                    || !JSON.toJSONString(items).equals(existing.getInspectionItems()))
                throw new IllegalArgumentException("工单执行记录与确认草稿不一致");
            return;
        }
        InspectionExecution value = new InspectionExecution();
        value.setOrderId(order.getId()); value.setGarageId(order.getGarageId());
        value.setResolutionId(resolutionId); value.setAlarmId(alarmId);
        value.setInspectionItems(JSON.toJSONString(items)); value.setExecutionStatus("NOT_STARTED");
        value.setVerificationStatus("PENDING"); value.setVersion(0);
        if (executions.insert(value) != 1) throw new IllegalStateException("巡检项保存失败");
    }

    public static void validateItems(List<InspectionCheckItem> items) {
        if (items == null || items.isEmpty() || items.size() > 10) throw new IllegalArgumentException("检查项必须为1至10项");
        Set<String> ids = new HashSet<>();
        for (InspectionCheckItem item : items) {
            if (item == null || item.getId() == null || !item.getId().matches("V[1-9][0-9]?") || !ids.add(item.getId()))
                throw new IllegalArgumentException("检查项ID无效或重复");
            text(item.getAction(), 180); text(item.getExpectedResult(), 180);
            if (item.getCitationIds() == null || item.getCitationIds().size() > 8) throw new IllegalArgumentException("检查项引用格式错误");
            for (String citation : item.getCitationIds()) text(citation, 1000);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public InspectionExecution start(Long id, InspectionActionRequest request) {
        BusInspectionOrder order = authorizedOrder(id);
        if (!BusInspectionOrder.STATUS_PASS.equals(order.getStatus())) throw new IllegalArgumentException("审批通过后才可执行巡检");
        InspectionExecution value = required(id, request);
        if (!"NOT_STARTED".equals(value.getExecutionStatus())) throw new IllegalArgumentException("工单已开始或完成执行");
        value.setExecutionStatus("IN_PROGRESS"); value.setExecutorUserId(SecurityUtils.getUserId()); value.setStartedAt(new Date());
        value.setVerificationStatus("PENDING");
        return update(value, request.getVersion());
    }

    @Transactional(rollbackFor = Exception.class)
    public InspectionExecution complete(Long id, InspectionActionRequest request) {
        if (!BusInspectionOrder.STATUS_PASS.equals(authorizedOrder(id).getStatus())) throw new IllegalArgumentException("审批状态不允许执行");
        InspectionExecution value = required(id, request);
        if (!"IN_PROGRESS".equals(value.getExecutionStatus())) throw new IllegalArgumentException("仅执行中工单可以提交结果");
        if (!Objects.equals(value.getExecutorUserId(), SecurityUtils.getUserId()) && !SecurityUtils.isAdmin(SecurityUtils.getUserId()))
            throw new org.springframework.security.access.AccessDeniedException("仅执行人或管理员可以提交结果");
        List<InspectionCheckItem> items = JSON.parseArray(value.getInspectionItems(), InspectionCheckItem.class);
        if (request.getResults() == null || request.getResults().size() != items.size()) throw new IllegalArgumentException("每个检查项必须有现场结果");
        Set<String> expected = new HashSet<>();
        for (InspectionCheckItem item : items) expected.add(item.getId());
        for (InspectionActionRequest.CheckResult item : request.getResults()) {
            if (item == null || !expected.remove(item.getItemId()) || !Arrays.asList("PASS", "FAIL", "UNVERIFIED").contains(item.getOutcome()))
                throw new IllegalArgumentException("现场结果存在重复、未知或无效检查项");
            text(item.getEvidence(), 1000);
        }
        value.setExecutionResults(JSON.toJSONString(request.getResults())); value.setExecutionStatus("COMPLETED");
        value.setVerificationStatus("WAITING_VERIFY"); value.setCompletedAt(new Date());
        return update(value, request.getVersion());
    }

    @Transactional(rollbackFor = Exception.class)
    public InspectionExecution verify(Long id, InspectionActionRequest request) {
        authorizedOrder(id);
        InspectionExecution value = required(id, request);
        if (!"COMPLETED".equals(value.getExecutionStatus()) || !"WAITING_VERIFY".equals(value.getVerificationStatus()))
            throw new IllegalArgumentException("仅待复核的已完成工单可复核");
        if (request.getPassed() == null) throw new IllegalArgumentException("复核结论不能为空");
        if (Objects.equals(value.getExecutorUserId(), SecurityUtils.getUserId()))
            throw new org.springframework.security.access.AccessDeniedException("执行人不能自行复核");
        text(request.getContent(), 1000);
        if (request.getPassed() && JSON.parseArray(value.getExecutionResults(), InspectionActionRequest.CheckResult.class).stream()
                .anyMatch(item -> !"PASS".equals(item.getOutcome()))) throw new IllegalArgumentException("存在未通过或未验证项，不能复核通过");
        value.setVerificationStatus(request.getPassed() ? "PASSED" : "FAILED");
        value.setVerifiedBy(SecurityUtils.getUserId()); value.setVerifiedAt(new Date()); value.setVerificationContent(request.getContent());
        if (!request.getPassed()) value.setExecutionStatus("NOT_STARTED");
        return update(value, request.getVersion());
    }

    private InspectionExecution required(Long id, InspectionActionRequest request) {
        if (request == null || request.getVersion() == null || request.getVersion() < 0) throw new IllegalArgumentException("版本不能为空");
        InspectionExecution value = executions.selectById(id);
        if (value == null) throw new IllegalArgumentException("工单没有结构化检查项");
        if (!request.getVersion().equals(value.getVersion())) throw new IllegalArgumentException("工单版本已变化，请刷新");
        return value;
    }
    private InspectionExecution update(InspectionExecution value, int version) {
        value.setVersion(version + 1);
        if (executions.update(value, new LambdaUpdateWrapper<InspectionExecution>().eq(InspectionExecution::getOrderId, value.getOrderId())
                .eq(InspectionExecution::getVersion, version)) != 1) throw new IllegalStateException("工单已被其他请求更新，请刷新");
        return value;
    }
    private static void text(String value, int limit) {
        if (value == null || value.trim().isEmpty() || value.length() > limit) throw new IllegalArgumentException("检查字段为空或过长");
    }
    private static String approval(Integer value) {
        if (value == null) return "UNKNOWN";
        switch (value) {
            case 0: return "DRAFT";
            case 1: return "IN_REVIEW";
            case 2: return "APPROVED";
            case 3: return "REJECTED";
            case 4: return "CANCELLED";
            default: return "UNKNOWN";
        }
    }
}
