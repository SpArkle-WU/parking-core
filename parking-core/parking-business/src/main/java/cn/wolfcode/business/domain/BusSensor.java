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
 * 传感器实体类
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName("bus_sensor")
public class BusSensor implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String TYPE_INFRARED = "01";
    public static final String TYPE_TEMP_HUMIDITY = "02";
    public static final String TYPE_SMOKE = "03";
    public static final String TYPE_WATER_LEVEL = "04";
    public static final String TYPE_THERMAL = "05";
    public static final String TYPE_CAMERA = "06";

    public static final String STATUS_ONLINE = "0";
    public static final String STATUS_OFFLINE = "1";
    public static final String STATUS_FAULT = "2";

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("garage_id")
    private Long garageId;

    @TableField("device_id")
    private Long deviceId;

    @TableField("area_id")
    private Long areaId;

    @TableField("spot_id")
    private Long spotId;

    @TableField("sensor_name")
    private String sensorName;

    @TableField("sensor_type")
    private String sensorType;

    @TableField("device_code")
    private String deviceCode;

    @TableField("api_key")
    private String apiKey;

    @TableField("location")
    private String location;

    @TableField("threshold_warn")
    private BigDecimal thresholdWarn;

    @TableField("threshold_alarm")
    private BigDecimal thresholdAlarm;

    @TableField("status")
    private String status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("last_report_time")
    private Date lastReportTime;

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
    private String spotCode;
}
