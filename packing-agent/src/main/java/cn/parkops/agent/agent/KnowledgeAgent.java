package cn.parkops.agent.agent;

import cn.parkops.agent.domain.AgentTypeEnum;
import cn.parkops.agent.service.AgentConfigurationRegistry;
import cn.parkops.agent.tools.KnowledgeTools;
import cn.parkops.agent.tools.McpToolCallbacks;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Component
public class KnowledgeAgent extends AbstractAgent {
    private final KnowledgeTools knowledgeTools;
    private final McpToolCallbacks mcpToolCallbacks;
    private final AgentConfigurationRegistry configurationRegistry;
    private final String prompt;

    public KnowledgeAgent(@Qualifier("agentChatClient") ChatClient client,
                          KnowledgeTools knowledgeTools,
                          McpToolCallbacks mcpToolCallbacks,
                          AgentConfigurationRegistry configurationRegistry,
                          @Value("classpath:prompts/knowledge-system.st") Resource prompt) throws IOException {
        super(client, mcpToolCallbacks, configurationRegistry);
        this.knowledgeTools = knowledgeTools;
        this.mcpToolCallbacks = mcpToolCallbacks;
        this.configurationRegistry = configurationRegistry;
        this.prompt = prompt.getContentAsString(StandardCharsets.UTF_8);
    }

    @Override public AgentTypeEnum type() { return AgentTypeEnum.KNOWLEDGE; }
    @Override protected String systemPrompt() { return configurationRegistry.prompt(type(), prompt); }
    @Override protected Object[] tools() { return new Object[]{knowledgeTools}; }
    @Override protected org.springframework.ai.tool.ToolCallback[] mcpTools() { return new org.springframework.ai.tool.ToolCallback[0]; }
    @Override protected Object[] localToolsInMcpMode() { return new Object[]{knowledgeTools}; }
}
