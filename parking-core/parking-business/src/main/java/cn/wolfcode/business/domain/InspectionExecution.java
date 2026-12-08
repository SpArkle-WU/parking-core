package cn.wolfcode.business.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import java.util.Date;

@Data
@TableName("ops_inspection_execution")
public class InspectionExecution {
    @TableId private Long orderId;
    private Long garageId;
    private Long resolutionId;
    private Long alarmId;
    private String inspectionItems;
    private String executionStatus;
    private String verificationStatus;
    private String executionResults;
    private Long executorUserId;
    private Long verifiedBy;
    private String verificationContent;
    private Integer version;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") private Date startedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") private Date completedAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") private Date verifiedAt;
}
