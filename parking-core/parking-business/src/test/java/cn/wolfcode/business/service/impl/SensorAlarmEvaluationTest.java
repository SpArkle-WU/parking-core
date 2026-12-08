package cn.wolfcode.business.service.impl;
import cn.wolfcode.business.domain.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class SensorAlarmEvaluationTest {
    private final BusSensorDataServiceImpl service=new BusSensorDataServiceImpl();
    private String level(BusSensor sensor,String value) {
        return ReflectionTestUtils.invokeMethod(service,"evaluateAlarmLevel",sensor,value);
    }
    @Test void binarySmokeWithoutConfiguredThresholdStillAlarms() {
        BusSensor sensor=new BusSensor();sensor.setSensorType(BusSensor.TYPE_SMOKE);
        assertEquals(BusSensorData.ALARM_DANGER,level(sensor,"1"));
        assertEquals(BusSensorData.ALARM_NORMAL,level(sensor,"0"));
        assertThrows(IllegalArgumentException.class, () -> level(sensor,"broken"));
    }
    @Test void invalidNumericReadingCannotRecoverAnAlarm() {
        BusSensor sensor=new BusSensor();sensor.setThresholdWarn(new BigDecimal("50"));
        assertEquals(BusSensorData.ALARM_WARNING,level(sensor,"50"));
        assertThrows(IllegalArgumentException.class, () -> level(sensor,"broken"));
        assertThrows(IllegalArgumentException.class, () -> level(sensor,null));
    }
}
