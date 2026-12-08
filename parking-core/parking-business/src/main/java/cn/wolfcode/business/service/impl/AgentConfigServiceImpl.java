package cn.wolfcode.business.service.impl;

import cn.wolfcode.business.domain.AgentPromptConfig;
import cn.wolfcode.business.domain.AgentRuntimeConfig;
import cn.wolfcode.business.domain.AgentRuntimeSnapshot;
import cn.wolfcode.business.mapper.AgentPromptConfigMapper;
import cn.wolfcode.business.mapper.AgentRuntimeConfigMapper;
import cn.wolfcode.business.service.IAgentConfigService;
import cn.wolfcode.common.utils.SecurityUtils;
import cn.wolfcode.common.utils.StringUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;
import java.util.Set;

@Service
public class AgentConfigServiceImpl implements IAgentConfigService {
    private static final int MAX_PROMPT_LENGTH = 20000;
    private static final Set<String> AGENT_TYPES = new java.util.HashSet<>(java.util.Arrays.asList(
            "ROUTE", "OPERATION_QUERY", "DEVICE_DIAGNOSIS", "INSPECTION", "KNOWLEDGE", "REVIEW"));
    private static final Set<String> TOOL_MODES = new java.util.HashSet<>(java.util.Arrays.asList("LOCAL", "MCP", "BOTH"));
    private final AgentPromptConfigMapper promptMapper;
    private final AgentRuntimeConfigMapper runtimeMapper;

    public AgentConfigServiceImpl(AgentPromptConfigMapper promptMapper, AgentRuntimeConfigMapper runtimeMapper) {
        this.promptMapper = promptMapper;
        this.runtimeMapper = runtimeMapper;
    }

    @Override
    public List<AgentPromptConfig> listPrompts(AgentPromptConfig query) {
        LambdaQueryWrapper<AgentPromptConfig> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.isNotEmpty(query.getAgentType())) wrapper.eq(AgentPromptConfig::getAgentType, query.getAgentType());
        if (StringUtils.isNotEmpty(query.getStatus())) wrapper.eq(AgentPromptConfig::getStatus, query.getStatus());
        wrapper.orderByAsc(AgentPromptConfig::getAgentType).orderByDesc(AgentPromptConfig::getVersion);
        return promptMapper.selectList(wrapper);
    }

    @Override
    public AgentPromptConfig getPrompt(Long id) {
        AgentPromptConfig config = promptMapper.selectById(id);
        if (config == null) throw new IllegalArgumentException("Prompt 配置不存在");
        return config;
    }

    @Override
    public AgentPromptConfig savePrompt(AgentPromptConfig config) {
        validatePrompt(config);
        config.setId(null);
        config.setVersion(nextVersion(config.getAgentType()));
        config.setStatus(AgentPromptConfig.DRAFT);
        config.setDefaultFlag(config.getDefaultFlag() == null ? 0 : config.getDefaultFlag());
        auditCreate(config);
        promptMapper.insert(config);
        return config;
    }

    @Override
    public AgentPromptConfig updatePrompt(AgentPromptConfig config) {
        if (config.getId() == null) throw new IllegalArgumentException("Prompt 配置ID不能为空");
        AgentPromptConfig old = getPrompt(config.getId());
        if (!AgentPromptConfig.DRAFT.equals(old.getStatus())) throw new IllegalArgumentException("只有草稿版本可以修改，请基于当前内容新建版本");
        validatePrompt(config);
        old.setPromptName(config.getPromptName());
        old.setPromptContent(config.getPromptContent());
        old.setRemark(config.getRemark());
        old.setUpdateBy(SecurityUtils.getUsername());
        old.setUpdateTime(new Date());
        promptMapper.updateById(old);
        return old;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean enablePrompt(Long id) {
        AgentPromptConfig target = getPrompt(id);
        promptMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<AgentPromptConfig>()
                .eq(AgentPromptConfig::getAgentType, target.getAgentType())
                .set(AgentPromptConfig::getStatus, AgentPromptConfig.DISABLED)
                .set(AgentPromptConfig::getUpdateBy, SecurityUtils.getUsername())
                .set(AgentPromptConfig::getUpdateTime, new Date()));
        target.setStatus(AgentPromptConfig.ENABLED);
        target.setUpdateBy(SecurityUtils.getUsername());
        target.setUpdateTime(new Date());
        return promptMapper.updateById(target) > 0;
    }

    @Override
    public boolean disablePrompt(Long id) {
        AgentPromptConfig target = getPrompt(id);
        target.setStatus(AgentPromptConfig.DISABLED);
        target.setUpdateBy(SecurityUtils.getUsername());
        target.setUpdateTime(new Date());
        return promptMapper.updateById(target) > 0;
    }

    @Override
    public List<AgentRuntimeConfig> listRuntimeConfigs() {
        return runtimeMapper.selectList(new LambdaQueryWrapper<AgentRuntimeConfig>().orderByAsc(AgentRuntimeConfig::getAgentType));
    }

    @Override
    public AgentRuntimeConfig getRuntimeConfig(String agentType) {
        AgentRuntimeConfig config = runtimeMapper.selectOne(new LambdaQueryWrapper<AgentRuntimeConfig>()
                .eq(AgentRuntimeConfig::getAgentType, agentType));
        if (config == null) throw new IllegalArgumentException("Agent 运行配置不存在");
        return config;
    }

    @Override
    public AgentRuntimeConfig updateRuntimeConfig(AgentRuntimeConfig config) {
        if (config.getId() == null) throw new IllegalArgumentException("运行配置ID不能为空");
        validateAgentType(config.getAgentType());
        if (config.getEnabled() != null && config.getEnabled() != 0 && config.getEnabled() != 1) throw new IllegalArgumentException("启用状态不合法");
        if (StringUtils.isNotEmpty(config.getToolMode()) && !TOOL_MODES.contains(config.getToolMode())) throw new IllegalArgumentException("工具模式不合法");
        if (config.getTemperature() != null && (config.getTemperature().signum() < 0 || config.getTemperature().compareTo(new java.math.BigDecimal("2")) > 0)) throw new IllegalArgumentException("Temperature 必须在0到2之间");
        if (config.getMaxTokens() != null && (config.getMaxTokens() < 1 || config.getMaxTokens() > 65536)) throw new IllegalArgumentException("最大Token必须在1到65536之间");
        if (config.getTimeoutSeconds() != null && (config.getTimeoutSeconds() < 1 || config.getTimeoutSeconds() > 600)) throw new IllegalArgumentException("超时必须在1到600秒之间");
        AgentRuntimeConfig old = getRuntimeConfig(config.getAgentType());
        old.setEnabled(config.getEnabled() == null ? 1 : config.getEnabled());
        old.setModelName(config.getModelName());
        old.setTemperature(config.getTemperature());
        old.setMaxTokens(config.getMaxTokens());
        old.setToolMode(config.getToolMode());
        old.setTimeoutSeconds(config.getTimeoutSeconds());
        old.setRemark(config.getRemark());
        old.setUpdateBy(SecurityUtils.getUsername());
        old.setUpdateTime(new Date());
        runtimeMapper.updateById(old);
        return old;
    }

    @Override
    public List<AgentRuntimeSnapshot> listPublicRuntimeConfigs() {
        LambdaQueryWrapper<AgentRuntimeConfig> runtime = new LambdaQueryWrapper<>();
        List<AgentRuntimeConfig> configs = runtimeMapper.selectList(runtime);
        List<AgentRuntimeSnapshot> snapshots = new java.util.ArrayList<>();
        for (AgentRuntimeConfig config : configs) {
            AgentRuntimeSnapshot snapshot = new AgentRuntimeSnapshot();
            snapshot.setAgentType(config.getAgentType());
            snapshot.setEnabled(config.getEnabled());
            snapshot.setModelName(config.getModelName());
            snapshot.setTemperature(config.getTemperature());
            snapshot.setMaxTokens(config.getMaxTokens());
            snapshot.setToolMode(config.getToolMode());
            snapshot.setTimeoutSeconds(config.getTimeoutSeconds());
            if (Integer.valueOf(1).equals(config.getEnabled())) {
                AgentPromptConfig prompt = promptMapper.selectOne(new LambdaQueryWrapper<AgentPromptConfig>()
                        .eq(AgentPromptConfig::getAgentType, config.getAgentType())
                        .eq(AgentPromptConfig::getStatus, AgentPromptConfig.ENABLED)
                        .orderByDesc(AgentPromptConfig::getVersion).last("LIMIT 1"));
                if (prompt != null) snapshot.setPromptContent(prompt.getPromptContent());
            }
            snapshots.add(snapshot);
        }
        return snapshots;
    }

    private void validatePrompt(AgentPromptConfig config) {
        validateAgentType(config.getAgentType());
        if (StringUtils.isEmpty(config.getPromptName())) throw new IllegalArgumentException("Prompt 名称不能为空");
        if (StringUtils.isEmpty(config.getPromptContent())) throw new IllegalArgumentException("Prompt 内容不能为空");
        if (config.getPromptContent().length() > MAX_PROMPT_LENGTH) throw new IllegalArgumentException("Prompt 内容不能超过20000个字符");
    }

    private void validateAgentType(String agentType) {
        if (StringUtils.isEmpty(agentType) || !AGENT_TYPES.contains(agentType)) throw new IllegalArgumentException("Agent 类型不合法");
    }

    private int nextVersion(String agentType) {
        AgentPromptConfig latest = promptMapper.selectOne(new LambdaQueryWrapper<AgentPromptConfig>()
                .eq(AgentPromptConfig::getAgentType, agentType)
                .orderByDesc(AgentPromptConfig::getVersion).last("LIMIT 1"));
        return latest == null || latest.getVersion() == null ? 1 : latest.getVersion() + 1;
    }

    private void auditCreate(AgentPromptConfig config) {
        config.setCreateBy(SecurityUtils.getUsername());
        config.setCreateTime(new Date());
        config.setUpdateBy(config.getCreateBy());
        config.setUpdateTime(config.getCreateTime());
    }
}
