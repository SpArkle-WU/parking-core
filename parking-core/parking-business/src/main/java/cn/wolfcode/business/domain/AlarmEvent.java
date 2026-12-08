package cn.wolfcode.business.domain;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.util.Date;

@Data
@TableName("ops_alarm_event")
public class AlarmEvent {
    @TableId(type = IdType.AUTO) private Long id;
    private Long garageId;
    private Long sensorId;
    private Long deviceId;
    private String ruleCode;
    private String alarmLevel;
    private String status;
    private Date firstTime;
    private Date lastTime;
    private Date recoveredTime;
    private Date closedTime;
    private Long closedBy;
    private String closeReason;
    private String lastValue;
    private Long sampleCount;
}
