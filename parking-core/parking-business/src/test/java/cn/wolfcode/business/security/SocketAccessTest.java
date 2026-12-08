package cn.wolfcode.business.security;
import cn.wolfcode.common.core.domain.model.LoginUser;
import cn.wolfcode.common.core.redis.RedisCache;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import java.util.Collections;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class SocketAccessTest {
    @Test void logoutAndGarageRevocationImmediatelyStopPushes() {
        RedisCache cache=mock(RedisCache.class);GarageAccess garages=mock(GarageAccess.class);
        SocketAccess access=new SocketAccess(mock(StringRedisTemplate.class),cache,garages);
        assertFalse(access.allowed(null,2L,"sensorAlarm"));
        assertFalse(access.allowed("expired",2L,"sensorAlarm"));
        LoginUser user=new LoginUser();user.setUserId(20L);
        user.setPermissions(Collections.singleton("business:sensorData:alarm"));
        when(cache.getCacheObject("login_tokens:token")).thenReturn(user);
        when(garages.canAccess(20L,2L)).thenReturn(true);
        assertTrue(access.allowed("token",2L,"sensorAlarm"));
        assertFalse(access.allowed("token",2L,"spotStatusChange"));
        when(garages.canAccess(20L,2L)).thenReturn(false);
        assertFalse(access.allowed("token",2L,"sensorAlarm"));
    }
}
