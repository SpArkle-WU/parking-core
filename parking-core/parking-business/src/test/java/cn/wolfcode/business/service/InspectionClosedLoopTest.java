package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.*;
import cn.wolfcode.business.dto.*;
import cn.wolfcode.business.mapper.*;
import cn.wolfcode.business.security.GarageAccess;
import cn.wolfcode.common.core.domain.entity.SysUser;
import cn.wolfcode.common.core.domain.model.LoginUser;
import com.alibaba.fastjson2.JSON;
import org.junit.jupiter.api.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class InspectionClosedLoopTest {
    InspectionExecutionMapper executions;
    BusInspectionOrderMapper orders;
    AlarmEventMapper alarms;
    AlarmResolutionRecordMapper records;
    GarageAccess access;
    InspectionExecutionService executionService;
    AlarmResolutionRecordService resolutions;
    IBusInspectionOrderService orderService;
    BusInspectionOrder order;
    AlarmResolutionRecord record;
    InspectionExecution execution;
    AlarmEvent alarm;

    @BeforeEach void setup() {
        login(7);
        executions = mock(InspectionExecutionMapper.class); orders = mock(BusInspectionOrderMapper.class);
        alarms = mock(AlarmEventMapper.class); records = mock(AlarmResolutionRecordMapper.class); access = mock(GarageAccess.class);
        executionService = new InspectionExecutionService(executions, orders, access);
        resolutions = new AlarmResolutionRecordService(alarms, orders);
        orderService = mock(IBusInspectionOrderService.class);
        ReflectionTestUtils.setField(resolutions, "baseMapper", records);
        ReflectionTestUtils.setField(resolutions, "garageAccess", access);
        ReflectionTestUtils.setField(resolutions, "orderService", orderService);
        ReflectionTestUtils.setField(resolutions, "executionService", executionService);
        order = draft(); order.setId(88L); order.setStatus(BusInspectionOrder.STATUS_INIT);
        record = new AlarmResolutionRecord(); record.setId(11L); record.setAlarmId(5L); record.setGarageId(2L);
        record.setDeviceId(17L); record.setOperatorUserId(7L); record.setStatus("DRAFT");
        record.setKnowledgeReferences("[{\"citation\":\"manual/v2\"}]");
        alarm = new AlarmEvent(); alarm.setId(5L); alarm.setGarageId(2L); alarm.setDeviceId(17L); alarm.setStatus("ACTIVE");
        when(records.selectOne(any())).thenReturn(record);
        when(records.updateById(any())).thenReturn(1);
        when(alarms.selectOne(any())).thenReturn(alarm);
        when(orders.selectById(any())).thenReturn(order);
        when(orderService.createIdempotently(any())).thenReturn(order);
        when(executions.selectById(any())).thenAnswer(call -> execution);
        when(executions.insert(any())).thenAnswer(call -> { execution = call.getArgument(0); return 1; });
        when(executions.update(any(), any())).thenAnswer(call -> { execution = call.getArgument(0); return 1; });
    }
    @AfterEach void cleanup() { SecurityContextHolder.clearContext(); }

    @Test void confirmCopiesRelationsAndChecklistAndRetryDoesNotCreateAgain() {
        resolutions.confirmInspection(11L, draft());
        assertEquals("ORDER_CREATED", record.getStatus());
        assertEquals(88L, record.getInspectionOrderId());
        assertEquals(5L, execution.getAlarmId()); assertEquals(11L, execution.getResolutionId());
        assertTrue(execution.getInspectionItems().contains("断电检查接线"));
        alarm.setStatus("RECOVERED"); // retry of committed transaction still returns its original result
        BusInspectionOrder changed = draft(); changed.setDescription("替换已确认内容");
        assertThrows(IllegalArgumentException.class, () -> resolutions.confirmInspection(11L, changed));
        resolutions.confirmInspection(11L, draft());
        verify(orderService, times(1)).createIdempotently(any());
        verify(executions, times(1)).insert(any());
    }

    @Test void wrongOwnerRecoveredAlarmDeviceMismatchAndUnknownReferenceRejectBeforeWrite() {
        login(8);
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> resolutions.confirmInspection(11L, draft()));
        login(7); alarm.setStatus("RECOVERED");
        assertThrows(IllegalArgumentException.class, () -> resolutions.confirmInspection(11L, draft()));
        alarm.setStatus("ACTIVE");
        BusInspectionOrder wrong = draft(); wrong.setDeviceId(999L);
        assertThrows(IllegalArgumentException.class, () -> resolutions.confirmInspection(11L, wrong));
        BusInspectionOrder invalid = draft(); invalid.getInspectionItems().get(0).setCitationIds(Collections.singletonList("invented"));
        assertThrows(IllegalArgumentException.class, () -> resolutions.confirmInspection(11L, invalid));
        verifyNoInteractions(orderService); verify(executions, never()).insert(any());
    }

    @Test void approvalExecutionAndIndependentVerificationAreSeparate() {
        resolutions.confirmInspection(11L, draft());
        assertEquals("DRAFT", executionService.progress(88L).get("approvalStatus"));
        assertThrows(IllegalArgumentException.class, () -> executionService.start(88L, action(0)));
        order.setStatus(BusInspectionOrder.STATUS_PASS);
        assertEquals("NOT_STARTED", executionService.progress(88L).get("executionStatus"));
        executionService.start(88L, action(0));
        assertEquals("IN_PROGRESS", execution.getExecutionStatus());
        assertThrows(IllegalArgumentException.class, () -> executionService.complete(88L, action(1)));
        InspectionActionRequest completed = action(1); completed.setResults(Collections.singletonList(result("V1", "PASS")));
        executionService.complete(88L, completed);
        assertEquals("WAITING_VERIFY", execution.getVerificationStatus());
        InspectionActionRequest verify = action(2); verify.setPassed(true); verify.setContent("供电恢复，逐项核对证据一致");
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> executionService.verify(88L, verify));
        login(8); executionService.verify(88L, verify);
        assertEquals("PASSED", execution.getVerificationStatus()); assertEquals(8L, execution.getVerifiedBy());
        assertEquals("ACTIVE", alarm.getStatus()); // field verification does not close source alarm
        assertThrows(IllegalArgumentException.class, () -> executionService.verify(88L, verify));
    }

    @Test void failedItemCannotPassVerificationAndFailedReviewReturnsForRework() {
        resolutions.confirmInspection(11L, draft()); order.setStatus(2);
        executionService.start(88L, action(0));
        InspectionActionRequest completed = action(1); completed.setResults(Collections.singletonList(result("V1", "UNVERIFIED")));
        executionService.complete(88L, completed); login(8);
        InspectionActionRequest review = action(2); review.setPassed(true); review.setContent("现场未核实");
        assertThrows(IllegalArgumentException.class, () -> executionService.verify(88L, review));
        review.setPassed(false); executionService.verify(88L, review);
        assertEquals("NOT_STARTED", execution.getExecutionStatus()); assertEquals("FAILED", execution.getVerificationStatus());
        executionService.start(88L, action(3)); assertEquals("PENDING", execution.getVerificationStatus());
    }

    @Test void concurrentVersionConflictDoesNotPretendSuccessAndScopeIsEnforced() {
        resolutions.confirmInspection(11L, draft()); order.setStatus(2);
        doReturn(0).when(executions).update(any(), any());
        assertThrows(IllegalStateException.class, () -> executionService.start(88L, action(0)));
        doThrow(new org.springframework.security.access.AccessDeniedException("no access")).when(access).require(2L);
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> executionService.progress(88L));
    }

    @Test void genericEditAndDeleteCannotBreakConfirmedEvidenceRelations() {
        resolutions.confirmInspection(11L, draft());
        BusInspectionOrder edited = new BusInspectionOrder(); edited.setDescription("跳过原检查项");
        assertThrows(IllegalArgumentException.class, () -> executionService.requireEvidenceUnchanged(order, edited));
        assertThrows(IllegalArgumentException.class, () -> executionService.requireDeletable(88L));
    }

    @Test void legacyLinkCannotBypassChecklistAndAdminCannotVerifyOwnExecution() {
        assertThrows(IllegalArgumentException.class, () -> resolutions.linkInspectionOrder(11L, 88L));
        assertEquals("DRAFT", record.getStatus());
        resolutions.confirmInspection(11L, draft()); order.setStatus(BusInspectionOrder.STATUS_PASS);
        login(1); executionService.start(88L, action(0));
        InspectionActionRequest completed = action(1);
        completed.setResults(Collections.singletonList(result("V1", "PASS")));
        executionService.complete(88L, completed);
        InspectionActionRequest review = action(2); review.setPassed(true); review.setContent("管理员现场核对");
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> executionService.verify(88L, review));
        login(8); executionService.verify(88L, review);
        assertEquals("PASSED", execution.getVerificationStatus());
    }

    private static BusInspectionOrder draft() {
        BusInspectionOrder value = new BusInspectionOrder(); value.setOrderNo("AI1234567890"); value.setGarageId(2L); value.setDeviceId(17L);
        value.setDescription("人工验证电源"); value.setInspectionType("1"); value.setPriority("1");
        InspectionCheckItem item = new InspectionCheckItem(); item.setId("V1"); item.setAction("断电检查接线");
        item.setExpectedResult("接线牢固"); item.setCitationIds(Collections.singletonList("manual/v2"));
        value.setInspectionItems(Collections.singletonList(item)); return value;
    }
    private static InspectionActionRequest action(int version) { InspectionActionRequest r = new InspectionActionRequest(); r.setVersion(version); return r; }
    private static InspectionActionRequest.CheckResult result(String id, String outcome) {
        InspectionActionRequest.CheckResult r = new InspectionActionRequest.CheckResult(); r.setItemId(id); r.setOutcome(outcome); r.setEvidence("记录现场接线照片并测量供电"); return r;
    }
    private static void login(long id) {
        SysUser user = new SysUser(); user.setUserId(id); user.setUserName("user-" + id);
        LoginUser login = new LoginUser(user, null); login.setUserId(id);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(login, null));
    }
}
