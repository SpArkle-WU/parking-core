package cn.wolfcode.business.security;
import cn.wolfcode.business.domain.*;
import cn.wolfcode.business.mapper.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AssetIntegrityTest {
    @Test void sensorCannotBindDeviceFromAnotherGarage() {
        BusParkingGarageMapper garages=mock(BusParkingGarageMapper.class);
        BusDeviceMapper devices=mock(BusDeviceMapper.class);
        when(garages.selectById(2L)).thenReturn(new BusParkingGarage());
        BusDevice device=new BusDevice(); device.setGarageId(3L);
        when(devices.selectById(7L)).thenReturn(device);
        AssetIntegrity integrity=new AssetIntegrity(garages,mock(BusParkingAreaMapper.class),
                mock(BusParkingSpotMapper.class),devices,mock(BusSensorMapper.class),mock(AlarmEventMapper.class));
        BusSensor sensor=new BusSensor();sensor.setGarageId(2L);sensor.setDeviceId(7L);
        assertThrows(IllegalArgumentException.class, () -> integrity.validate(sensor,null));
        device.setGarageId(2L);
        assertDoesNotThrow(() -> integrity.validate(sensor,null));
    }
}
