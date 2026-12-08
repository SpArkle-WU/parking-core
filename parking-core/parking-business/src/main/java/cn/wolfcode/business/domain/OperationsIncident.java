package cn.wolfcode.business.domain;

import cn.wolfcode.common.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Date;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ops_incident")
public class OperationsIncident extends BaseEntity {
    public static final String OPEN = "OPEN";
    public static final String ASSIGNED = "ASSIGNED";
    public static final String IN_PROGRESS = "IN_PROGRESS";
    public static final String WAITING_VERIFY = "WAITING_VERIFY";
    public static final String RESOLVED = "RESOLVED";
    public static final String CLOSED = "CLOSED";
    public static final String CANCELLED = "CANCELLED";

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String incidentNo;
    private Long garageId;
    private String incidentType;
    private String level;
    private String status;
    private String title;
    private String description;
    private String sourceType;
    private Long sourceId;
    private String ruleCode;
    private Long deviceId;
    private Long sensorId;
    private Long spotId;
    private Long orderId;
    private Long assigneeId;
    private String assigneeName;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") private Date responseDueAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") private Date resolveDueAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") private Date respondedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") private Date resolvedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") private Date closedAt;
    private String slaStatus;
    private Integer version;
}
