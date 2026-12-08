package cn.parkops.agent.agent;

import cn.parkops.agent.config.AgentProperties;
import cn.parkops.agent.domain.AgentTypeEnum;
import cn.parkops.agent.route.RouteDecisionParser;
import cn.parkops.agent.tools.McpToolCallbacks;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.core.io.ByteArrayResource;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RouteAgentTest {
    @Test
    void routeUsesTheDedicatedPromptWithoutTools() throws Exception {
        RecordingModel model = new RecordingModel();
        var agent = new RouteAgent(ChatClient.builder(model).build(),
                new RouteDecisionParser(new ObjectMapper()),
                new AgentProperties("http://127.0.0.1:8080", Duration.ofSeconds(1), Duration.ofSeconds(1), 3),
                new McpToolCallbacks(null, "LOCAL"),
                new ByteArrayResource("route-only".getBytes(StandardCharsets.UTF_8)));

        var decision = agent.route("查询我能看到的车库");

        assertThat(agent.type()).isEqualTo(AgentTypeEnum.ROUTE);
        assertThat(agent.tools()).isEmpty();
        assertThat(decision.intents()).containsExactly(AgentTypeEnum.OPERATION_QUERY);
        assertThat(model.prompt.getSystemMessage().getText()).isEqualTo("route-only");
        assertThat(model.prompt.getUserMessage().getText()).isEqualTo("查询我能看到的车库");
        if (model.prompt.getOptions() instanceof ToolCallingChatOptions options) {
            assertThat(options.getToolCallbacks()).isEmpty();
            assertThat(options.getToolContext()).isEmpty();
        }
    }

    private static final class RecordingModel implements ChatModel {
        private Prompt prompt;
        @Override public ChatResponse call(Prompt prompt) {
            this.prompt = prompt;
            String json = "{\"intents\":[\"OPERATION_QUERY\"],\"missingParameters\":[],\"clarification\":null}";
            return new ChatResponse(List.of(new Generation(new AssistantMessage(json))));
        }
    }
}