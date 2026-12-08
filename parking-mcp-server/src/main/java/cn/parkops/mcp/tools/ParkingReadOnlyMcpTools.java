package cn.parkops.mcp.tools;

import cn.parkops.mcp.client.ParkingCoreClient;
import cn.parkops.mcp.security.McpRequestContext;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Component
public class ParkingReadOnlyMcpTools {
    private final ParkingCoreClient core;

    public ParkingReadOnlyMcpTools(ParkingCoreClient core) { this.core = core; }

    @Tool(description = "查询当前登录用户有权限查看的停车库列表。只读操作。")
    public Object listGarages(ToolContext context) { return core.garages(authorization(context)); }

    @Tool(description = "查询指定车库的车位及占用状态。garageId必须来自用户输入或车库列表结果。只读操作。")
    public Object listParkingSpots(@ToolParam(description = "正整数车库ID") Long garageId, ToolContext context) {
        return core.parkingSpots(authorization(context), positive(garageId, "garageId"));
    }

    @Tool(description = "查询指定车库的设备清单和状态。garageId必须来自用户输入或车库列表结果。只读操作。")
    public Object listDevices(@ToolParam(description = "正整数车库ID") Long garageId, ToolContext context) {
        return core.devices(authorization(context), positive(garageId, "garageId"));
    }

    @Tool(description = "查询指定车库的传感器清单。只读操作。")
    public Object listSensors(@ToolParam(description = "正整数车库ID") Long garageId, ToolContext context) {
        return core.sensors(authorization(context), positive(garageId, "garageId"));
    }

    @Tool(description = "查询指定车库的传感器采样数据，可选指定传感器。只读操作。")
    public Object listSensorData(@ToolParam(description = "正整数车库ID") Long garageId,
                                 @ToolParam(description = "可选的正整数传感器ID") Long sensorId,
                                 ToolContext context) {
        long id = positive(garageId, "garageId");
        if (sensorId != null) positive(sensorId, "sensorId");
        return core.sensorData(authorization(context), id, sensorId);
    }

    @Tool(description = "查询指定车库当前活动告警事件。只读操作。")
    public Object listActiveAlarms(@ToolParam(description = "正整数车库ID") Long garageId, ToolContext context) {
        return core.activeAlarms(authorization(context), positive(garageId, "garageId"));
    }

    private static long positive(Long value, String name) {
        if (value == null || value <= 0) throw new IllegalArgumentException(name + "必须是正整数");
        return value;
    }

    private static String authorization(ToolContext context) {
        Object value = context == null ? null : context.getContext().get("parkops.authorization");
        if (!(value instanceof String authorization)) return McpRequestContext.authorization();
        if (!authorization.startsWith("Bearer ") || authorization.length() <= 7 || authorization.length() > 4096) {
            throw new IllegalStateException("MCP请求缺少有效登录凭据");
        }
        return authorization;
    }
}
