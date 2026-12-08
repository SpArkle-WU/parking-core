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
 * 传感器数据实体类
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName("bus_sensor_data")
public class BusSensorData implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String ALARM_NORMAL = "0";
    public static final String ALARM_WARNING = "1";
    public static final String ALARM_DANGER = "2";
    public static final String ALARM_EMERGENCY = "3";

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("sensor_id")
    private Long sensorId;

    @TableField("garage_id")
    private Long garageId;

    @TableField("sensor_type")
    private String sensorType;

    @TableField("data_value")
    private String dataValue;

    @TableField("extra_data")
    private String extraData;

    @TableField("alarm_level")
    private String alarmLevel;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("report_time")
    private Date reportTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    private Date createTime;

    @TableField(exist = false)
    private Map<String, Object> params = new HashMap<>();

    @TableField(exist = false)
    private String sensorName;

    @TableField(exist = false)
    private String sensorLocation;
}
