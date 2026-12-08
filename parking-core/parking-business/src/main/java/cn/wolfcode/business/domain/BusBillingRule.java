package cn.wolfcode.business.domain;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * 计费规则实体类
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName("bus_billing_rule")
public class BusBillingRule implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_ENABLED = "0";
    public static final String STATUS_DISABLED = "1";

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("garage_id")
    private Long garageId;

    @TableField("rule_name")
    private String ruleName;

    @TableField("free_minutes")
    private Integer freeMinutes;

    @TableField("base_fee")
    private BigDecimal baseFee;

    @TableField("base_hours")
    private Integer baseHours;

    @TableField("hourly_rate")
    private BigDecimal hourlyRate;

    @TableField("daily_max")
    private BigDecimal dailyMax;

    @TableField("night_rate")
    private BigDecimal nightRate;

    @TableField("night_start")
    private String nightStart;

    @TableField("night_end")
    private String nightEnd;

    @TableField("spot_type")
    private String spotType;

    @TableField("status")
    private String status;

    @TableLogic(value = "0", delval = "1")
    @TableField("is_delete")
    private String isDelete;

    @TableField("create_by")
    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    private Date createTime;

    @TableField("update_by")
    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("update_time")
    private Date updateTime;

    @TableField("remark")
    private String remark;

    @TableField(exist = false)
    private Map<String, Object> params = new HashMap<>();

    @TableField(exist = false)
    private String garageName;
}
