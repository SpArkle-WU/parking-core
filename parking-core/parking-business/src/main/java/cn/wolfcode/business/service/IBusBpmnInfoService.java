package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.BusBpmnInfo;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

public interface IBusBpmnInfoService {

    /**
     * 查询流程列表
     * @param busBpmnInfo 流程图
     * @return 结果
     */
    List<BusBpmnInfo> selectBusBpmnInfo(BusBpmnInfo busBpmnInfo);

    /**
     * 文件上传
     *
     * @param file      传入的文件
     * @param bpmnLabel 文件名
     * @param bpmnType  文件类型
     * @param info      文件备注
     */
    int deploy(MultipartFile file, String bpmnLabel, Integer bpmnType, String info) throws IOException;

    /**
     * 查看流程文件或流程图
     *
     * @param id   busInfo表中id
     * @param type 流程类型 (xml 或者 png)
     * @return 根据不同类型显示文件还是图片
     */
    InputStream readResource(Long id, String type);

    /**
     *  流程撤销 --> 删除对应流程定义和bus_bpmn_info记录
     * @param id 流程定义bus_bpmn_info 表id
     * @return 结果
     */
    int deleteBusInfoById(Long id);
}
