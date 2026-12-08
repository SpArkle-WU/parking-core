package cn.wolfcode.business.service.impl;
import cn.wolfcode.business.domain.BusSensor;
import cn.wolfcode.business.mapper.BusSensorMapper;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class SensorHeartbeatTest {
    @Test void heartbeatRecordsContactWithoutClearingFaultState() {
        BusSensorMapper mapper=mock(BusSensorMapper.class);
        BusSensorServiceImpl service=new BusSensorServiceImpl();
        ReflectionTestUtils.setField(service,"baseMapper",mapper);
        BusSensor sensor=new BusSensor();sensor.setStatus(BusSensor.STATUS_FAULT);
        when(mapper.lockByCode("device")).thenReturn(sensor);
        service.heartbeat("device");
        assertEquals(BusSensor.STATUS_FAULT,sensor.getStatus());assertNotNull(sensor.getLastReportTime());
        verify(mapper).updateById(sensor);
    }
    @Test void heartbeatRestoresOfflineConnectivity() {
        BusSensorMapper mapper=mock(BusSensorMapper.class);
        BusSensorServiceImpl service=new BusSensorServiceImpl();
        ReflectionTestUtils.setField(service,"baseMapper",mapper);
        BusSensor sensor=new BusSensor();sensor.setStatus(BusSensor.STATUS_OFFLINE);
        when(mapper.lockByCode("device")).thenReturn(sensor);
        service.heartbeat("device");assertEquals(BusSensor.STATUS_ONLINE,sensor.getStatus());
    }
}
