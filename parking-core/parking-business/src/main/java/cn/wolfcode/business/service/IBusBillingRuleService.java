package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.BusBillingRule;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

public interface IBusBillingRuleService extends IService<BusBillingRule> {
    List<BusBillingRule> selectRuleList(BusBillingRule rule);
    BusBillingRule getActiveRuleBySpotType(Long garageId, String spotType);
}
