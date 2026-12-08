package cn.wolfcode.business.dto;

import lombok.Data;

@Data
public class IncidentActionRequest {
    private String requestId;
    private String content;
    private Long assigneeId;
    private String assigneeName;
    private Boolean approved;
}
