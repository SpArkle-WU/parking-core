package cn.wolfcode.business.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.util.Date;

@Data
@TableName("ops_incident_event")
public class OperationsIncidentEvent {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private Long incidentId;
    private Long garageId;
    private String eventType;
    private String fromStatus;
    private String toStatus;
    private String actorType;
    private Long actorId;
    private String actorName;
    private String content;
    private String payloadJson;
    private String requestId;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date occurredAt;
}
