package cn.wolfcode.business.config;

import cn.wolfcode.business.domain.OperationsIncident;
import cn.wolfcode.business.mapper.OperationsIncidentMapper;
import cn.wolfcode.business.service.OperationsIncidentService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.List;

@Component
@ConditionalOnProperty(prefix = "parkops.incident", name = "sla-enabled", havingValue = "true")
public class IncidentSlaCoordinator {
    private static final Logger log = LoggerFactory.getLogger(IncidentSlaCoordinator.class);
    private final OperationsIncidentMapper incidents;
    private final OperationsIncidentService service;

    public IncidentSlaCoordinator(OperationsIncidentMapper incidents, OperationsIncidentService service) {
        this.incidents = incidents;
        this.service = service;
    }

    @Scheduled(fixedDelayString = "${parkops.incident.sla-scan-delay-ms:60000}",
            initialDelayString = "${parkops.incident.sla-scan-delay-ms:60000}")
    public void scan() {
        Date now = new Date();
        List<OperationsIncident> responseDue = incidents.selectList(new LambdaQueryWrapper<OperationsIncident>()
                .isNotNull(OperationsIncident::getResponseDueAt)
                .le(OperationsIncident::getResponseDueAt, now)
                .isNull(OperationsIncident::getRespondedAt)
                .notIn(OperationsIncident::getStatus, OperationsIncident.CLOSED, OperationsIncident.CANCELLED,
                        OperationsIncident.RESOLVED)
                .last("LIMIT 100"));
        for (OperationsIncident incident : responseDue) safelyMark(incident.getId(), true);

        List<OperationsIncident> resolveDue = incidents.selectList(new LambdaQueryWrapper<OperationsIncident>()
                .isNotNull(OperationsIncident::getResolveDueAt)
                .le(OperationsIncident::getResolveDueAt, now)
                .isNull(OperationsIncident::getResolvedAt)
                .notIn(OperationsIncident::getStatus, OperationsIncident.CLOSED, OperationsIncident.CANCELLED,
                        OperationsIncident.RESOLVED)
                .last("LIMIT 100"));
        for (OperationsIncident incident : resolveDue) safelyMark(incident.getId(), false);
    }

    private void safelyMark(Long id, boolean responseBreach) {
        try {
            service.markSlaBreach(id, responseBreach);
        } catch (RuntimeException e) {
            log.error("运营事件SLA超时升级失败，incidentId={}, responseBreach={}", id, responseBreach, e);
        }
    }
}
