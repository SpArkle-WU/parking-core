package cn.wolfcode.business.security;

import cn.wolfcode.business.mapper.GarageAccessMapper;
import cn.wolfcode.common.utils.SecurityUtils;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

@Component
public class GarageAccess {
    private final GarageAccessMapper mapper;
    private static final ThreadLocal<Long> HARDWARE_GARAGE = new ThreadLocal<>();

    public GarageAccess(GarageAccessMapper mapper) { this.mapper = mapper; }

    public boolean canAccess(Long userId, Long garageId) {
        return userId != null && garageId != null
                && (SecurityUtils.isAdmin(userId) || mapper.count(userId, garageId) > 0);
    }

    public void require(Long garageId) {
        Long hardware = HARDWARE_GARAGE.get();
        if (hardware != null ? !hardware.equals(garageId) : !canAccess(SecurityUtils.getUserId(), garageId)) {
            throw new AccessDeniedException("无车库访问权限");
        }
    }

    public void scope(AbstractWrapper<?, ?, ?> wrapper, String column) {
        if (!"garage_id".equals(column) && !"id".equals(column)) {
            throw new IllegalArgumentException("Unsupported garage scope column");
        }
        Long hardware = HARDWARE_GARAGE.get();
        if (hardware != null) {
            wrapper.apply(column + " = {0}", hardware);
        } else {
            Long userId = SecurityUtils.getUserId();
            if (!SecurityUtils.isAdmin(userId)) {
                wrapper.apply(column + " IN (SELECT garage_id FROM sys_user_garage WHERE user_id = {0})", userId);
            }
        }
    }

    // Internal ingestion only: a verified sensor can affect its own garage, never global data.
    public void forHardware(Long garageId, Runnable action) {
        if (garageId == null) throw new IllegalArgumentException("传感器缺少车库");
        Long previous = HARDWARE_GARAGE.get();
        HARDWARE_GARAGE.set(garageId);
        try { action.run(); }
        finally {
            if (previous == null) HARDWARE_GARAGE.remove(); else HARDWARE_GARAGE.set(previous);
        }
    }
}
