package cn.parkops.agent.fastpath;

import cn.parkops.agent.client.ParkingCoreException;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

/** Formats only validated Core fields, never treats a missing field as zero. */
@Component
public class DeterministicResponseFormatter {
    public String parkingSummary(long garageId, JsonNode data) {
        long total = number(data, "total");
        long available = number(data, "available");
        long occupied = number(data, "occupied");
        long maintenance = number(data, "maintenance");
        long reserved = number(data, "reserved");
        long known = available + occupied + maintenance + reserved;
        if (known > total) throw new ParkingCoreException(502, "车位统计数据不一致");
        return garageId + "号车库共有" + total + "个车位：空闲" + available + "个，占用" + occupied
                + "个，维护中" + maintenance + "个，预留" + reserved + "个。"
                + (known < total ? "另有" + (total - known) + "个车位状态未分类。" : "")
                + "\n统计来自Core车位汇总接口，可能使用最长30秒缓存。";
    }

    public String count(long garageId, String name, JsonNode data) {
        return garageId + "号车库当前共有" + number(data, "total") + name + "。";
    }

    public String garages(JsonNode data) {
        if (!data.isArray()) throw new ParkingCoreException(502, "车库列表格式错误");
        if (data.isEmpty()) return "当前用户没有可访问的车库。";
        StringBuilder answer = new StringBuilder("当前用户可访问的车库（" + data.size() + "个）：\n");
        data.forEach(garage -> answer.append("- ").append(number(garage, "id")).append("号车库：")
                .append(garage.path("garageName").asText("未命名车库")).append('\n'));
        return answer.toString().stripTrailing();
    }

    public String device(long garageId, long deviceId, JsonNode data) {
        if (data == null || data.isNull() || data.isMissingNode()) return "未找到指定设备。";
        if (number(data, "id") != deviceId || number(data, "garageId") != garageId) {
            throw new ParkingCoreException(403, "设备不属于指定车库");
        }
        String raw = data.path("status").asText("");
        String state = switch (raw) {
            case "0" -> "正常";
            case "1" -> "故障";
            case "2" -> "维修中";
            case "3" -> "报废";
            default -> "未识别（原始状态：" + (raw.isBlank() ? "未提供" : raw) + "）";
        };
        return garageId + "号车库设备" + deviceId + "（" + data.path("deviceName").asText("未命名设备")
                + "）的业务登记状态为：" + state + "。\n该状态不等同于传感器在线状态或现场故障诊断。";
    }

    private static long number(JsonNode data, String field) {
        JsonNode value = data == null ? null : data.get(field);
        if (value == null || !value.isIntegralNumber() || !value.canConvertToLong() || value.longValue() < 0) {
            throw new ParkingCoreException(502, "业务服务返回无效字段：" + field);
        }
        return value.longValue();
    }
}
