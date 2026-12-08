package cn.wolfcode.business.config;

import cn.wolfcode.business.domain.AlarmLifecycleChanged;
import cn.wolfcode.business.domain.IncidentDispatchRule;
import cn.wolfcode.business.domain.OperationsIncident;
import cn.wolfcode.business.mapper.AlarmEventMapper;
import cn.wolfcode.business.service.IncidentDispatchRuleService;
import cn.wolfcode.business.service.OperationsIncidentService;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.*;

class IncidentAutomationCoordinatorTest {
    @Test
    void activeAlarmCreatesAndDispatchesIncident() {
        AlarmEventMapper alarms = mock(AlarmEventMapper.class);
        OperationsIncidentService incidents = mock(OperationsIncidentService.class);
        IncidentDispatchRuleService rules = mock(IncidentDispatchRuleService.class);
        IncidentAutomationCoordinator coordinator = new IncidentAutomationCoordinator(alarms, incidents, rules);
        OperationsIncident incident = new OperationsIncident();
        incident.setId(100L);
        incident.setGarageId(2L);
        incident.setIncidentType("DEVICE_ALARM");
        incident.setLevel("CRITICAL");
        incident.setStatus(OperationsIncident.OPEN);
        IncidentDispatchRule rule = new IncidentDispatchRule();
        rule.setId(7L);
        when(incidents.createFromAlarmSystem(11L, "alarm-event-11")).thenReturn(incident);
        when(rules.findBest(2L, "DEVICE_ALARM", "CRITICAL")).thenReturn(rule);

        coordinator.afterAlarmCommit(new AlarmLifecycleChanged(11L, "ACTIVE"));

        verify(incidents).autoAssign(100L, rule);
    }

    @Test
    void recoveredAlarmDoesNotCreateIncident() {
        OperationsIncidentService incidents = mock(OperationsIncidentService.class);
        IncidentAutomationCoordinator coordinator = new IncidentAutomationCoordinator(
                mock(AlarmEventMapper.class), incidents, mock(IncidentDispatchRuleService.class));
        coordinator.afterAlarmCommit(new AlarmLifecycleChanged(11L, "RECOVERED"));
        verifyNoInteractions(incidents);
    }
}
