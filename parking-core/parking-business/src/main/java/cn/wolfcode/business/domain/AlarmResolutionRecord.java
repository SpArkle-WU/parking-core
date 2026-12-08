package cn.wolfcode.business.domain;

import cn.wolfcode.common.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Date;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ops_alarm_resolution")
public class AlarmResolutionRecord extends BaseEntity {
    public static final String DRAFT = "DRAFT";
    public static final String ORDER_CREATED = "ORDER_CREATED";

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private Long alarmId;
    private Long garageId;
    private Long deviceId;
    private Long operatorUserId;
    private String alarmSnapshot;
    private String diagnosisContent;
    private String knowledgeReferences;
    private String status;
    private Long inspectionOrderId;
    private Long confirmedBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date confirmedTime;
}
