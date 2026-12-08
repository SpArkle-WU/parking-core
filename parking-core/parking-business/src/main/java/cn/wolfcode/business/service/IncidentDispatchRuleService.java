package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.BusParkingGarage;
import cn.wolfcode.business.domain.IncidentDispatchRule;
import cn.wolfcode.business.mapper.BusParkingGarageMapper;
import cn.wolfcode.business.mapper.IncidentDispatchRuleMapper;
import cn.wolfcode.business.security.GarageAccess;
import cn.wolfcode.common.core.domain.entity.SysUser;
import cn.wolfcode.common.utils.SecurityUtils;
import cn.wolfcode.common.utils.StringUtils;
import cn.wolfcode.system.mapper.SysUserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;

@Service
public class IncidentDispatchRuleService extends ServiceImpl<IncidentDispatchRuleMapper, IncidentDispatchRule> {
    private final BusParkingGarageMapper garages;
    private final SysUserMapper users;
    private final GarageAccess garageAccess;

    public IncidentDispatchRuleService(BusParkingGarageMapper garages, SysUserMapper users, GarageAccess garageAccess) {
        this.garages = garages;
        this.users = users;
        this.garageAccess = garageAccess;
    }

    public List<IncidentDispatchRule> find(Long garageId) {
        requireAdmin();
        return list(new LambdaQueryWrapper<IncidentDispatchRule>()
                .eq(garageId != null, IncidentDispatchRule::getGarageId, garageId)
                .orderByAsc(IncidentDispatchRule::getGarageId)
                .orderByAsc(IncidentDispatchRule::getPriority));
    }

    public IncidentDispatchRule findBest(Long garageId, String incidentType, String level) {
        return baseMapper.findBest(garageId, incidentType, level);
    }

    @Transactional(rollbackFor = Exception.class)
    public IncidentDispatchRule saveRule(IncidentDispatchRule input) {
        requireAdmin();
        validate(input);
        Date now = new Date();
        if (input.getId() == null) {
            input.setCreateBy(SecurityUtils.getUsername());
            input.setCreateTime(now);
            if (!save(input)) throw new IllegalStateException("派单规则保存失败");
        } else {
            if (getById(input.getId()) == null) throw new IllegalArgumentException("派单规则不存在");
            input.setUpdateBy(SecurityUtils.getUsername());
            input.setUpdateTime(now);
            if (!updateById(input)) throw new IllegalStateException("派单规则更新失败");
        }
        return input;
    }

    public void removeRule(Long id) {
        requireAdmin();
        if (!removeById(id)) throw new IllegalArgumentException("派单规则不存在");
    }

    private void validate(IncidentDispatchRule rule) {
        if (rule == null || StringUtils.isEmpty(rule.getRuleCode()) || rule.getRuleCode().length() > 40) throw new IllegalArgumentException("规则编码须为1至40字符");
        if (rule.getGarageId() == null || rule.getGarageId() <= 0) throw new IllegalArgumentException("车库ID必须为正数");
        BusParkingGarage garage = garages.selectById(rule.getGarageId());
        if (garage == null) throw new IllegalArgumentException("车库不存在");
        if (!"DEVICE_ALARM".equals(rule.getIncidentType()) && !"FEE_ANOMALY".equals(rule.getIncidentType())) {
            throw new IllegalArgumentException("当前仅支持设备告警或收费异常派单规则");
        }
        if (StringUtils.isEmpty(rule.getLevel())) rule.setLevel("*");
        if (!"*".equals(rule.getLevel()) && !"WARN".equals(rule.getLevel()) && !"MAJOR".equals(rule.getLevel()) && !"CRITICAL".equals(rule.getLevel())) throw new IllegalArgumentException("非法事件等级");
        SysUser user = users.selectUserById(rule.getAssigneeId());
        if (user == null || !"0".equals(user.getStatus()) || "2".equals(user.getDelFlag())) throw new IllegalArgumentException("责任人不存在或不可用");
        if (!garageAccess.canAccess(user.getUserId(), rule.getGarageId())) throw new IllegalArgumentException("责任人没有该车库访问权限");
        if (rule.getPriority() == null) rule.setPriority(100);
        if (rule.getEnabled() == null) rule.setEnabled(true);
    }

    private static void requireAdmin() {
        if (!SecurityUtils.isAdmin(SecurityUtils.getUserId())) throw new AccessDeniedException("仅管理员可维护派单规则");
    }
}
