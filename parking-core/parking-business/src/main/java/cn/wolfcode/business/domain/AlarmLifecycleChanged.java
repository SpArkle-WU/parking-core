package cn.wolfcode.business.domain;

public class AlarmLifecycleChanged {
    private final Long alarmId;
    private final String status;

    public AlarmLifecycleChanged(Long alarmId, String status) {
        this.alarmId = alarmId;
        this.status = status;
    }

    public Long getAlarmId() { return alarmId; }
    public String getStatus() { return status; }
}
