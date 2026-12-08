package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.AlarmEvent;
import cn.wolfcode.business.domain.OperationsIncident;
import cn.wolfcode.business.domain.OperationsIncidentEvent;
import cn.wolfcode.business.domain.IncidentDispatchRule;
import cn.wolfcode.business.dto.IncidentActionRequest;
import cn.wolfcode.business.mapper.AlarmEventMapper;
import cn.wolfcode.business.mapper.OperationsIncidentEventMapper;
import cn.wolfcode.business.mapper.OperationsIncidentMapper;
import cn.wolfcode.business.security.AssetIntegrity;
import cn.wolfcode.business.security.GarageAccess;
import cn.wolfcode.common.constant.HttpStatus;
import cn.wolfcode.common.core.domain.entity.SysUser;
import cn.wolfcode.common.core.domain.model.LoginUser;
import cn.wolfcode.common.exception.ServiceException;
import cn.wolfcode.system.mapper.SysUserMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class OperationsIncidentServiceTest {
    private OperationsIncidentService service;
    private OperationsIncidentMapper incidents;
    private AlarmEventMapper alarms;
    private OperationsIncidentEventMapper events;
    private GarageAccess garageAccess;
    private SysUserMapper users;
    private final AtomicReference<OperationsIncident> current = new AtomicReference<>();
    private final AtomicReference<OperationsIncidentEvent> lastEvent = new AtomicReference<>();

    @BeforeEach
    void setup() {
        incidents = mock(OperationsIncidentMapper.class);
        alarms = mock(AlarmEventMapper.class);
        events = mock(OperationsIncidentEventMapper.class);
        garageAccess = mock(GarageAccess.class);
        users = mock(SysUserMapper.class);
        IncidentSlaPolicyService slaPolicies = mock(IncidentSlaPolicyService.class);
        service = new OperationsIncidentService(alarms, events, users, slaPolicies);
        ReflectionTestUtils.setField(service, "baseMapper", incidents);
        ReflectionTestUtils.setField(service, "garageAccess", garageAccess);
        ReflectionTestUtils.setField(service, "assetIntegrity", mock(AssetIntegrity.class));

        SysUser user = new SysUser();
        user.setUserId(20L);
        user.setUserName("operator");
        LoginUser login = new LoginUser(user, null);
        login.setUserId(20L);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(login, null));

        when(incidents.selectById(any())).thenAnswer(invocation -> current.get());
        when(incidents.insert(any())).thenAnswer(invocation -> {
            OperationsIncident value = invocation.getArgument(0);
            value.setId(100L);
            current.set(value);
            return 1;
        });
        when(incidents.update(any(), any())).thenReturn(1);
        when(events.insert(any())).thenAnswer(invocation -> {
            OperationsIncidentEvent value = invocation.getArgument(0);
            value.setId(200L);
            lastEvent.set(value);
            return 1;
        });
        when(events.selectOne(any())).thenAnswer(invocation -> lastEvent.get());
        when(garageAccess.canAccess(anyLong(), anyLong())).thenReturn(true);
        SysUser assignee = new SysUser();
        assignee.setUserId(30L);
        assignee.setUserName("worker");
        assignee.setNickName("值班员");
        assignee.setStatus("0");
        assignee.setDelFlag("0");
        when(users.selectUserById(30L)).thenReturn(assignee);
    }

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createFromAlarmCopiesTrustedScopeAndAppendsTimeline() {
        AlarmEvent alarm = new AlarmEvent();
        alarm.setId(11L);
        alarm.setGarageId(2L);
        alarm.setDeviceId(3L);
        alarm.setSensorId(4L);
        alarm.setRuleCode("THRESHOLD");
        alarm.setStatus("ACTIVE");
        alarm.setAlarmLevel("3");
        alarm.setLastValue("88");
        when(alarms.selectOne(any())).thenReturn(alarm);
        when(incidents.selectOne(any())).thenReturn(null);

        OperationsIncident created = service.createFromAlarm(11L, request("create-11", "排风设备高温"));

        assertEquals(2L, created.getGarageId());
        assertEquals("CRITICAL", created.getLevel());
        assertEquals(OperationsIncident.OPEN, created.getStatus());
        assertEquals(3L, created.getDeviceId());
        assertEquals("CREATED", lastEvent.get().getEventType());
        assertEquals("create-11", lastEvent.get().getRequestId());
        verify(garageAccess, atLeastOnce()).require(2L);
    }

    @Test
    void repeatedRequestIdDoesNotRepeatTransitionOrTimeline() {
        OperationsIncident incident = incident(OperationsIncident.OPEN);
        current.set(incident);
        IncidentActionRequest request = request("assign-1", null);
        request.setAssigneeId(30L);

        service.assign(incident.getId(), request);
        assertEquals(OperationsIncident.ASSIGNED, incident.getStatus());
        assertEquals(1, incident.getVersion());
        service.assign(incident.getId(), request);

        verify(incidents, times(1)).update(any(), any());
        verify(events, times(1)).insert(any());
    }

    @Test
    void invalidStateReturnsConflictWithoutWritingTimeline() {
        current.set(incident(OperationsIncident.OPEN));
        ServiceException error = assertThrows(ServiceException.class,
                () -> service.start(100L, request("start-1", "开始处理")));
        assertEquals(HttpStatus.CONFLICT, error.getCode());
        verify(incidents, never()).update(any(), any());
        verify(events, never()).insert(any());
    }

    @Test
    void assignmentRejectsUnknownOrUnauthorizedUser() {
        current.set(incident(OperationsIncident.OPEN));
        IncidentActionRequest request = request("assign-invalid", null);
        request.setAssigneeId(99L);
        assertThrows(IllegalArgumentException.class, () -> service.assign(100L, request));
        verify(incidents, never()).update(any(), any());
    }

    @Test
    void resolveVerifyAndCloseRequireExplicitSteps() {
        OperationsIncident incident = incident(OperationsIncident.IN_PROGRESS);
        current.set(incident);
        service.resolve(100L, request("resolve-1", "设备已恢复并完成现场检查"));
        assertEquals(OperationsIncident.WAITING_VERIFY, incident.getStatus());
        lastEvent.set(null);

        IncidentActionRequest verify = request("verify-1", "复核通过");
        verify.setApproved(true);
        service.verify(100L, verify);
        assertEquals(OperationsIncident.RESOLVED, incident.getStatus());
        lastEvent.set(null);

        service.close(100L, request("close-1", "闭环完成"));
        assertEquals(OperationsIncident.CLOSED, incident.getStatus());
        assertNotNull(incident.getClosedAt());
        verify(events, times(3)).insert(any());
    }

    @Test
    void automaticAssignmentUsesTrustedRuleAndSystemActor() {
        OperationsIncident incident = incident(OperationsIncident.OPEN);
        current.set(incident);
        IncidentDispatchRule rule = new IncidentDispatchRule();
        rule.setId(7L);
        rule.setRuleCode("GARAGE_2_ALARM");
        rule.setAssigneeId(30L);

        service.autoAssign(100L, rule);

        assertEquals(OperationsIncident.ASSIGNED, incident.getStatus());
        assertEquals(30L, incident.getAssigneeId());
        assertEquals("AUTO_ASSIGNED", lastEvent.get().getEventType());
        assertEquals("SYSTEM", lastEvent.get().getActorType());
        assertEquals("auto-assign-100-7", lastEvent.get().getRequestId());
    }

    private static IncidentActionRequest request(String id, String content) {
        IncidentActionRequest request = new IncidentActionRequest();
        request.setRequestId(id);
        request.setContent(content);
        return request;
    }

    private static OperationsIncident incident(String status) {
        OperationsIncident incident = new OperationsIncident();
        incident.setId(100L);
        incident.setGarageId(2L);
        incident.setAssigneeId(20L);
        incident.setStatus(status);
        incident.setVersion(0);
        return incident;
    }
}
