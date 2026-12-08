package cn.wolfcode.business.domain;

import cn.wolfcode.common.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ops_sla_policy")
public class IncidentSlaPolicy extends BaseEntity {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String policyCode;
    private Long garageScopeId;
    private String incidentType;
    private String level;
    private Integer responseMinutes;
    private Integer resolveMinutes;
    private String escalationPlanJson;
    private Boolean autoReassign;
    private Boolean enabled;
    private Integer version;
}
