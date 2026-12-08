package cn.wolfcode.business.config;

import cn.wolfcode.business.domain.AlarmEvent;
import cn.wolfcode.business.domain.AlarmLifecycleChanged;
import cn.wolfcode.business.domain.IncidentDispatchRule;
import cn.wolfcode.business.domain.OperationsIncident;
import cn.wolfcode.business.mapper.AlarmEventMapper;
import cn.wolfcode.business.service.IncidentDispatchRuleService;
import cn.wolfcode.business.service.OperationsIncidentService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

@Component
@ConditionalOnProperty(prefix = "parkops.incident", name = "automation-enabled", havingValue = "true")
public class IncidentAutomationCoordinator {
    private static final Logger log = LoggerFactory.getLogger(IncidentAutomationCoordinator.class);
    private final AlarmEventMapper alarms;
    private final OperationsIncidentService incidents;
    private final IncidentDispatchRuleService rules;

    public IncidentAutomationCoordinator(AlarmEventMapper alarms, OperationsIncidentService incidents,
                                         IncidentDispatchRuleService rules) {
        this.alarms = alarms;
        this.incidents = incidents;
        this.rules = rules;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void afterAlarmCommit(AlarmLifecycleChanged event) {
        if (!"ACTIVE".equals(event.getStatus())) return;
        process(event.getAlarmId(), "alarm-event-" + event.getAlarmId());
    }

    @Scheduled(fixedDelayString = "${parkops.incident.reconcile-delay-ms:60000}", initialDelayString = "${parkops.incident.reconcile-delay-ms:60000}")
    public void reconcileActiveAlarms() {
        List<AlarmEvent> active = alarms.selectList(new LambdaQueryWrapper<AlarmEvent>()
                .eq(AlarmEvent::getStatus, "ACTIVE").orderByAsc(AlarmEvent::getId).last("LIMIT 100"));
        for (AlarmEvent alarm : active) process(alarm.getId(), "alarm-reconcile-" + alarm.getId());
    }

    void process(Long alarmId, String requestId) {
        try {
            OperationsIncident incident = incidents.createFromAlarmSystem(alarmId, requestId);
            if (incident == null || !OperationsIncident.OPEN.equals(incident.getStatus())) return;
            IncidentDispatchRule rule = rules.findBest(incident.getGarageId(), incident.getIncidentType(), incident.getLevel());
            if (rule != null) incidents.autoAssign(incident.getId(), rule);
        } catch (RuntimeException e) {
            log.error("运营事件自动建单或派单失败，alarmId={}", alarmId, e);
        }
    }
}
