package cn.wolfcode.business.security;

import cn.wolfcode.business.domain.BusDevice;
import cn.wolfcode.business.mapper.BusDeviceMapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.junit.jupiter.api.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class GarageScopedServiceTest {
    static class Devices extends GarageScopedService<BusDeviceMapper,BusDevice> { }
    private Devices service;
    private BusDeviceMapper mapper;
    private GarageAccess access;
    @BeforeEach void setup() {
        mapper=mock(BusDeviceMapper.class); access=mock(GarageAccess.class); service=new Devices();
        ReflectionTestUtils.setField(service,"baseMapper",mapper);
        ReflectionTestUtils.setField(service,"garageAccess",access);
        ReflectionTestUtils.setField(service,"assetIntegrity",mock(AssetIntegrity.class));
    }
    private BusDevice device(long id,long garage) { BusDevice d=new BusDevice();d.setId(id);d.setGarageId(garage);return d; }
    @Test void detailUsesStoredGarage() {
        when(mapper.selectById(8L)).thenReturn(device(8,3));
        doThrow(new AccessDeniedException("denied")).when(access).require(3L);
        assertThrows(AccessDeniedException.class, () -> service.getById(8L));
    }
    @Test void cannotMoveRecordToAnotherGarage() {
        when(mapper.selectById(8L)).thenReturn(device(8,3));
        assertThrows(IllegalArgumentException.class, () -> service.updateById(device(8,4)));
        verify(mapper,never()).updateById(any());
    }
    @Test void mixedGarageBatchIsRejectedBeforeAnyDeletion() {
        when(mapper.selectById(8L)).thenReturn(device(8,3));
        when(mapper.selectById(9L)).thenReturn(device(9,4));
        doThrow(new AccessDeniedException("denied")).when(access).require(4L);
        assertThrows(AccessDeniedException.class, () -> service.removeByIds(Arrays.asList(8L,9L)));
        verify(mapper,never()).deleteBatchIds(anyCollection());
    }
    @Test void listAlwaysAddsScope() {
        QueryWrapper<BusDevice> query=new QueryWrapper<>();service.list(query);
        verify(access).scope(query,"garage_id");verify(mapper).selectList(query);
    }
}
