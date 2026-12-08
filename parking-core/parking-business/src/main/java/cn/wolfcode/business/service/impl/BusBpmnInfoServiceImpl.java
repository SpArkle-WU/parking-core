package cn.wolfcode.business.service.impl;

import cn.wolfcode.business.domain.BusBpmnInfo;
import cn.wolfcode.business.domain.BusInspectionOrder;
import cn.wolfcode.business.mapper.BusBpmnInfoMapper;
import cn.wolfcode.business.service.IBusBpmnInfoService;
import cn.wolfcode.business.util.DateUtil;
import cn.wolfcode.common.utils.StringUtils;
import org.activiti.bpmn.model.BpmnModel;
import org.activiti.engine.HistoryService;
import org.activiti.engine.RepositoryService;
import org.activiti.engine.RuntimeService;
import org.activiti.engine.repository.Deployment;
import org.activiti.engine.repository.ProcessDefinition;
import org.activiti.image.impl.DefaultProcessDiagramGenerator;
import org.apache.commons.io.FilenameUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;

@Service
public class BusBpmnInfoServiceImpl implements IBusBpmnInfoService {

    @Autowired
    private BusBpmnInfoMapper busBpmnInfoMapper;
    @Autowired
    private RepositoryService repositoryService;
    @Autowired
    private RuntimeService runtimeService;
    @Autowired
    private HistoryService historyService;

    /**
     * 查询流程列表
     *
     * @param busBpmnInfo 流程图
     * @return 结果
     */
    @Override
    public List<BusBpmnInfo> selectBusBpmnInfo(BusBpmnInfo busBpmnInfo) {

        busBpmnInfo.setBpmnType(BusInspectionOrder.FLOW_AUDIT_TYPE);

        // 高级时间搜索
        // 1.获取end时间 --> 前端获取 "endDeployTime" key值
        String endDeployTime = (String) busBpmnInfo.getParams().get("endDeployTime");
        if (endDeployTime != null) {
            // 使用工具类转换为Date类型
            Date date = DateUtil.parseDate(endDeployTime, "yyyy-MM-dd HH:mm:ss");
            // 使用calendar类进行加一天减一秒
            Calendar instance = Calendar.getInstance();
            instance.setTime(date);
            instance.add(Calendar.DAY_OF_YEAR, 1);
            instance.add(Calendar.SECOND, -1);
            Date endTime = instance.getTime();
            // 工具类转换为String类型
            String time = DateUtil.parseString(endTime, "yyyy-MM-dd HH:mm:ss");
            // 设置回参数,会替换掉原本的endDeployTime
            busBpmnInfo.getParams().put("endDeployTime", time);
        }
        return busBpmnInfoMapper.selectBusBpmnInfoList(busBpmnInfo);
    }

    /**
     * 文件上传
     *
     * @param file      传入文件
     * @param bpmnLabel 文件名
     * @param bpmnType  文件类型
     * @param info      文件备注
     */
    @Override
    @Transactional
    public int deploy(MultipartFile file, String bpmnLabel, Integer bpmnType, String info) throws IOException {

        // 1.参数合理化判断
        if (file == null || file.getSize() == 0 || bpmnType == null) {
            throw new RuntimeException("非法参数");
        }
        if (!BusInspectionOrder.FLOW_AUDIT_TYPE.equals(bpmnType)) {
            throw new IllegalArgumentException("仅支持设备巡检流程");
        }
        // 2.文件大小验证
        if (file.getSize() > 1024 * 1024 * 5) {
            throw new RuntimeException("文件不能大于5MB");
        }
        // 3.文件格式验证
        String originalFilename = file.getOriginalFilename();
        String fileExtendName = FilenameUtils.getExtension(originalFilename);
        if (!("xml".equalsIgnoreCase(fileExtendName) || "bpmn".equalsIgnoreCase(fileExtendName))) {
            throw new RuntimeException("文件类型必须为 XML 或者 BPMN");
        }
        // 4. 流程部署
        Deployment deploy = repositoryService.createDeployment()
                .addInputStream(originalFilename, file.getInputStream())
                .deploy();

        // 5.将部署信息存储到bpmnInfo表
        BusBpmnInfo busBpmnInfo = new BusBpmnInfo();
        busBpmnInfo.setBpmnLabel(originalFilename);
        busBpmnInfo.setBpmnType(bpmnType);
        busBpmnInfo.setDeployTime(deploy.getDeploymentTime());

        busBpmnInfo.setInfo(info);
        // 6.根据流程部署Id查询流程定义
        ProcessDefinition processDefinition = repositoryService.createProcessDefinitionQuery()
                .deploymentId(deploy.getId())
                .singleResult();

        busBpmnInfo.setProcessDefinitionKey(processDefinition.getKey());
        busBpmnInfo.setVersion(processDefinition.getVersion());

        // 7.只保留最高版本 --> 只删bus_bpmn_info记录
        busBpmnInfoMapper.deleteBpmnInfoByType(bpmnType);
        // 8.将流程部署插入数据库
        return busBpmnInfoMapper.insertBpmnInfo(busBpmnInfo);

    }

    /**
     * 查看流程文件或流程图
     *
     * @param id   busInfo表中id
     * @param type 流程类型 (xml 或者 png)
     * @return 根据不同类型显示文件还是图片
     */
    @Override
    public InputStream readResource(Long id, String type) {

        // 参数合理化验证
        if (id == null || StringUtils.isEmpty(type)) {
            throw new RuntimeException("非法参数");
        }

        // 2.根据id查询busBpmnInfo对象并验证
        BusBpmnInfo busBpmnInfo = busBpmnInfoMapper.selectBusBpmnInfoById(id);
        if (busBpmnInfo == null || !BusInspectionOrder.FLOW_AUDIT_TYPE.equals(busBpmnInfo.getBpmnType())) {
            throw new RuntimeException("非法参数");
        }

        // 3.查询流程定义
        // 获取流程定义key --> 表busInfo和表act_re_prodef的关联字段
        String processDefinitionKey = busBpmnInfo.getProcessDefinitionKey();
        if (StringUtils.isEmpty(processDefinitionKey)) {
            throw new RuntimeException("流程定义Key为空");
        }
        // 根据repositoryService查询流程定义 --> 表prodef
        ProcessDefinition processDefinition = repositoryService.createProcessDefinitionQuery()
                .processDefinitionKey(processDefinitionKey)
                .latestVersion()
                .singleResult();

        if (processDefinition == null) {
            throw new RuntimeException("流程定义不存在");
        }

        // 4.获取部署deploymentId和资源文件名resourceName
        String deploymentId = processDefinition.getDeploymentId();
        String resourceName = processDefinition.getResourceName();

        // 5.根据传入的type类型使用repositoryService取出文件或是图片
        if ("xml".equalsIgnoreCase(type)) {
            return repositoryService.getResourceAsStream(deploymentId, resourceName);
        } else {
            // 引入画图工具
            DefaultProcessDiagramGenerator defaultProcessDiagramGenerator = new DefaultProcessDiagramGenerator();
            BpmnModel bpmnModel = repositoryService.getBpmnModel(processDefinition.getId());
            InputStream inputStream = defaultProcessDiagramGenerator.generateDiagram
                    (
                            bpmnModel,
                            Collections.emptyList(),
                            Collections.emptyList(),
                            "宋体",
                            "宋体",
                            "宋体"
                    );
            return inputStream;
        }
    }

    /**
     * Remove only unused inspection deployments; preserve process history.
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteBusInfoById(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("流程 ID 不能为空");
        }
        BusBpmnInfo info = busBpmnInfoMapper.selectBusBpmnInfoById(id);
        if (info == null || !BusInspectionOrder.FLOW_AUDIT_TYPE.equals(info.getBpmnType())) {
            throw new IllegalArgumentException("仅支持设备巡检流程");
        }
        String key = info.getProcessDefinitionKey();
        if (StringUtils.isEmpty(key)) {
            throw new IllegalStateException("流程定义 Key 为空");
        }
        if (runtimeService.createProcessInstanceQuery().processDefinitionKey(key).count() > 0
                || historyService.createHistoricProcessInstanceQuery().processDefinitionKey(key).count() > 0) {
            throw new IllegalStateException("流程已有运行实例或历史记录，请部署新版本，不可删除");
        }
        ProcessDefinition definition = repositoryService.createProcessDefinitionQuery()
                .processDefinitionKey(key).latestVersion().singleResult();
        if (definition != null) {
            // Non-cascading deletion also rejects instances created after the checks.
            repositoryService.deleteDeployment(definition.getDeploymentId(), false);
        }
        return busBpmnInfoMapper.deleteBpmnInfoById(id);
    }
}
