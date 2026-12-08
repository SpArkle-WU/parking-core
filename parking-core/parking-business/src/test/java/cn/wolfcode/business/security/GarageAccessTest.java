package cn.wolfcode.business.security;

import cn.wolfcode.business.mapper.GarageAccessMapper;
import cn.wolfcode.common.core.domain.model.LoginUser;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.junit.jupiter.api.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.access.AccessDeniedException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GarageAccessTest {
    private GarageAccessMapper mapper;
    private GarageAccess access;
    @BeforeEach void setup() { mapper=mock(GarageAccessMapper.class); access=new GarageAccess(mapper); login(20L); }
    @AfterEach void cleanup() { SecurityContextHolder.clearContext(); }
    static void login(Long id) {
        LoginUser user=new LoginUser(); user.setUserId(id);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user,null));
    }
    @Test void unassignedUserCannotReadGarage() { assertThrows(AccessDeniedException.class, () -> access.require(2L)); }
    @Test void grantAllowsOnlyItsGarage() {
        when(mapper.count(20L,2L)).thenReturn(1);
        access.require(2L);
        assertThrows(AccessDeniedException.class, () -> access.require(3L));
    }
    @Test void adminHasGlobalAccessButNullGarageIsInvalid() {
        login(1L); access.require(2L);
        assertThrows(AccessDeniedException.class, () -> access.require(null));
        verifyNoInteractions(mapper);
    }
    @Test void queryScopeIsParameterizedAndDoesNotQueryBeforePagination() {
        QueryWrapper<Object> query=new QueryWrapper<>(); access.scope(query,"garage_id");
        assertTrue(query.getSqlSegment().contains("sys_user_garage"));
        assertTrue(query.getParamNameValuePairs().containsValue(20L));
        verifyNoInteractions(mapper);
    }
    @Test void hardwareCannotCrossGarageAndContextIsRestoredAfterFailure() {
        assertThrows(AccessDeniedException.class, () -> access.forHardware(2L, () -> {
            access.require(2L); access.require(3L);
        }));
        assertThrows(AccessDeniedException.class, () -> access.require(2L));
    }
    @Test void anonymousAccessFailsClosed() {
        SecurityContextHolder.clearContext();
        assertThrows(RuntimeException.class, () -> access.scope(new QueryWrapper<>(),"garage_id"));
    }
}
