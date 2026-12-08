package cn.wolfcode.business.service;
import cn.wolfcode.business.domain.*;
import cn.wolfcode.business.mapper.*;
import cn.wolfcode.business.security.GarageAccess;
import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.Date;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import org.springframework.context.ApplicationEventPublisher;

class AlarmEventServiceTest {
    private AlarmEventService service;
    private AlarmEventMapper mapper;
    private BusSensor sensor;
    private AtomicReference<AlarmEvent> current;
    @BeforeEach void setup() {
        mapper=mock(AlarmEventMapper.class);service=new AlarmEventService(mock(BusSensorMapper.class), mock(ApplicationEventPublisher.class));
        ReflectionTestUtils.setField(service,"baseMapper",mapper);
        ReflectionTestUtils.setField(service,"garageAccess",mock(GarageAccess.class));
        sensor=new BusSensor();sensor.setId(1L);sensor.setGarageId(2L);sensor.setDeviceId(3L);
        current=new AtomicReference<>();
        when(mapper.selectOne(any())).thenAnswer(i -> current.get()!=null && "ACTIVE".equals(current.get().getStatus()) ? current.get() : null);
        when(mapper.insert(any())).thenAnswer(i -> {AlarmEvent e=i.getArgument(0);e.setId(10L);current.set(e);return 1;});
    }
    @Test void repeatedAbnormalSamplesMergeAndPreserveFirstTime() {
        Date first=new Date(1000);service.record(sensor,"50","1",first);
        service.record(sensor,"60","3",new Date(2000));
        assertEquals(2L,current.get().getSampleCount());assertEquals(first,current.get().getFirstTime());
        assertEquals("3",current.get().getAlarmLevel());assertEquals(3L,current.get().getDeviceId());
        verify(mapper,times(1)).insert(any());
    }
    @Test void normalSampleRecoversAndNextAbnormalSampleStartsNewEvent() {
        service.record(sensor,"50","1",new Date(1000));AlarmEvent previous=current.get();
        service.record(sensor,"10","0",new Date(2000));
        assertEquals("RECOVERED",previous.getStatus());assertEquals(new Date(2000),previous.getRecoveredTime());
        service.record(sensor,"80","3",new Date(3000));
        assertNotSame(previous,current.get());assertEquals(1L,current.get().getSampleCount());
        verify(mapper,times(2)).insert(any());
    }
    @Test void healthySensorDoesNotCreateEvent() {
        service.record(sensor,"10","0",new Date());verify(mapper,never()).insert(any());
    }
    @Test void unchangedAlarmDoesNotTriggerRepeatedNotifications() {
        assertTrue(service.record(sensor,"50","1",new Date()));
        assertFalse(service.record(sensor,"51","1",new Date()));
        assertTrue(service.record(sensor,"90","3",new Date()));
        assertTrue(service.record(sensor,"10","0",new Date()));
        assertFalse(service.record(sensor,"10","0",new Date()));
    }
}
