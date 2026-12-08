package cn.wolfcode.business.dto;

import cn.wolfcode.business.domain.OperationsIncident;
import cn.wolfcode.business.domain.OperationsIncidentEvent;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class IncidentDetail {
    private OperationsIncident incident;
    private List<OperationsIncidentEvent> timeline;
}
