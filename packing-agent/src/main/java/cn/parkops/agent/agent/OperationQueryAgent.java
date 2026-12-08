package cn.parkops.agent.agent;

import cn.parkops.agent.domain.AgentTypeEnum;
import cn.parkops.agent.service.AgentConfigurationRegistry;
import cn.parkops.agent.tools.ParkingQueryTools;
import cn.parkops.agent.tools.McpToolCallbacks;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Component
public class OperationQueryAgent extends AbstractAgent {
    private final ParkingQueryTools queryTools;
    private final McpToolCallbacks mcpToolCallbacks;
    private final AgentConfigurationRegistry configurationRegistry;
    private final String prompt;

    public OperationQueryAgent(@Qualifier("agentChatClient") ChatClient client,
                               ParkingQueryTools queryTools,
                               McpToolCallbacks mcpToolCallbacks,
                               AgentConfigurationRegistry configurationRegistry,
                               @Value("classpath:prompts/operation-query-system.st") Resource prompt) throws IOException {
        super(client, mcpToolCallbacks, configurationRegistry);
        this.queryTools = queryTools;
        this.mcpToolCallbacks = mcpToolCallbacks;
        this.configurationRegistry = configurationRegistry;
        this.prompt = prompt.getContentAsString(StandardCharsets.UTF_8);
    }

    @Override public AgentTypeEnum type() { return AgentTypeEnum.OPERATION_QUERY; }
    @Override protected String systemPrompt() { return configurationRegistry.prompt(type(), prompt); }
    @Override protected Object[] tools() { return new Object[]{queryTools}; }
    @Override protected org.springframework.ai.tool.ToolCallback[] mcpTools() {
        return mcpToolCallbacks.named("listGarages", "listParkingSpots", "listDevices", "listSensors",
                "listSensorData", "listActiveAlarms");
    }
}
