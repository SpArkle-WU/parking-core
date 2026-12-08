package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.BusParkingGarage;
import cn.wolfcode.business.domain.IncidentSlaPolicy;
import cn.wolfcode.business.mapper.BusParkingGarageMapper;
import cn.wolfcode.business.mapper.IncidentSlaPolicyMapper;
import cn.wolfcode.common.utils.SecurityUtils;
import cn.wolfcode.common.utils.StringUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;

@Service
public class IncidentSlaPolicyService extends ServiceImpl<IncidentSlaPolicyMapper, IncidentSlaPolicy> {
    private final BusParkingGarageMapper garages;

    public IncidentSlaPolicyService(BusParkingGarageMapper garages) {
        this.garages = garages;
    }

    public IncidentSlaPolicy findBest(Long garageId, String incidentType, String level) {
        return baseMapper.findBest(garageId, incidentType, level);
    }

    public List<IncidentSlaPolicy> find(Long garageScopeId) {
        requireAdmin();
        return list(new LambdaQueryWrapper<IncidentSlaPolicy>()
                .eq(garageScopeId != null, IncidentSlaPolicy::getGarageScopeId, garageScopeId)
                .orderByAsc(IncidentSlaPolicy::getGarageScopeId)
                .orderByAsc(IncidentSlaPolicy::getIncidentType)
                .orderByAsc(IncidentSlaPolicy::getLevel));
    }

    @Transactional(rollbackFor = Exception.class)
    public IncidentSlaPolicy savePolicy(IncidentSlaPolicy policy) {
        requireAdmin();
        validate(policy);
        Date now = new Date();
        if (policy.getId() == null) {
            policy.setVersion(1);
            policy.setCreateBy(SecurityUtils.getUsername());
            policy.setCreateTime(now);
            if (!save(policy)) throw new IllegalStateException("SLA策略保存失败");
        } else {
            IncidentSlaPolicy existing = getById(policy.getId());
            if (existing == null) throw new IllegalArgumentException("SLA策略不存在");
            policy.setVersion((existing.getVersion() == null ? 0 : existing.getVersion()) + 1);
            policy.setUpdateBy(SecurityUtils.getUsername());
            policy.setUpdateTime(now);
            if (!updateById(policy)) throw new IllegalStateException("SLA策略更新失败");
        }
        return policy;
    }

    public void removePolicy(Long id) {
        requireAdmin();
        if (!removeById(id)) throw new IllegalArgumentException("SLA策略不存在");
    }

    private void validate(IncidentSlaPolicy policy) {
        if (policy == null || StringUtils.isEmpty(policy.getPolicyCode()) || policy.getPolicyCode().length() > 40) {
            throw new IllegalArgumentException("策略编码须为1至40字符");
        }
        if (policy.getGarageScopeId() == null || policy.getGarageScopeId() < 0) throw new IllegalArgumentException("车库范围无效");
        if (policy.getGarageScopeId() > 0) {
            BusParkingGarage garage = garages.selectById(policy.getGarageScopeId());
            if (garage == null) throw new IllegalArgumentException("车库不存在");
        }
        if (!"DEVICE_ALARM".equals(policy.getIncidentType()) && !"FEE_ANOMALY".equals(policy.getIncidentType())) {
            throw new IllegalArgumentException("当前仅支持设备告警或收费异常SLA策略");
        }
        if (StringUtils.isEmpty(policy.getLevel())) policy.setLevel("*");
        if (!"*".equals(policy.getLevel()) && !"WARN".equals(policy.getLevel())
                && !"MAJOR".equals(policy.getLevel()) && !"CRITICAL".equals(policy.getLevel())) {
            throw new IllegalArgumentException("非法事件等级");
        }
        if (policy.getResponseMinutes() == null || policy.getResponseMinutes() <= 0 || policy.getResponseMinutes() > 43200) {
            throw new IllegalArgumentException("首响时限须为1至43200分钟");
        }
        if (policy.getResolveMinutes() == null || policy.getResolveMinutes() < policy.getResponseMinutes()
                || policy.getResolveMinutes() > 43200) {
            throw new IllegalArgumentException("解决时限不得小于首响时限，且不得超过43200分钟");
        }
        if (policy.getEscalationPlanJson() != null && policy.getEscalationPlanJson().length() > 1000) {
            throw new IllegalArgumentException("升级计划不得超过1000字符");
        }
        if (policy.getEnabled() == null) policy.setEnabled(true);
        if (policy.getAutoReassign() == null) policy.setAutoReassign(false);
    }

    private static void requireAdmin() {
        if (!SecurityUtils.isAdmin(SecurityUtils.getUserId())) throw new AccessDeniedException("仅管理员可维护SLA策略");
    }
}
