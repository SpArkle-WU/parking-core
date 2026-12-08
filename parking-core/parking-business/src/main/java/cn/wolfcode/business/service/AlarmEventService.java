package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.*;
import cn.wolfcode.business.mapper.*;
import cn.wolfcode.business.security.GarageScopedService;
import cn.wolfcode.common.utils.SecurityUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;
import java.util.Date;
import java.util.List;

@Service
@Transactional
public class AlarmEventService extends GarageScopedService<AlarmEventMapper, AlarmEvent> {
    private final BusSensorMapper sensors;
    private final ApplicationEventPublisher publisher;
    public AlarmEventService(BusSensorMapper sensors, ApplicationEventPublisher publisher) {
        this.sensors = sensors;
        this.publisher = publisher;
    }

    public List<AlarmEvent> find(Long garageId, String status) {
        LambdaQueryWrapper<AlarmEvent> query = new LambdaQueryWrapper<>();
        query.eq(garageId != null, AlarmEvent::getGarageId, garageId)
                .eq(status != null, AlarmEvent::getStatus, status)
                .orderByDesc(AlarmEvent::getLastTime);
        return list(query);
    }

    // Caller holds the sensor row lock until its ingestion transaction commits.
    public boolean record(BusSensor sensor, String value, String level, Date time) {
        AlarmEvent event = baseMapper.selectOne(new LambdaQueryWrapper<AlarmEvent>()
                .eq(AlarmEvent::getSensorId, sensor.getId()).eq(AlarmEvent::getRuleCode, "THRESHOLD")
                .eq(AlarmEvent::getStatus, "ACTIVE"));
        if (BusSensorData.ALARM_NORMAL.equals(level)) {
            if (event != null) {
                event.setStatus("RECOVERED");
                event.setRecoveredTime(time);
                event.setLastTime(time);
                event.setLastValue(value);
                baseMapper.updateById(event);
                publisher.publishEvent(new AlarmLifecycleChanged(event.getId(), event.getStatus()));
            }
            return event != null;
        }
        boolean changed = event == null || !level.equals(event.getAlarmLevel());
        if (event == null) {
            event = new AlarmEvent();
            event.setGarageId(sensor.getGarageId());
            event.setSensorId(sensor.getId());
            event.setDeviceId(sensor.getDeviceId());
            event.setRuleCode("THRESHOLD");
            event.setStatus("ACTIVE");
            event.setFirstTime(time);
            event.setSampleCount(0L);
        }
        event.setLastTime(time);
        event.setLastValue(value);
        event.setAlarmLevel(level);
        event.setSampleCount(event.getSampleCount() + 1);
        if (event.getId() == null) baseMapper.insert(event); else baseMapper.updateById(event);
        if (changed) publisher.publishEvent(new AlarmLifecycleChanged(event.getId(), event.getStatus()));
        return changed;
    }

    public void close(Long id, String reason) {
        if (reason == null || reason.trim().isEmpty() || reason.length() > 500) throw new IllegalArgumentException("关闭原因须为 1 至 500 字");
        AlarmEvent event = getById(id);
        sensors.lockById(event.getSensorId());
        event = baseMapper.selectOne(new LambdaQueryWrapper<AlarmEvent>().eq(AlarmEvent::getId, id).last("FOR UPDATE"));
        if (event == null) throw new IllegalArgumentException("告警不存在");
        if ("CLOSED".equals(event.getStatus())) return;
        event.setStatus("CLOSED");
        event.setClosedBy(SecurityUtils.getUserId());
        event.setClosedTime(new Date());
        event.setCloseReason(reason.trim());
        baseMapper.updateById(event);
    }
}
