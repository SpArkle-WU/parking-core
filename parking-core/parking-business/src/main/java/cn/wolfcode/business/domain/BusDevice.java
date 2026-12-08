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
 * 设备实体类
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName("bus_device")
public class BusDevice implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String TYPE_CAMERA = "01";
    public static final String TYPE_EXHAUST_FAN = "02";
    public static final String TYPE_WATER_PUMP = "03";
    public static final String TYPE_VOICE_BROADCAST = "04";
    public static final String TYPE_GATE = "05";
    public static final String TYPE_FIRE_HYDRANT = "06";

    public static final String STATUS_NORMAL = "0";
    public static final String STATUS_FAULT = "1";
    public static final String STATUS_REPAIRING = "2";
    public static final String STATUS_SCRAPPED = "3";

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("garage_id")
    private Long garageId;

    @TableField("area_id")
    private Long areaId;

    @TableField("device_name")
    private String deviceName;

    @TableField("device_type")
    private String deviceType;

    @TableField("device_code")
    private String deviceCode;

    @TableField("location")
    private String location;

    @TableField("ip_address")
    private String ipAddress;

    @TableField("status")
    private String status;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField("install_date")
    private Date installDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField("warranty_date")
    private Date warrantyDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField("last_maintenance")
    private Date lastMaintenance;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField("next_maintenance")
    private Date nextMaintenance;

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
