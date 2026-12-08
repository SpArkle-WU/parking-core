package cn.wolfcode.business.controller;

import cn.wolfcode.business.mapper.*;
import cn.wolfcode.common.core.domain.AjaxResult;
import cn.wolfcode.common.utils.SecurityUtils;
import cn.wolfcode.system.mapper.SysUserMapper;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/business/garageAccess")
public class GarageAccessController {
    private final GarageAccessMapper grants;
    private final BusParkingGarageMapper garages;
    private final SysUserMapper users;
    public GarageAccessController(GarageAccessMapper grants, BusParkingGarageMapper garages, SysUserMapper users) {
        this.grants = grants; this.garages = garages; this.users = users;
    }
    private void requireAdmin() {
        if (!SecurityUtils.isAdmin(SecurityUtils.getUserId())) throw new AccessDeniedException("仅管理员可分配车库");
    }
    @PutMapping("/{userId}/{garageId}")
    public AjaxResult grant(@PathVariable Long userId, @PathVariable Long garageId) {
        requireAdmin();
        if (users.selectUserById(userId) == null || garages.selectById(garageId) == null) throw new IllegalArgumentException("用户或车库不存在");
        grants.grant(userId, garageId);
        return AjaxResult.success();
    }
    @DeleteMapping("/{userId}/{garageId}")
    public AjaxResult revoke(@PathVariable Long userId, @PathVariable Long garageId) {
        requireAdmin(); grants.revoke(userId, garageId); return AjaxResult.success();
    }
}
