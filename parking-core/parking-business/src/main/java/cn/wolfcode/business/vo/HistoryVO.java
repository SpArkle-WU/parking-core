package cn.wolfcode.business.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Getter;
import lombok.Setter;

import java.util.Date;

@Getter
@Setter
public class HistoryVO {
    /**
     * 任务名称
     */
    private String taskName ;
    /**
     * 开始时间 格式化为yyyy-MM-dd HH:mm:ss后端给前端展示使用@JsonFormat
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date startTime ;
    /**
     * 结束时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date endTime;
    /**
     * 持续时间毫秒
     */
    private Long durationInMillis;
    /**
     * 备注
     */
    private String comment;
}
