package cn.parkops.agent.agent;

import cn.parkops.agent.config.AgentProperties;
import cn.parkops.agent.service.AgentConfigurationRegistry;
import cn.parkops.agent.domain.AgentInvocation;
import cn.parkops.agent.domain.AgentTypeEnum;
import cn.parkops.agent.domain.RouteDecision;
import cn.parkops.agent.route.RouteDecisionParser;
import cn.parkops.agent.tools.McpToolCallbacks;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Component
public class RouteAgent extends AbstractAgent {
    private final RouteDecisionParser parser;
    private final AgentProperties properties;
    private final AgentConfigurationRegistry configurationRegistry;
    private final String prompt;

    @Autowired
    public RouteAgent(@Qualifier("routeChatClient") ChatClient client, RouteDecisionParser parser,
                      AgentProperties properties, McpToolCallbacks mcpToolCallbacks,
                      AgentConfigurationRegistry configurationRegistry,
                      @Value("classpath:prompts/route-system.st") Resource prompt) throws IOException {
        super(client, mcpToolCallbacks, configurationRegistry);
        this.parser = parser;
        this.properties = properties;
        this.configurationRegistry = configurationRegistry;
        this.prompt = prompt.getContentAsString(StandardCharsets.UTF_8);
    }

    RouteAgent(ChatClient client, RouteDecisionParser parser, AgentProperties properties,
               McpToolCallbacks mcpToolCallbacks, Resource prompt) throws IOException {
        super(client, mcpToolCallbacks);
        this.parser = parser;
        this.properties = properties;
        this.configurationRegistry = null;
        this.prompt = prompt.getContentAsString(StandardCharsets.UTF_8);
    }

    public RouteDecision route(String question) {
        return route(question, null);
    }

    public RouteDecision route(String question, cn.parkops.agent.monitor.RequestUsage usage) {
        String raw = process(new AgentInvocation(question, "route", "internal-route-no-tools", false, usage));
        return parser.parse(raw, properties.maxRouteIntents());
    }

    @Override public AgentTypeEnum type() { return AgentTypeEnum.ROUTE; }
    @Override protected String systemPrompt() { return configurationRegistry == null ? prompt : configurationRegistry.prompt(type(), prompt); }
}
