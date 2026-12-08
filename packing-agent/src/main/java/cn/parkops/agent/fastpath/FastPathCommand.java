package cn.parkops.agent.fastpath;

public record FastPathCommand(Intent intent, Long garageId, Long deviceId, String document, String section) {
    public enum Intent {
        ACCESSIBLE_GARAGES, PARKING_SPOT_SUMMARY, DEVICE_COUNT, ACTIVE_ALARM_COUNT,
        DEVICE_STATUS, KNOWLEDGE_VERSION, KNOWLEDGE_SECTIONS, KNOWLEDGE_ORIGINAL
    }

    public FastPathCommand {
        if (garageId != null && garageId <= 0) throw new IllegalArgumentException("车库ID必须是正整数");
        if (deviceId != null && deviceId <= 0) throw new IllegalArgumentException("设备ID必须是正整数");
    }
}
