package cn.wolfcode.business.domain;

import cn.wolfcode.common.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ops_incident_dispatch_rule")
public class IncidentDispatchRule extends BaseEntity {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String ruleCode;
    private Long garageId;
    private String incidentType;
    private String level;
    private Long assigneeId;
    private Integer priority;
    private Boolean enabled;
}
