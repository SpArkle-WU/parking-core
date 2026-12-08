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

@Component
public class ParkingQueryTools {
    private final ParkingBusinessOperations business;
    @Autowired private AgentRuntimeMetrics metrics = new AgentRuntimeMetrics();

    public ParkingQueryTools(ParkingBusinessOperations business) {
        this.business = business;
    }

    @Tool(description = "查询当前用户有权限查看的停车库列表。用户没有指定车库时先调用此工具。")
    public ToolResult listGarages(ToolContext context) {
        metrics.recordToolCall();
        return new ToolResult("parking-core:/business/parkingGarage/list", observedAt(),
                business.garages(authorization(context)));
    }

    @Tool(description = "查询指定车库的车位及实时占用状态。garageId必须来自用户表达或车库列表工具结果。")
    public ToolResult listParkingSpots(
            @ToolParam(description = "正整数车库ID") Long garageId, ToolContext context) {
        metrics.recordToolCall();
        return new ToolResult("parking-core:/business/parkingSpot/list", observedAt(),
                business.parkingSpots(authorization(context), positiveGarageId(garageId)));
    }

    @Tool(description = "查询指定车库的设备清单及当前状态。garageId必须来自用户表达或车库列表工具结果。")
    public ToolResult listDevices(
            @ToolParam(description = "正整数车库ID") Long garageId, ToolContext context) {
        metrics.recordToolCall();
        return new ToolResult("parking-core:/business/device/list", observedAt(),
                business.devices(authorization(context), positiveGarageId(garageId)));
    }

    @Tool(description = "查询指定车库当前处于ACTIVE状态的告警事件。")
    public ToolResult listActiveAlarms(
            @ToolParam(description = "正整数车库ID") Long garageId, ToolContext context) {
        metrics.recordToolCall();
        return new ToolResult("parking-core:/business/alarmEvent", observedAt(),
                business.activeAlarms(authorization(context), positiveGarageId(garageId)));
    }

    private static long positiveGarageId(Long garageId) {
        if (garageId == null || garageId <= 0) throw new IllegalArgumentException("garageId必须是正整数");
        return garageId;
    }

    private static String observedAt() {
        return Instant.now().toString();
    }

    private static String authorization(ToolContext context) {
        Object value = context.getContext().get(AbstractAgent.AUTHORIZATION_CONTEXT);
        if (!(value instanceof String authorization)) throw new IllegalStateException("缺少服务端身份上下文");
        ParkingBusinessClient.requireBearer(authorization);
        return authorization;
    }
}
