package cn.wolfcode.business.mapper;

import cn.wolfcode.business.domain.BusBpmnInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface BusBpmnInfoMapper {

    /**
     * 查询流程列表
     * @param busBpmnInfo 流程图
     * @return 结果
     */
    List<BusBpmnInfo> selectBusBpmnInfoList(BusBpmnInfo busBpmnInfo);

    /**
     * 插入流程部署
     * @param busBpmnInfo 流程部署
     */
    int insertBpmnInfo(BusBpmnInfo busBpmnInfo);


    /**
     * 根据类型删除
     * @param bpmnType 类型
     */
    void deleteBpmnInfoByType(Integer bpmnType);

    /**
     * 根据Id搜索
     * @param id Id
     */
     BusBpmnInfo selectBusBpmnInfoById(Long id);

    /**
     *  根据id删除流程定义(该流程定义下无流程实例)
     * @param id id
     */


    /**
     *  根据id删除bus_bpmn_info 记录
     * @param id id
     */
    int deleteBpmnInfoById(Long id);

    /**
     * 根据流程类型搜索流程对象
     * @param BPmnAuditType  审核类型
     * @return 结果
     */
    BusBpmnInfo selectBusBpmnInfoByBpmnType(@Param("bpmnType") Integer bpmnType);
}
