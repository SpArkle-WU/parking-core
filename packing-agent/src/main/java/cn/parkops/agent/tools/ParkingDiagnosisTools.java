package cn.parkops.agent.tools;

import cn.parkops.agent.agent.AbstractAgent;
import cn.parkops.agent.client.ParkingBusinessClient;
import cn.parkops.agent.client.ParkingBusinessOperations;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;
import cn.parkops.agent.monitor.AgentRuntimeMetrics;

import java.time.Instant;

/** Read-only evidence tools for device diagnosis. */
@Component
public class ParkingDiagnosisTools {
    private final ParkingBusinessOperations business;
    @Autowired private AgentRuntimeMetrics metrics = new AgentRuntimeMetrics();

    public ParkingDiagnosisTools(ParkingBusinessOperations business) {
        this.business = business;
    }

    @Tool(description = "查询指定车库的设备清单，用于判断设备在线、故障和维护状态。garageId必须来自用户表达或车库列表结果。")
    public ToolResult listDevices(@ToolParam(description = "正整数车库ID") Long garageId, ToolContext context) {
        metrics.recordToolCall();
        return new ToolResult("parking-core:/business/device/list", observedAt(),
                business.devices(authorization(context), positiveGarageId(garageId)));
    }

    @Tool(description = "查询指定车库的传感器清单及最后上报状态。garageId必须来自用户表达或车库列表结果。")
    public ToolResult listSensors(@ToolParam(description = "正整数车库ID") Long garageId, ToolContext context) {
        metrics.recordToolCall();
        return new ToolResult("parking-core:/business/sensor/list", observedAt(),
                business.sensors(authorization(context), positiveGarageId(garageId)));
    }

    @Tool(description = "查询指定车库最近的传感器采样记录，可按sensorId缩小范围；仅用于诊断分析。")
    public ToolResult listSensorData(@ToolParam(description = "正整数车库ID") Long garageId,
                                     @ToolParam(description = "可选的正整数传感器ID") Long sensorId,
                                     ToolContext context) {
        metrics.recordToolCall();
        if (sensorId != null && sensorId <= 0) throw new IllegalArgumentException("sensorId必须是正整数");
        return new ToolResult("parking-core:/business/sensorData/list", observedAt(),
                business.sensorData(authorization(context), positiveGarageId(garageId), sensorId));
    }

    @Tool(description = "查询指定车库当前处于ACTIVE状态的告警事件，作为故障诊断证据。")
    public ToolResult listActiveAlarms(@ToolParam(description = "正整数车库ID") Long garageId, ToolContext context) {
        metrics.recordToolCall();
        return new ToolResult("parking-core:/business/alarmEvent", observedAt(),
                business.activeAlarms(authorization(context), positiveGarageId(garageId)));
    }

    private static long positiveGarageId(Long garageId) {
        if (garageId == null || garageId <= 0) throw new IllegalArgumentException("garageId必须是正整数");
        return garageId;
    }

    private static String observedAt() { return Instant.now().toString(); }

    private static String authorization(ToolContext context) {
        Object value = context.getContext().get(AbstractAgent.AUTHORIZATION_CONTEXT);
        if (!(value instanceof String authorization)) throw new IllegalStateException("缺少服务端身份上下文");
        ParkingBusinessClient.requireBearer(authorization);
        return authorization;
    }
}
