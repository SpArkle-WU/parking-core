package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.BusInspectionOrder;
import cn.wolfcode.business.dto.AuditTaskDTO;
import cn.wolfcode.business.vo.HistoryVO;
import cn.wolfcode.common.core.domain.AjaxResult;
import com.baomidou.mybatisplus.extension.service.IService;

import java.io.InputStream;
import java.util.List;

public interface IBusInspectionOrderService extends IService<BusInspectionOrder> {
    List<BusInspectionOrder> selectOrderList(BusInspectionOrder order);
    BusInspectionOrder createIdempotently(BusInspectionOrder order);
    AjaxResult submitAudit(Long id, Long assigneeId);
    AjaxResult retract(Long id);
    List<BusInspectionOrder> todoTaskList(BusInspectionOrder order);
    List<BusInspectionOrder> doneTaskList(BusInspectionOrder order);
    AjaxResult completeTask(AuditTaskDTO auditTaskDTO);
    List<HistoryVO> historyTaskList(String instanceId);
    InputStream getProcessImage(String instanceId);
}
