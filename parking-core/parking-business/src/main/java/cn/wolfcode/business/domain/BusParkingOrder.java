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
 * 停车订单实体类
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName("bus_parking_order")
public class BusParkingOrder implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String PAY_UNPAID = "0";
    public static final String PAY_PAID = "1";
    public static final String PAY_REFUNDED = "2";

    public static final String STATUS_ACTIVE = "0";
    public static final String STATUS_COMPLETED = "1";
    public static final String STATUS_CANCELLED = "2";

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("order_no")
    private String orderNo;

    @TableField("garage_id")
    private Long garageId;

    @TableField("spot_id")
    private Long spotId;

    @TableField("plate_no")
    private String plateNo;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("entry_time")
    private Date entryTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("exit_time")
    private Date exitTime;

    @TableField("parking_duration")
    private Integer parkingDuration;

    @TableField("rule_id")
    private Long ruleId;

    @TableField("total_fee")
    private BigDecimal totalFee;

    @TableField("paid_fee")
    private BigDecimal paidFee;

    @TableField("pay_status")
    private String payStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("pay_time")
    private Date payTime;

    @TableField("pay_type")
    private String payType;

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
    private String spotCode;

    @TableField(exist = false)
    private String garageName;

    @TableField(exist = false)
    private String searchBeginTime;

    @TableField(exist = false)
    private String searchEndTime;
}
