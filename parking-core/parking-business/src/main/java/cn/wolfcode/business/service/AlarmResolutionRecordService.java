package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.AlarmEvent;
import cn.wolfcode.business.domain.AlarmResolutionRecord;
import cn.wolfcode.business.domain.BusInspectionOrder;
import cn.wolfcode.business.mapper.AlarmEventMapper;
import cn.wolfcode.business.mapper.AlarmResolutionRecordMapper;
import cn.wolfcode.business.mapper.BusInspectionOrderMapper;
import cn.wolfcode.business.security.GarageScopedService;
import cn.wolfcode.common.utils.SecurityUtils;
import cn.wolfcode.common.utils.StringUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.HashSet;
import java.util.Set;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import cn.wolfcode.business.dto.InspectionCheckItem;
import org.springframework.beans.factory.annotation.Autowired;

@Service
public class AlarmResolutionRecordService
        extends GarageScopedService<AlarmResolutionRecordMapper, AlarmResolutionRecord> {
    private static final int MAX_EVIDENCE_LENGTH = 60_000;
    private final AlarmEventMapper alarms;
    private final BusInspectionOrderMapper inspections;
    @Autowired private IBusInspectionOrderService orderService;
    @Autowired private InspectionExecutionService executionService;

    public AlarmResolutionRecordService(AlarmEventMapper alarms, BusInspectionOrderMapper inspections) {
        this.alarms = alarms;
        this.inspections = inspections;
    }

    public List<AlarmResolutionRecord> find(Long garageId, Long alarmId, String status) {
        LambdaQueryWrapper<AlarmResolutionRecord> query = new LambdaQueryWrapper<>();
        query.eq(garageId != null, AlarmResolutionRecord::getGarageId, garageId)
                .eq(alarmId != null, AlarmResolutionRecord::getAlarmId, alarmId)
                .eq(StringUtils.isNotEmpty(status), AlarmResolutionRecord::getStatus, status)
                .orderByDesc(AlarmResolutionRecord::getCreateTime);
        return list(query);
    }

    @Transactional(rollbackFor = Exception.class)
    public AlarmResolutionRecord create(AlarmResolutionRecord input) {
        if (input == null || input.getAlarmId() == null) throw new IllegalArgumentException("告警ID不能为空");
        AlarmEvent alarm = alarms.selectById(input.getAlarmId());
        if (alarm == null) throw new IllegalArgumentException("告警不存在");
        garageAccess.require(alarm.getGarageId());
        requireEvidence(input.getAlarmSnapshot(), "告警快照");
        requireEvidence(input.getDiagnosisContent(), "诊断内容");
        requireEvidence(input.getKnowledgeReferences(), "知识引用");

        AlarmResolutionRecord record = new AlarmResolutionRecord();
        record.setAlarmId(alarm.getId());
        record.setGarageId(alarm.getGarageId());
        record.setDeviceId(alarm.getDeviceId());
        record.setOperatorUserId(SecurityUtils.getUserId());
        record.setAlarmSnapshot(JSON.toJSONString(alarm));
        record.setDiagnosisContent(input.getDiagnosisContent());
        record.setKnowledgeReferences(input.getKnowledgeReferences());
        record.setStatus(AlarmResolutionRecord.DRAFT);
        record.setCreateBy(SecurityUtils.getUsername());
        record.setCreateTime(new Date());
        if (!save(record)) throw new IllegalStateException("告警处置记录保存失败");
        return record;
    }

    @Transactional(rollbackFor = Exception.class)
    public AlarmResolutionRecord linkInspectionOrder(Long id, Long orderId) {
        if (orderId == null || orderId <= 0) throw new IllegalArgumentException("巡检工单ID必须为正数");
        AlarmResolutionRecord record = locked(id);
        if (AlarmResolutionRecord.ORDER_CREATED.equals(record.getStatus())) {
            if (orderId.equals(record.getInspectionOrderId())) return record;
            throw new IllegalArgumentException("处置记录已关联其他巡检工单");
        }
        BusInspectionOrder order = inspections.selectById(orderId);
        if (order == null || !record.getGarageId().equals(order.getGarageId())
                || (record.getDeviceId() != null && !record.getDeviceId().equals(order.getDeviceId()))) {
            throw new IllegalArgumentException("巡检工单与告警处置记录不匹配");
        }
        Map<String, Object> progress = executionService.progress(orderId);
        cn.wolfcode.business.domain.InspectionExecution execution =
                (cn.wolfcode.business.domain.InspectionExecution) progress.get("execution");
        if (execution == null || !Objects.equals(execution.getResolutionId(), id)
                || !Objects.equals(execution.getAlarmId(), record.getAlarmId()))
            throw new IllegalArgumentException("请通过确认接口原子创建并关联告警检查项");
        record.setInspectionOrderId(orderId);
        record.setStatus(AlarmResolutionRecord.ORDER_CREATED);
        record.setConfirmedBy(SecurityUtils.getUserId());
        record.setConfirmedTime(new Date());
        record.setUpdateBy(SecurityUtils.getUsername());
        record.setUpdateTime(new Date());
        if (!updateById(record)) throw new IllegalStateException("告警处置记录更新失败");
        return record;
    }

    private AlarmResolutionRecord locked(Long id) {
        AlarmResolutionRecord record = baseMapper.selectOne(new LambdaQueryWrapper<AlarmResolutionRecord>()
                .eq(AlarmResolutionRecord::getId, id).last("FOR UPDATE"));
        if (record == null) throw new IllegalArgumentException("处置记录不存在");
        garageAccess.require(record.getGarageId());
        return record;
    }

    /** One DB transaction spans the idempotent order, checklist and resolution link. */
    @Transactional(rollbackFor = Exception.class)
    public BusInspectionOrder confirmInspection(Long id, BusInspectionOrder draft) {
        AlarmResolutionRecord record = locked(id);
        if (!Objects.equals(record.getOperatorUserId(), SecurityUtils.getUserId()))
            throw new org.springframework.security.access.AccessDeniedException("仅处置发起人可以确认草稿");
        if (draft == null || !Objects.equals(record.getGarageId(), draft.getGarageId())
                || record.getDeviceId() == null || !Objects.equals(record.getDeviceId(), draft.getDeviceId()))
            throw new IllegalArgumentException("确认草稿与告警设备不匹配");
        validateDraft(draft);
        if (AlarmResolutionRecord.ORDER_CREATED.equals(record.getStatus())) {
            BusInspectionOrder existing = executionService.authorizedOrder(record.getInspectionOrderId());
            if (!Objects.equals(existing.getOrderNo(), draft.getOrderNo())
                    || !Objects.equals(existing.getDescription(), draft.getDescription())
                    || !Objects.equals(existing.getInspectionType(), draft.getInspectionType())
                    || !Objects.equals(existing.getPriority(), draft.getPriority()))
                throw new IllegalArgumentException("处置记录已关联其他草稿");
            executionService.initialize(existing, id, record.getAlarmId(), draft.getInspectionItems());
            return existing;
        }
        AlarmEvent current = alarms.selectOne(new LambdaQueryWrapper<AlarmEvent>()
                .eq(AlarmEvent::getId, record.getAlarmId()).last("FOR UPDATE"));
        if (current == null || !"ACTIVE".equals(current.getStatus())
                || !Objects.equals(current.getGarageId(), draft.getGarageId()) || !Objects.equals(current.getDeviceId(), draft.getDeviceId()))
            throw new IllegalArgumentException("告警已恢复、关闭或关联设备已变化，请重新诊断");
        List<InspectionCheckItem> items = draft.getInspectionItems();
        InspectionExecutionService.validateItems(items);
        validateReferences(items, record.getKnowledgeReferences());
        draft.setInspectionItems(null); // initialized below with the trusted alarm/resolution relation
        draft.setId(null);
        draft.setInspectionResult(null);
        draft.setAssigneeId(null);
        draft.setAssigneeName(null);
        draft.setRemark(null);
        draft.setIsDelete("0");
        draft.setCreateTime(null);
        BusInspectionOrder order = orderService.createIdempotently(draft);
        executionService.initialize(order, id, record.getAlarmId(), items);
        record.setInspectionOrderId(order.getId()); record.setStatus(AlarmResolutionRecord.ORDER_CREATED);
        record.setConfirmedBy(SecurityUtils.getUserId()); record.setConfirmedTime(new Date());
        record.setUpdateBy(SecurityUtils.getUsername()); record.setUpdateTime(new Date());
        if (baseMapper.updateById(record) != 1) throw new IllegalStateException("处置记录关联失败");
        order.setInspectionItems(items);
        return order;
    }

    public Map<String, Object> progress(Long id) {
        AlarmResolutionRecord record = getById(id);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("resolution", record);
        AlarmEvent alarm = alarms.selectById(record.getAlarmId());
        if (alarm != null) garageAccess.require(alarm.getGarageId());
        result.put("alarm", alarm);
        result.put("inspection", record.getInspectionOrderId() == null ? null : executionService.progress(record.getInspectionOrderId()));
        return result;
    }

    private static void validateDraft(BusInspectionOrder draft) {
        if (draft.getOrderNo() == null || !draft.getOrderNo().matches("AI[A-Za-z0-9]{8,40}")
                || draft.getDescription() == null || draft.getDescription().trim().isEmpty() || draft.getDescription().length() > 500
                || !"1".equals(draft.getInspectionType()) || draft.getPriority() == null || !draft.getPriority().matches("[0123]"))
            throw new IllegalArgumentException("确认草稿字段格式错误");
    }

    private static void validateReferences(List<InspectionCheckItem> items, String references) {
        Set<String> allowed = new HashSet<>();
        try {
            JSONArray values = JSON.parseArray(references);
            for (int i = 0; i < values.size(); i++) {
                JSONObject value = values.getJSONObject(i);
                if (value.getString("citation") != null) allowed.add(value.getString("citation"));
            }
        } catch (Exception error) { throw new IllegalArgumentException("处置记录不包含结构化知识证据，请重新诊断"); }
        for (InspectionCheckItem item : items) if (!allowed.containsAll(item.getCitationIds()))
            throw new IllegalArgumentException("巡检引用不在处置知识证据中");
    }

    private static void requireEvidence(String value, String label) {
        if (StringUtils.isEmpty(value)) throw new IllegalArgumentException(label + "不能为空");
        if (value.length() > MAX_EVIDENCE_LENGTH) throw new IllegalArgumentException(label + "不能超过60000字符");
    }
}
