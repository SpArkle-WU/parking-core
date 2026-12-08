package cn.wolfcode.business.service.impl;

import cn.wolfcode.business.constant.ParkingCacheConstants;
import cn.wolfcode.business.domain.BusBillingRule;
import cn.wolfcode.business.mapper.BusBillingRuleMapper;
import cn.wolfcode.business.service.IBusBillingRuleService;
import cn.wolfcode.common.core.redis.RedisCache;
import cn.wolfcode.common.utils.SecurityUtils;
import cn.wolfcode.common.utils.StringUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import cn.wolfcode.business.security.GarageScopedService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
@Transactional
public class BusBillingRuleServiceImpl extends GarageScopedService<BusBillingRuleMapper, BusBillingRule>
        implements IBusBillingRuleService {

    @Autowired
    private RedisCache redisCache;

    @Override
    public List<BusBillingRule> selectRuleList(BusBillingRule rule) {
        LambdaQueryWrapper<BusBillingRule> wrapper = new LambdaQueryWrapper<>();
        if (rule.getGarageId() != null) {
            wrapper.eq(BusBillingRule::getGarageId, rule.getGarageId());
        }
        if (StringUtils.isNotEmpty(rule.getRuleName())) {
            wrapper.like(BusBillingRule::getRuleName, rule.getRuleName());
        }
        if (StringUtils.isNotEmpty(rule.getStatus())) {
            wrapper.eq(BusBillingRule::getStatus, rule.getStatus());
        }
        if (StringUtils.isNotEmpty(rule.getSpotType())) {
            wrapper.eq(BusBillingRule::getSpotType, rule.getSpotType());
        }
        wrapper.orderByDesc(BusBillingRule::getCreateTime);
        return list(wrapper);
    }

    /**
     * 获取启用的计费规则(优先从Redis缓存读取)
     */
    @Override
    public BusBillingRule getActiveRuleBySpotType(Long garageId, String spotType) {
        garageAccess.require(garageId);
        String cacheKey = ParkingCacheConstants.BILLING_RULE_KEY + garageId + ":" + spotType;
        BusBillingRule cached = redisCache.getCacheObject(cacheKey);
        if (cached != null) {
            return cached;
        }

        LambdaQueryWrapper<BusBillingRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BusBillingRule::getGarageId, garageId);
        wrapper.eq(BusBillingRule::getStatus, BusBillingRule.STATUS_ENABLED);
        wrapper.and(w -> w.eq(BusBillingRule::getSpotType, spotType)
                .or().eq(BusBillingRule::getSpotType, "0"));
        wrapper.orderByDesc(BusBillingRule::getSpotType);
        wrapper.last("LIMIT 1");
        BusBillingRule rule = getOne(wrapper);

        if (rule != null) {
            redisCache.setCacheObject(cacheKey, rule, 10, TimeUnit.MINUTES);
        }
        return rule;
    }

    @Override
    public boolean save(BusBillingRule rule) {
        if (rule.getCreateBy() == null) {
            rule.setCreateBy(SecurityUtils.getUsername());
        }
        if (rule.getCreateTime() == null) {
            rule.setCreateTime(new Date());
        }
        boolean result = super.save(rule);
        clearRuleCache(rule.getGarageId());
        return result;
    }

    @Override
    public boolean updateById(BusBillingRule rule) {
        rule.setUpdateBy(SecurityUtils.getUsername());
        rule.setUpdateTime(new Date());
        boolean result = super.updateById(rule);
        clearRuleCache(rule.getGarageId());
        return result;
    }

    private void clearRuleCache(Long garageId) {
        redisCache.deleteObject(ParkingCacheConstants.BILLING_RULE_KEY + garageId + ":0");
        redisCache.deleteObject(ParkingCacheConstants.BILLING_RULE_KEY + garageId + ":1");
        redisCache.deleteObject(ParkingCacheConstants.BILLING_RULE_KEY + garageId + ":2");
        redisCache.deleteObject(ParkingCacheConstants.BILLING_RULE_KEY + garageId + ":3");
    }
}
