package cn.wolfcode.business.dto;

import lombok.Data;

/**
 * 接收前端传递的审核信息
 */
@Data
public class AuditTaskDTO {

    private Long id;
    private Integer auditStatus;
    private String info;
}
