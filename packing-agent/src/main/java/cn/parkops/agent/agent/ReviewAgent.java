package cn.parkops.agent.agent;

import cn.parkops.agent.domain.AgentTypeEnum;
import cn.parkops.agent.service.AgentConfigurationRegistry;
import cn.parkops.agent.tools.McpToolCallbacks;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Component
public class ReviewAgent extends AbstractAgent {
    private final String prompt;
    private final AgentConfigurationRegistry configurationRegistry;

    public ReviewAgent(@Qualifier("agentChatClient") ChatClient client,
                       McpToolCallbacks mcpToolCallbacks,
                       AgentConfigurationRegistry configurationRegistry,
                       @Value("classpath:prompts/review-system.st") Resource prompt) throws IOException {
        super(client, mcpToolCallbacks, configurationRegistry);
        this.configurationRegistry = configurationRegistry;
        this.prompt = prompt.getContentAsString(StandardCharsets.UTF_8);
    }

    @Override public AgentTypeEnum type() { return AgentTypeEnum.REVIEW; }
    @Override protected String systemPrompt() { return configurationRegistry.prompt(type(), prompt); }
}
