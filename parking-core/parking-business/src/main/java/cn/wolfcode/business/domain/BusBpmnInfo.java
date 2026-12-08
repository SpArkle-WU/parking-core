package cn.wolfcode.business.domain;

import cn.wolfcode.common.annotation.Excel;
import cn.wolfcode.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Getter;
import lombok.Setter;

import java.util.Date;

@Getter
@Setter
public class BusBpmnInfo extends BaseEntity {

    /**
     * 流程Id
     */
    @Excel(name = "流程Id")
    private Long id;
    /**
     * 流程名称
     */
    @Excel(name = "流程名称")
    private String bpmnLabel;
    /**
     * 流程类型
     */
    @Excel(name = "流程类型")
    private Integer bpmnType;
    /**
     * 流程部署key
     */
    @Excel(name = "流程流程部署key")
    private String processDefinitionKey;
    /**
     * 部署时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Excel(name = "流程部署时间")
    private Date deployTime;
    /**
     * 部署版本
     */
    @Excel(name = "流程部署版本")
    private Integer version;
    /**
     * 部署备注
     */
    @Excel(name = "流程部署备注")
    private String info;

}
