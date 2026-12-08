package cn.parkops.agent.config;

import cn.parkops.agent.tools.McpToolCallbacks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.Map;

@Component
@ConditionalOnProperty(prefix = "parkops.agent", name = "tool-mode", havingValue = "MCP")
public class McpClientReadiness implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(McpClientReadiness.class);
    private final McpToolCallbacks callbacks;

    public McpClientReadiness(McpToolCallbacks callbacks) {
        this.callbacks = callbacks;
    }

    @Override
    public void run(ApplicationArguments args) {
        var tools = callbacks.all();
        if (tools.length == 0) throw new IllegalStateException("MCP模式没有发现可用工具");
        log.info("MCP tools ready: count={}, names={}", tools.length,
                Arrays.stream(tools).map(tool -> tool.getToolDefinition().name()).sorted().toList());
        var knowledgeTool = Arrays.stream(tools)
                .filter(tool -> tool.getToolDefinition().name().endsWith("searchKnowledge"))
                .findFirst().orElseThrow(() -> new IllegalStateException("MCP知识检索工具未注册"));
        String probe = knowledgeTool.call("{\"question\":\"停车运营巡查\"}", new ToolContext(Map.of()));
        if (!StringUtils.hasText(probe)) throw new IllegalStateException("MCP知识检索探针没有返回内容");
        log.info("MCP read-only knowledge probe passed");
    }
}
