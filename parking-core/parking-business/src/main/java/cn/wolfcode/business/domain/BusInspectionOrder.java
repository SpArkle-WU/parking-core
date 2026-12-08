package cn.wolfcode.business.domain;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * 设备巡检工单实体类
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName("bus_inspection_order")
public class BusInspectionOrder implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final Integer STATUS_INIT = 0;
    public static final Integer STATUS_IN_PROGRESS = 1;
    public static final Integer STATUS_PASS = 2;
    public static final Integer STATUS_REJECT = 3;
    public static final Integer STATUS_CANCEL = 4;

    public static final Integer FLOW_AUDIT_TYPE = 3;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("order_no")
    private String orderNo;

    @TableField("device_id")
    private Long deviceId;

    @TableField("garage_id")
    private Long garageId;

    @TableField("inspection_type")
    private String inspectionType;

    @TableField("priority")
    private String priority;

    @TableField("description")
    private String description;

    @TableField("assignee_id")
    private Long assigneeId;

    @TableField("assignee_name")
    private String assigneeName;

    @TableField("instance_id")
    private String instanceId;

    @TableField("status")
    private Integer status;

    @TableField("inspection_result")
    private String inspectionResult;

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
    private String deviceName;

    @TableField(exist = false)
    private String garageName;

    @TableField(exist = false)
    private java.util.List<cn.wolfcode.business.dto.InspectionCheckItem> inspectionItems;
}
