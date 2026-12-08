package cn.parkops.mcp.config;

import cn.parkops.mcp.tools.ParkingReadOnlyMcpTools;
import cn.parkops.mcp.tools.KnowledgeReadOnlyMcpTools;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.server.McpSyncServerExchange;
import io.modelcontextprotocol.spec.McpSchema;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.mcp.McpToolUtils;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

@Configuration
public class McpServerConfig {
    @Bean
    ToolCallbackProvider parkingReadOnlyTools(ParkingReadOnlyMcpTools parkingTools,
                                              KnowledgeReadOnlyMcpTools knowledgeTools) {
        return MethodToolCallbackProvider.builder().toolObjects(parkingTools, knowledgeTools).build();
    }

    /**
     * Spring AI 1.1.2's default converter drops CallToolRequest.meta before
     * invoking a ToolCallback. Preserve that metadata for per-request auth.
     */
    @Bean
    List<McpServerFeatures.SyncToolSpecification> parkingReadOnlyToolSpecifications(
            ToolCallbackProvider parkingReadOnlyTools) {
        List<McpServerFeatures.SyncToolSpecification> specifications = new ArrayList<>();
        for (ToolCallback callback : parkingReadOnlyTools.getToolCallbacks()) {
            McpServerFeatures.SyncToolSpecification standard = McpToolUtils.toSyncToolSpecification(callback);
            specifications.add(new McpServerFeatures.SyncToolSpecification(
                    standard.tool(),
                    (BiFunction<McpSyncServerExchange, Map<String, Object>, McpSchema.CallToolResult>) null,
                    (exchange, request) -> invokeWithContext(callback, exchange, request)));
        }
        return specifications;
    }

    private static McpSchema.CallToolResult invokeWithContext(ToolCallback callback,
                                                                McpSyncServerExchange exchange,
                                                                McpSchema.CallToolRequest request) {
        try {
            Map<String, Object> context = new HashMap<>();
            context.put(McpToolUtils.TOOL_CONTEXT_MCP_EXCHANGE_KEY, exchange);
            if (request.meta() != null) context.putAll(request.meta());
            String result = callback.call(
                    toJson(request.arguments()),
                    new ToolContext(Map.copyOf(context)));
            return new McpSchema.CallToolResult(List.of(new McpSchema.TextContent(result)), false);
        }
        catch (Exception exception) {
            String message = exception.getMessage() == null ? exception.toString() : exception.getMessage();
            return new McpSchema.CallToolResult(List.of(new McpSchema.TextContent(message)), true);
        }
    }

    private static String toJson(Map<String, Object> arguments) {
        return org.springframework.ai.model.ModelOptionsUtils.toJsonString(arguments == null ? Map.of() : arguments);
    }
}
