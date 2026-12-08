package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.AlarmEvent;
import cn.wolfcode.business.domain.IncidentDispatchRule;
import cn.wolfcode.business.domain.IncidentSlaPolicy;
import cn.wolfcode.business.domain.OperationsIncident;
import cn.wolfcode.business.domain.OperationsIncidentEvent;
import cn.wolfcode.business.domain.RevenueReconciliationCase;
import cn.wolfcode.business.dto.IncidentActionRequest;
import cn.wolfcode.business.dto.IncidentDetail;
import cn.wolfcode.business.mapper.AlarmEventMapper;
import cn.wolfcode.business.mapper.OperationsIncidentEventMapper;
import cn.wolfcode.business.mapper.OperationsIncidentMapper;
import cn.wolfcode.business.security.GarageScopedService;
import cn.wolfcode.common.constant.HttpStatus;
import cn.wolfcode.common.core.domain.entity.SysUser;
import cn.wolfcode.common.exception.ServiceException;
import cn.wolfcode.common.utils.SecurityUtils;
import cn.wolfcode.common.utils.StringUtils;
import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;
import cn.wolfcode.system.mapper.SysUserMapper;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

@Service
public class OperationsIncidentService extends GarageScopedService<OperationsIncidentMapper, OperationsIncident> {
    private static final int MAX_CONTENT = 1000;
    private final AlarmEventMapper alarms;
    private final OperationsIncidentEventMapper events;
    private final SysUserMapper users;
    private final IncidentSlaPolicyService slaPolicies;
    @Value("${parkops.incident.sla-enabled:false}")
    private boolean slaEnabled;

    public OperationsIncidentService(AlarmEventMapper alarms, OperationsIncidentEventMapper events, SysUserMapper users,
                                     IncidentSlaPolicyService slaPolicies) {
        this.alarms = alarms;
        this.events = events;
        this.users = users;
        this.slaPolicies = slaPolicies;
    }

    public List<OperationsIncident> find(Long garageId, String status, String level, Long assigneeId) {
        LambdaQueryWrapper<OperationsIncident> query = new LambdaQueryWrapper<>();
        query.eq(garageId != null, OperationsIncident::getGarageId, garageId)
                .eq(StringUtils.isNotEmpty(status), OperationsIncident::getStatus, status)
                .eq(StringUtils.isNotEmpty(level), OperationsIncident::getLevel, level)
                .eq(assigneeId != null, OperationsIncident::getAssigneeId, assigneeId)
                .orderByDesc(OperationsIncident::getCreateTime);
        return list(query);
    }

    public IncidentDetail detail(Long id) {
        OperationsIncident incident = getById(id);
        return new IncidentDetail(incident, events.selectList(new LambdaQueryWrapper<OperationsIncidentEvent>()
                .eq(OperationsIncidentEvent::getIncidentId, id)
                .orderByAsc(OperationsIncidentEvent::getOccurredAt)
                .orderByAsc(OperationsIncidentEvent::getId)));
    }

    @Transactional(rollbackFor = Exception.class)
    public OperationsIncident createFromAlarm(Long alarmId, IncidentActionRequest request) {
        requireRequestId(request);
        return createFromAlarmInternal(alarmId, request.getRequestId(), request.getContent(), false);
    }

    @Transactional(rollbackFor = Exception.class)
    public OperationsIncident createFromAlarmSystem(Long alarmId, String requestId) {
        if (StringUtils.isEmpty(requestId) || requestId.length() > 64) throw new IllegalArgumentException("系统requestId无效");
        return createFromAlarmInternal(alarmId, requestId, null, true);
    }

    @Transactional(rollbackFor = Exception.class)
    public OperationsIncident createFromRevenueCase(RevenueReconciliationCase source, IncidentActionRequest request) {
        requireRequestId(request);
        if (source == null || source.getId() == null) throw new IllegalArgumentException("对账异常不能为空");
        garageAccess.require(source.getGarageId());
        OperationsIncident existing = baseMapper.selectOne(new LambdaQueryWrapper<OperationsIncident>()
                .eq(OperationsIncident::getSourceType, "RECONCILIATION")
                .eq(OperationsIncident::getSourceId, source.getId())
                .eq(OperationsIncident::getRuleCode, source.getAnomalyType()));
        if (existing != null) return existing;

        Date now = new Date();
        OperationsIncident incident = new OperationsIncident();
        incident.setIncidentNo("REV" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                + Long.toString(source.getId(), 36).toUpperCase());
        incident.setGarageId(source.getGarageId());
        incident.setIncidentType("FEE_ANOMALY");
        incident.setLevel("MAJOR");
        incident.setStatus(OperationsIncident.OPEN);
        incident.setTitle(trimOrDefault(request.getContent(), "停车收费异常 " + source.getOrderNo(), 200));
        incident.setDescription("对账异常 " + source.getAnomalyType() + "，订单 " + source.getOrderNo()
                + "，期望金额 " + source.getExpectedAmount() + "，实际金额 " + source.getActualAmount());
        incident.setSourceType("RECONCILIATION");
        incident.setSourceId(source.getId());
        incident.setRuleCode(source.getAnomalyType());
        incident.setOrderId(source.getOrderId());
        incident.setSlaStatus("NORMAL");
        incident.setVersion(0);
        incident.setCreateBy(SecurityUtils.getUsername());
        incident.setCreateTime(now);
        applySlaSnapshot(incident, now);
        if (baseMapper.insert(incident) != 1) throw new IllegalStateException("收费异常运营事件创建失败");
        append(incident, "CREATED", null, OperationsIncident.OPEN, request.getRequestId(),
                "从收费对账异常 #" + source.getId() + " 创建运营事件",
                Collections.singletonMap("reconciliationCaseId", source.getId()));
        return incident;
    }

    private OperationsIncident createFromAlarmInternal(Long alarmId, String requestId, String title, boolean system) {
        if (alarmId == null || alarmId <= 0) throw new IllegalArgumentException("告警ID必须为正数");
        AlarmEvent alarm = alarms.selectOne(new LambdaQueryWrapper<AlarmEvent>()
                .eq(AlarmEvent::getId, alarmId).last("FOR UPDATE"));
        if (alarm == null) throw new IllegalArgumentException("告警不存在");
        if (!system) garageAccess.require(alarm.getGarageId());
        if (!"ACTIVE".equals(alarm.getStatus())) throw new ServiceException("仅活动告警可以生成运营事件", HttpStatus.CONFLICT);

        OperationsIncident existing = baseMapper.selectOne(new LambdaQueryWrapper<OperationsIncident>()
                .eq(OperationsIncident::getSourceType, "ALARM")
                .eq(OperationsIncident::getSourceId, alarmId)
                .eq(OperationsIncident::getRuleCode, alarm.getRuleCode()));
        if (existing != null) return existing;

        Date now = new Date();
        OperationsIncident incident = new OperationsIncident();
        incident.setIncidentNo("INC" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                + Long.toString(alarmId, 36).toUpperCase());
        incident.setGarageId(alarm.getGarageId());
        incident.setIncidentType("DEVICE_ALARM");
        incident.setLevel(mapLevel(alarm.getAlarmLevel()));
        incident.setStatus(OperationsIncident.OPEN);
        incident.setTitle(trimOrDefault(title, "设备告警 " + alarm.getRuleCode(), 200));
        incident.setDescription("由告警 #" + alarm.getId() + " 创建，最近观测值：" + alarm.getLastValue());
        incident.setSourceType("ALARM");
        incident.setSourceId(alarm.getId());
        incident.setRuleCode(alarm.getRuleCode() == null ? "" : alarm.getRuleCode());
        incident.setDeviceId(alarm.getDeviceId());
        incident.setSensorId(alarm.getSensorId());
        incident.setSlaStatus("NORMAL");
        incident.setVersion(0);
        incident.setCreateBy(system ? "incident_automation" : SecurityUtils.getUsername());
        incident.setCreateTime(now);
        applySlaSnapshot(incident, now);
        if (baseMapper.insert(incident) != 1) throw new IllegalStateException("运营事件创建失败");
        append(incident, "CREATED", null, OperationsIncident.OPEN, requestId,
                "从告警 #" + alarmId + (system ? " 自动创建运营事件" : " 创建运营事件"),
                Collections.singletonMap("alarmId", alarmId), system ? "SYSTEM" : "USER",
                system ? null : SecurityUtils.getUserId(), system ? "事件自动化" : SecurityUtils.getUsername());
        return incident;
    }

    private void applySlaSnapshot(OperationsIncident incident, Date createdAt) {
        if (!slaEnabled || slaPolicies == null) return;
        IncidentSlaPolicy policy = slaPolicies.findBest(incident.getGarageId(), incident.getIncidentType(), incident.getLevel());
        if (policy == null) return;
        incident.setResponseDueAt(new Date(createdAt.getTime() + policy.getResponseMinutes() * 60_000L));
        incident.setResolveDueAt(new Date(createdAt.getTime() + policy.getResolveMinutes() * 60_000L));
    }

    @Transactional(rollbackFor = Exception.class)
    public OperationsIncident markSlaBreach(Long id, boolean responseBreach) {
        OperationsIncident incident = baseMapper.selectById(id);
        if (incident == null || isTerminal(incident.getStatus())) return incident;
        boolean already = responseBreach ? "RESPONSE_BREACHED".equals(incident.getSlaStatus())
                || "RESOLVE_BREACHED".equals(incident.getSlaStatus()) : "RESOLVE_BREACHED".equals(incident.getSlaStatus());
        if (already) return incident;
        String requestId = (responseBreach ? "sla-response-" : "sla-resolve-") + id;
        String status = responseBreach ? "RESPONSE_BREACHED" : "RESOLVE_BREACHED";
        incident.setSlaStatus(status);
        int oldVersion = incident.getVersion() == null ? 0 : incident.getVersion();
        incident.setVersion(oldVersion + 1);
        incident.setUpdateBy("incident_sla");
        incident.setUpdateTime(new Date());
        int updated = baseMapper.update(incident, new LambdaUpdateWrapper<OperationsIncident>()
                .eq(OperationsIncident::getId, id).eq(OperationsIncident::getVersion, oldVersion)
                .ne(OperationsIncident::getStatus, OperationsIncident.CLOSED)
                .ne(OperationsIncident::getStatus, OperationsIncident.CANCELLED));
        if (updated != 1) return baseMapper.selectById(id);
        append(incident, responseBreach ? "SLA_RESPONSE_BREACHED" : "SLA_RESOLVE_BREACHED",
                incident.getStatus(), incident.getStatus(), requestId,
                responseBreach ? "首响SLA已超时，已生成站内升级记录" : "解决SLA已超时，已生成站内升级记录",
                Collections.singletonMap("slaStatus", status), "SYSTEM", null, "SLA自动化");
        return incident;
    }

    private static boolean isTerminal(String status) {
        return OperationsIncident.CLOSED.equals(status) || OperationsIncident.CANCELLED.equals(status)
                || OperationsIncident.RESOLVED.equals(status);
    }

    @Transactional(rollbackFor = Exception.class)
    public OperationsIncident autoAssign(Long id, IncidentDispatchRule rule) {
        OperationsIncident incident = baseMapper.selectById(id);
        if (incident == null || !OperationsIncident.OPEN.equals(incident.getStatus()) || rule == null) return incident;
        SysUser assignee = users.selectUserById(rule.getAssigneeId());
        if (assignee == null || !"0".equals(assignee.getStatus()) || "2".equals(assignee.getDelFlag())
                || !garageAccess.canAccess(assignee.getUserId(), incident.getGarageId())) return incident;
        String requestId = "auto-assign-" + incident.getId() + "-" + rule.getId();
        OperationsIncidentEvent duplicate = events.selectOne(new LambdaQueryWrapper<OperationsIncidentEvent>()
                .eq(OperationsIncidentEvent::getIncidentId, id).eq(OperationsIncidentEvent::getRequestId, requestId));
        if (duplicate != null) return incident;
        String name = StringUtils.isNotEmpty(assignee.getNickName()) ? assignee.getNickName() : assignee.getUserName();
        int oldVersion = incident.getVersion() == null ? 0 : incident.getVersion();
        incident.setAssigneeId(assignee.getUserId());
        incident.setAssigneeName(name);
        incident.setStatus(OperationsIncident.ASSIGNED);
        incident.setVersion(oldVersion + 1);
        incident.setUpdateBy("incident_automation");
        incident.setUpdateTime(new Date());
        int updated = baseMapper.update(incident, new LambdaUpdateWrapper<OperationsIncident>()
                .eq(OperationsIncident::getId, id).eq(OperationsIncident::getStatus, OperationsIncident.OPEN)
                .eq(OperationsIncident::getVersion, oldVersion));
        if (updated != 1) return baseMapper.selectById(id);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("ruleId", rule.getId());
        payload.put("assigneeId", assignee.getUserId());
        append(incident, "AUTO_ASSIGNED", OperationsIncident.OPEN, OperationsIncident.ASSIGNED, requestId,
                "派单规则 " + rule.getRuleCode() + " 自动分派给 " + name, payload,
                "SYSTEM", null, "事件自动化");
        return incident;
    }

    @Transactional(rollbackFor = Exception.class)
    public OperationsIncident assign(Long id, IncidentActionRequest request) {
        requireRequestId(request);
        if (request.getAssigneeId() == null || request.getAssigneeId() <= 0) throw new IllegalArgumentException("责任人ID不能为空");
        OperationsIncident current = getById(id);
        SysUser assignee = users.selectUserById(request.getAssigneeId());
        if (assignee == null || !"0".equals(assignee.getStatus()) || "2".equals(assignee.getDelFlag())) {
            throw new IllegalArgumentException("责任人不存在或不可用");
        }
        if (!garageAccess.canAccess(assignee.getUserId(), current.getGarageId())) {
            throw new IllegalArgumentException("责任人没有该车库访问权限");
        }
        String assigneeName = StringUtils.isNotEmpty(assignee.getNickName()) ? assignee.getNickName() : assignee.getUserName();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("assigneeId", assignee.getUserId());
        payload.put("assigneeName", assigneeName);
        return transition(id, request, "ASSIGNED", Arrays.asList(OperationsIncident.OPEN, OperationsIncident.ASSIGNED),
                OperationsIncident.ASSIGNED, incident -> {
                    incident.setAssigneeId(assignee.getUserId());
                    incident.setAssigneeName(assigneeName);
                }, "事件已分派给 " + assigneeName, payload);
    }

    @Transactional(rollbackFor = Exception.class)
    public OperationsIncident accept(Long id, IncidentActionRequest request) {
        requireRequestId(request);
        requireCurrentAssignee(id);
        return transition(id, request, "ACCEPTED", Collections.singletonList(OperationsIncident.ASSIGNED),
                OperationsIncident.ASSIGNED, incident -> {
                    if (incident.getRespondedAt() == null) incident.setRespondedAt(new Date());
                }, contentOrDefault(request, "责任人已接单"), null);
    }

    @Transactional(rollbackFor = Exception.class)
    public OperationsIncident start(Long id, IncidentActionRequest request) {
        requireRequestId(request);
        requireCurrentAssignee(id);
        return transition(id, request, "STARTED", Collections.singletonList(OperationsIncident.ASSIGNED),
                OperationsIncident.IN_PROGRESS, incident -> {
                    if (incident.getRespondedAt() == null) incident.setRespondedAt(new Date());
                }, contentOrDefault(request, "开始现场处理"), null);
    }

    @Transactional(rollbackFor = Exception.class)
    public OperationsIncident resolve(Long id, IncidentActionRequest request) {
        requireActionContent(request, "处理结果");
        requireCurrentAssignee(id);
        return transition(id, request, "RESOLUTION_SUBMITTED", Collections.singletonList(OperationsIncident.IN_PROGRESS),
                OperationsIncident.WAITING_VERIFY, incident -> incident.setResolvedAt(new Date()), request.getContent().trim(), null);
    }

    @Transactional(rollbackFor = Exception.class)
    public OperationsIncident verify(Long id, IncidentActionRequest request) {
        requireActionContent(request, "复核意见");
        if (request.getApproved() == null) throw new IllegalArgumentException("复核结果不能为空");
        String target = request.getApproved() ? OperationsIncident.RESOLVED : OperationsIncident.IN_PROGRESS;
        String eventType = request.getApproved() ? "VERIFIED" : "VERIFY_REJECTED";
        return transition(id, request, eventType, Collections.singletonList(OperationsIncident.WAITING_VERIFY),
                target, incident -> {
                    if (!request.getApproved()) incident.setResolvedAt(null);
                }, request.getContent().trim(), Collections.singletonMap("approved", request.getApproved()));
    }

    @Transactional(rollbackFor = Exception.class)
    public OperationsIncident close(Long id, IncidentActionRequest request) {
        requireActionContent(request, "关闭说明");
        return transition(id, request, "CLOSED", Collections.singletonList(OperationsIncident.RESOLVED),
                OperationsIncident.CLOSED, incident -> incident.setClosedAt(new Date()), request.getContent().trim(), null);
    }

    @Transactional(rollbackFor = Exception.class)
    public OperationsIncident cancel(Long id, IncidentActionRequest request) {
        requireActionContent(request, "取消原因");
        return transition(id, request, "CANCELLED",
                Arrays.asList(OperationsIncident.OPEN, OperationsIncident.ASSIGNED, OperationsIncident.IN_PROGRESS,
                        OperationsIncident.WAITING_VERIFY, OperationsIncident.RESOLVED),
                OperationsIncident.CANCELLED, incident -> incident.setClosedAt(new Date()), request.getContent().trim(), null);
    }

    private OperationsIncident transition(Long id, IncidentActionRequest request, String eventType,
                                          List<String> allowed, String target,
                                          Consumer<OperationsIncident> changes, String content,
                                          Map<String, Object> payload) {
        OperationsIncident incident = getById(id);
        OperationsIncidentEvent duplicate = events.selectOne(new LambdaQueryWrapper<OperationsIncidentEvent>()
                .eq(OperationsIncidentEvent::getIncidentId, id)
                .eq(OperationsIncidentEvent::getRequestId, request.getRequestId()));
        if (duplicate != null) {
            if (!eventType.equals(duplicate.getEventType())) {
                throw new ServiceException("requestId已用于其他事件操作", HttpStatus.CONFLICT);
            }
            return incident;
        }
        if (!allowed.contains(incident.getStatus())) {
            throw new ServiceException("当前状态 " + incident.getStatus() + " 不允许执行此操作", HttpStatus.CONFLICT);
        }
        String from = incident.getStatus();
        int oldVersion = incident.getVersion() == null ? 0 : incident.getVersion();
        changes.accept(incident);
        incident.setStatus(target);
        incident.setVersion(oldVersion + 1);
        incident.setUpdateBy(SecurityUtils.getUsername());
        incident.setUpdateTime(new Date());
        int updated = baseMapper.update(incident, new LambdaUpdateWrapper<OperationsIncident>()
                .eq(OperationsIncident::getId, id)
                .eq(OperationsIncident::getStatus, from)
                .eq(OperationsIncident::getVersion, oldVersion));
        if (updated != 1) throw new ServiceException("事件已被其他操作更新，请刷新后重试", HttpStatus.CONFLICT);
        append(incident, eventType, from, target, request.getRequestId(), trim(content, MAX_CONTENT), payload);
        return incident;
    }

    private void append(OperationsIncident incident, String eventType, String from, String to,
                        String requestId, String content, Map<String, Object> payload) {
        append(incident, eventType, from, to, requestId, content, payload,
                "USER", SecurityUtils.getUserId(), SecurityUtils.getUsername());
    }

    private void append(OperationsIncident incident, String eventType, String from, String to,
                        String requestId, String content, Map<String, Object> payload,
                        String actorType, Long actorId, String actorName) {
        OperationsIncidentEvent event = new OperationsIncidentEvent();
        event.setIncidentId(incident.getId());
        event.setGarageId(incident.getGarageId());
        event.setEventType(eventType);
        event.setFromStatus(from);
        event.setToStatus(to);
        event.setActorType(actorType);
        event.setActorId(actorId);
        event.setActorName(actorName);
        event.setContent(content);
        event.setPayloadJson(payload == null ? null : JSON.toJSONString(payload));
        event.setRequestId(requestId);
        event.setOccurredAt(new Date());
        if (events.insert(event) != 1) throw new IllegalStateException("事件时间线保存失败");
    }

    private void requireCurrentAssignee(Long id) {
        OperationsIncident incident = getById(id);
        Long userId = SecurityUtils.getUserId();
        if (!SecurityUtils.isAdmin(userId) && !Objects.equals(userId, incident.getAssigneeId())) {
            throw new ServiceException("仅当前责任人可以执行该处理操作", HttpStatus.FORBIDDEN);
        }
    }

    private static void requireRequestId(IncidentActionRequest request) {
        if (request == null || StringUtils.isEmpty(request.getRequestId()) || request.getRequestId().length() > 64) {
            throw new IllegalArgumentException("requestId须为1至64字符");
        }
    }

    private static void requireActionContent(IncidentActionRequest request, String label) {
        requireRequestId(request);
        if (StringUtils.isEmpty(request.getContent()) || request.getContent().trim().length() > MAX_CONTENT) {
            throw new IllegalArgumentException(label + "须为1至1000字符");
        }
    }

    private static String contentOrDefault(IncidentActionRequest request, String fallback) {
        return StringUtils.isEmpty(request.getContent()) ? fallback : trim(request.getContent(), MAX_CONTENT);
    }

    private static String trimOrDefault(String value, String fallback, int max) {
        return StringUtils.isEmpty(value) ? fallback : trim(value, max);
    }

    private static String trim(String value, int max) {
        String result = value == null ? "" : value.trim();
        return result.length() <= max ? result : result.substring(0, max);
    }

    private static String mapLevel(String alarmLevel) {
        if ("3".equals(alarmLevel) || "CRITICAL".equalsIgnoreCase(alarmLevel)) return "CRITICAL";
        if ("2".equals(alarmLevel) || "MAJOR".equalsIgnoreCase(alarmLevel)) return "MAJOR";
        return "WARN";
    }
}
