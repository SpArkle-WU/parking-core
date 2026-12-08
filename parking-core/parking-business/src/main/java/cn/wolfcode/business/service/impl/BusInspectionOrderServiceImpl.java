package cn.wolfcode.business.service.impl;

import cn.wolfcode.business.domain.BusBpmnInfo;
import cn.wolfcode.business.domain.BusInspectionOrder;
import cn.wolfcode.business.dto.AuditTaskDTO;
import cn.wolfcode.business.mapper.BusBpmnInfoMapper;
import cn.wolfcode.business.mapper.BusInspectionOrderMapper;
import cn.wolfcode.business.service.IBusInspectionOrderService;
import cn.wolfcode.business.service.InspectionExecutionService;
import cn.wolfcode.business.util.ParkingFeeUtil;
import cn.wolfcode.business.vo.HistoryVO;
import cn.wolfcode.common.core.domain.AjaxResult;
import cn.wolfcode.common.core.domain.entity.SysUser;
import cn.wolfcode.common.exception.ServiceException;
import cn.wolfcode.common.utils.SecurityUtils;
import cn.wolfcode.common.utils.StringUtils;
import cn.wolfcode.system.mapper.SysUserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import cn.wolfcode.business.security.GarageScopedService;
import org.activiti.bpmn.model.BpmnModel;
import org.activiti.engine.*;
import org.activiti.engine.history.HistoricTaskInstance;
import org.activiti.engine.runtime.ProcessInstance;
import org.activiti.engine.task.Comment;
import org.activiti.engine.task.Task;
import org.activiti.image.impl.DefaultProcessDiagramGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.util.*;

@Service
@Transactional
public class BusInspectionOrderServiceImpl
        extends GarageScopedService<BusInspectionOrderMapper, BusInspectionOrder>
        implements IBusInspectionOrderService {

    @Autowired
    private BusInspectionOrderMapper busInspectionOrderMapper;
    @Autowired
    private BusBpmnInfoMapper busBpmnInfoMapper;
    @Autowired
    private SysUserMapper sysUserMapper;
    @Autowired
    private RuntimeService runtimeService;
    @Autowired
    private RepositoryService repositoryService;
    @Autowired
    private TaskService taskService;
    @Autowired
    private HistoryService historyService;
    @Autowired private InspectionExecutionService executionService;

    @Override
    public List<BusInspectionOrder> selectOrderList(BusInspectionOrder order) {
        LambdaQueryWrapper<BusInspectionOrder> wrapper = new LambdaQueryWrapper<>();
        if (order.getGarageId() != null) {
            wrapper.eq(BusInspectionOrder::getGarageId, order.getGarageId());
        }
        if (order.getDeviceId() != null) {
            wrapper.eq(BusInspectionOrder::getDeviceId, order.getDeviceId());
        }
        if (StringUtils.isNotEmpty(order.getOrderNo())) {
            wrapper.like(BusInspectionOrder::getOrderNo, order.getOrderNo());
        }
        if (order.getStatus() != null) {
            wrapper.eq(BusInspectionOrder::getStatus, order.getStatus());
        }
        if (StringUtils.isNotEmpty(order.getInspectionType())) {
            wrapper.eq(BusInspectionOrder::getInspectionType, order.getInspectionType());
        }
        wrapper.orderByDesc(BusInspectionOrder::getCreateTime);
        return list(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BusInspectionOrder createIdempotently(BusInspectionOrder order) {
        if (order == null || StringUtils.isEmpty(order.getOrderNo())) {
            throw new IllegalArgumentException("工单编号不能为空");
        }
        BusInspectionOrder existing = busInspectionOrderMapper.selectOne(new LambdaQueryWrapper<BusInspectionOrder>()
                .eq(BusInspectionOrder::getOrderNo, order.getOrderNo()));
        if (existing != null) {
            garageAccess.require(existing.getGarageId());
            if (!Objects.equals(existing.getGarageId(), order.getGarageId())
                    || !Objects.equals(existing.getDeviceId(), order.getDeviceId())
                    || !Objects.equals(existing.getDescription(), order.getDescription())
                    || !Objects.equals(existing.getInspectionType(), order.getInspectionType())
                    || !Objects.equals(existing.getPriority(), order.getPriority())) {
                throw new IllegalArgumentException("工单编号已被其他业务占用");
            }
            if (order.getInspectionItems() != null && !order.getInspectionItems().isEmpty())
                executionService.initialize(existing, null, null, order.getInspectionItems());
            return existing;
        }
        if (!save(order)) throw new IllegalStateException("巡检工单创建失败");
        if (order.getInspectionItems() != null && !order.getInspectionItems().isEmpty())
            executionService.initialize(order, null, null, order.getInspectionItems());
        return order;
    }

    @Override
    public boolean save(BusInspectionOrder order) {
        order.setStatus(BusInspectionOrder.STATUS_INIT);
        order.setInstanceId(null);
        order.setCreateBy(SecurityUtils.getUsername());
        if (order.getOrderNo() == null) {
            order.setOrderNo(ParkingFeeUtil.generateInspectionNo());
        }
        if (order.getStatus() == null) {
            order.setStatus(BusInspectionOrder.STATUS_INIT);
        }
        if (order.getCreateBy() == null) {
            order.setCreateBy(SecurityUtils.getUsername());
        }
        if (order.getCreateTime() == null) {
            order.setCreateTime(new Date());
        }
        return super.save(order);
    }

    @Override
    public AjaxResult submitAudit(Long id, Long assigneeId) {
        if (id == null || assigneeId == null) {
            throw new RuntimeException("工单ID和审批人ID不能为空");
        }
        BusInspectionOrder order = getById(id);
        if (order == null) {
            throw new RuntimeException("工单不存在: " + id);
        }
        if (!BusInspectionOrder.STATUS_INIT.equals(order.getStatus())) {
            throw new RuntimeException("非初始化状态的工单不允许发起审核");
        }

        BusBpmnInfo bpmnInfo = busBpmnInfoMapper.selectBusBpmnInfoByBpmnType(BusInspectionOrder.FLOW_AUDIT_TYPE);
        if (bpmnInfo == null) {
            throw new ServiceException("找不到设备巡检审批流程,请先部署流程");
        }

        Map<String, Object> variables = new HashMap<>();
        if (!garageAccess.canAccess(assigneeId, order.getGarageId())) {
            throw new org.springframework.security.access.AccessDeniedException("审批人没有该车库权限");
        }
        variables.put("assigneeId", assigneeId.toString());

        ProcessInstance instance = runtimeService.startProcessInstanceByKey(
                bpmnInfo.getProcessDefinitionKey(),
                String.valueOf(order.getId()),
                variables
        );

        order.setInstanceId(instance.getId());
        order.setAssigneeId(assigneeId);
        SysUser assignee = sysUserMapper.selectUserById(assigneeId);
        if (assignee != null) {
            order.setAssigneeName(assignee.getNickName());
        }
        order.setStatus(BusInspectionOrder.STATUS_IN_PROGRESS);
        order.setUpdateBy(SecurityUtils.getUsername());
        order.setUpdateTime(new Date());
        busInspectionOrderMapper.updateById(order);

        return AjaxResult.success("巡检工单审核已发起");
    }

    @Override
    public AjaxResult retract(Long id) {
        BusInspectionOrder order = getById(id);
        if (order == null) {
            throw new RuntimeException("工单不存在");
        }
        if (!BusInspectionOrder.STATUS_IN_PROGRESS.equals(order.getStatus())) {
            throw new RuntimeException("非审核中状态不允许撤回");
        }
        if (StringUtils.isNotEmpty(order.getInstanceId())) {
            runtimeService.deleteProcessInstance(order.getInstanceId(), "用户撤回");
        }
        order.setStatus(BusInspectionOrder.STATUS_CANCEL);
        order.setUpdateBy(SecurityUtils.getUsername());
        order.setUpdateTime(new Date());
        busInspectionOrderMapper.updateById(order);
        return AjaxResult.success("撤回成功");
    }

    @Override
    public List<BusInspectionOrder> todoTaskList(BusInspectionOrder order) {
        Long userId = SecurityUtils.getUserId();
        BusBpmnInfo bpmnInfo = busBpmnInfoMapper.selectBusBpmnInfoByBpmnType(BusInspectionOrder.FLOW_AUDIT_TYPE);
        if (bpmnInfo == null) {
            throw new ServiceException("找不到巡检审批流程");
        }
        List<Task> taskList = taskService.createTaskQuery()
                .processDefinitionKey(bpmnInfo.getProcessDefinitionKey())
                .taskAssignee(userId.toString())
                .list();
        if (taskList == null || taskList.isEmpty()) {
            return Collections.emptyList();
        }
        List<BusInspectionOrder> result = new ArrayList<>();
        for (Task task : taskList) {
            ProcessInstance instance = runtimeService.createProcessInstanceQuery()
                    .processInstanceId(task.getProcessInstanceId()).singleResult();
            if (instance == null) continue;
            String businessKey = instance.getBusinessKey();
            if (businessKey == null) continue;
            BusInspectionOrder insp = busInspectionOrderMapper.selectById(Long.valueOf(businessKey));
            if (insp != null && garageAccess.canAccess(userId, insp.getGarageId())) {
                insp.setInstanceId(instance.getId());
                result.add(insp);
            }
        }
        return result;
    }

    @Override
    public List<BusInspectionOrder> doneTaskList(BusInspectionOrder order) {
        Long userId = SecurityUtils.getUserId();
        SysUser user = sysUserMapper.selectUserById(userId);
        String nickName = user != null ? user.getNickName() : SecurityUtils.getUsername();

        LambdaQueryWrapper<BusInspectionOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(BusInspectionOrder::getRemark, nickName);
        wrapper.ne(BusInspectionOrder::getStatus, BusInspectionOrder.STATUS_INIT);
        wrapper.ne(BusInspectionOrder::getStatus, BusInspectionOrder.STATUS_IN_PROGRESS);
        wrapper.orderByDesc(BusInspectionOrder::getUpdateTime);
        return list(wrapper);
    }

    @Override
    public AjaxResult completeTask(AuditTaskDTO auditTaskDTO) {
        if (auditTaskDTO == null || auditTaskDTO.getId() == null) {
            throw new RuntimeException("参数错误");
        }
        BusInspectionOrder order = getById(auditTaskDTO.getId());
        if (order == null) {
            throw new RuntimeException("工单不存在");
        }
        if (!BusInspectionOrder.STATUS_IN_PROGRESS.equals(order.getStatus())) {
            throw new RuntimeException("非审核中状态不允许审批");
        }

        Long userId = SecurityUtils.getUserId();
        Task task = taskService.createTaskQuery()
                .processInstanceId(order.getInstanceId())
                .taskAssignee(String.valueOf(userId))
                .singleResult();
        if (task == null) {
            throw new RuntimeException("当前用户无审批任务");
        }

        boolean isPass = auditTaskDTO.getAuditStatus() != null
                && auditTaskDTO.getAuditStatus().equals(2);

        SysUser user = sysUserMapper.selectUserById(userId);
        String nickName = user != null ? user.getNickName() : SecurityUtils.getUsername();
        StringBuffer comment = new StringBuffer();
        comment.append("审核人:").append(nickName).append(";")
                .append("结果:[").append(isPass ? "通过" : "拒绝").append("];")
                .append("意见:").append(auditTaskDTO.getInfo() != null ? auditTaskDTO.getInfo() : "");

        taskService.addComment(task.getId(), order.getInstanceId(), comment.toString());

        Map<String, Object> map = new HashMap<>();
        map.put("isPass", isPass);
        runtimeService.setVariables(order.getInstanceId(), map);
        taskService.complete(task.getId(), map);

        order.setRemark(comment.toString());
        order.setUpdateBy(SecurityUtils.getUsername());
        order.setUpdateTime(new Date());
        if (isPass) {
            List<Task> remaining = taskService.createTaskQuery()
                    .processInstanceId(order.getInstanceId()).list();
            if (remaining.isEmpty()) {
                order.setStatus(BusInspectionOrder.STATUS_PASS);
            }
        } else {
            order.setStatus(BusInspectionOrder.STATUS_REJECT);
        }
        busInspectionOrderMapper.updateById(order);
        return AjaxResult.success("审批完成!");
    }

    @Override
    public List<HistoryVO> historyTaskList(String instanceId) {
        requireInstanceAccess(instanceId);
        if (StringUtils.isEmpty(instanceId)) {
            return Collections.emptyList();
        }
        List<HistoricTaskInstance> list = historyService.createHistoricTaskInstanceQuery()
                .processInstanceId(instanceId).list();
        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }
        List<HistoryVO> result = new ArrayList<>();
        for (HistoricTaskInstance hti : list) {
            HistoryVO vo = new HistoryVO();
            vo.setTaskName(hti.getName());
            vo.setStartTime(hti.getStartTime());
            vo.setEndTime(hti.getEndTime());
            vo.setDurationInMillis(hti.getDurationInMillis());
            List<Comment> comments = taskService.getTaskComments(hti.getId());
            if (comments != null && !comments.isEmpty()) {
                vo.setComment(comments.get(0).getFullMessage());
            }
            result.add(vo);
        }
        return result;
    }

    @Override
    public InputStream getProcessImage(String instanceId) {
        requireInstanceAccess(instanceId);
        if (StringUtils.isEmpty(instanceId)) {
            throw new RuntimeException("流程实例ID不能为空");
        }
        try {
            DefaultProcessDiagramGenerator gen = new DefaultProcessDiagramGenerator();
            String font = "Arial";

            ProcessInstance instance = runtimeService.createProcessInstanceQuery()
                    .processInstanceId(instanceId).singleResult();
            if (instance == null) {
                List<HistoricTaskInstance> histList = historyService.createHistoricTaskInstanceQuery()
                        .processInstanceId(instanceId).list();
                if (histList != null && !histList.isEmpty()) {
                    BpmnModel model = repositoryService.getBpmnModel(histList.get(0).getProcessDefinitionId());
                    if (model != null) {
                        return gen.generateDiagram(model, Collections.emptyList(),
                                Collections.emptyList(), font, font, font);
                    }
                }
                throw new RuntimeException("流程实例不存在");
            }

            BpmnModel bpmnModel = repositoryService.getBpmnModel(instance.getProcessDefinitionId());
            if (bpmnModel == null) {
                throw new RuntimeException("无法获取流程模型");
            }

            List<Task> taskList = taskService.createTaskQuery()
                    .processInstanceId(instanceId).list();
            List<String> activeIds = new ArrayList<>();
            for (Task task : taskList) {
                if (task.getExecutionId() != null) {
                    List<String> ids = runtimeService.getActiveActivityIds(task.getExecutionId());
                    if (ids != null) activeIds.addAll(ids);
                }
            }
            return gen.generateDiagram(bpmnModel, activeIds,
                    Collections.emptyList(), font, font, font);
        } catch (Exception e) {
            throw new RuntimeException("生成流程图失败: " + e.getMessage(), e);
        }
    }
    private void requireInstanceAccess(String instanceId) {
        if (StringUtils.isEmpty(instanceId)) throw new IllegalArgumentException("流程实例不能为空");
        BusInspectionOrder order = busInspectionOrderMapper.selectOne(new LambdaQueryWrapper<BusInspectionOrder>()
                .eq(BusInspectionOrder::getInstanceId, instanceId));
        if (order == null) throw new IllegalArgumentException("巡检流程不存在");
        garageAccess.require(order.getGarageId());
    }

    @Override
    public boolean updateById(BusInspectionOrder order) {
        BusInspectionOrder previous = getById(order.getId());
        if (!BusInspectionOrder.STATUS_INIT.equals(previous.getStatus())) throw new IllegalArgumentException("仅草稿可直接编辑");
        executionService.requireEvidenceUnchanged(previous, order);
        order.setStatus(BusInspectionOrder.STATUS_INIT);
        order.setInstanceId(null);
        order.setCreateBy(null);
        order.setCreateTime(null);
        order.setUpdateBy(SecurityUtils.getUsername());
        order.setUpdateTime(new Date());
        return super.updateById(order);
    }

    @Override
    public boolean removeByIds(java.util.Collection<? extends java.io.Serializable> ids) {
        for (java.io.Serializable id : ids) {
            if (!BusInspectionOrder.STATUS_INIT.equals(getById(id).getStatus())) throw new IllegalArgumentException("仅草稿可删除");
            executionService.requireDeletable(Long.valueOf(id.toString()));
        }
        return super.removeByIds(ids);
    }
}
