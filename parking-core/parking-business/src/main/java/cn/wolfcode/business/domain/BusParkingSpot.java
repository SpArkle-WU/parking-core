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
 * 车位实体类
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName("bus_parking_spot")
public class BusParkingSpot implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_FREE = "0";
    public static final String STATUS_OCCUPIED = "1";
    public static final String STATUS_MAINTENANCE = "2";
    public static final String STATUS_RESERVED = "3";

    public static final String SPOT_TYPE_NORMAL = "0";
    public static final String SPOT_TYPE_VIP = "1";
    public static final String SPOT_TYPE_DISABLED = "2";
    public static final String SPOT_TYPE_CHARGING = "3";

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("garage_id")
    private Long garageId;

    @TableField("area_id")
    private Long areaId;

    @TableField("spot_code")
    private String spotCode;

    @TableField("spot_type")
    private String spotType;

    @TableField("status")
    private String status;

    @TableField("sensor_id")
    private Long sensorId;

    @TableField("plate_no")
    private String plateNo;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("entry_time")
    private Date entryTime;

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

    @TableField(exist = false)
    private String areaName;
}
