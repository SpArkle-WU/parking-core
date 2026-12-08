package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.AgentPromptConfig;
import cn.wolfcode.business.domain.AgentRuntimeConfig;
import cn.wolfcode.business.domain.AgentRuntimeSnapshot;

import java.util.List;

public interface IAgentConfigService {
    List<AgentPromptConfig> listPrompts(AgentPromptConfig query);
    AgentPromptConfig getPrompt(Long id);
    AgentPromptConfig savePrompt(AgentPromptConfig config);
    AgentPromptConfig updatePrompt(AgentPromptConfig config);
    boolean enablePrompt(Long id);
    boolean disablePrompt(Long id);
    List<AgentRuntimeConfig> listRuntimeConfigs();
    AgentRuntimeConfig getRuntimeConfig(String agentType);
    AgentRuntimeConfig updateRuntimeConfig(AgentRuntimeConfig config);
    List<AgentRuntimeSnapshot> listPublicRuntimeConfigs();
}
