package cn.parkops.agent.agent;

import cn.parkops.agent.domain.AgentInvocation;
import cn.parkops.agent.tools.McpToolCallbacks;
import cn.parkops.agent.monitor.AgentRuntimeMetrics;
import cn.parkops.agent.monitor.RequestUsage;
import org.springframework.ai.support.ToolCallbacks;
import cn.parkops.agent.service.AgentConfigurationRegistry;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;

import java.util.HashMap;
import java.util.Map;
import java.util.Arrays;

public abstract class AbstractAgent implements Agent {
    public static final String AUTHORIZATION_CONTEXT = "parkops.authorization";
    private final ChatClient chatClient;
    private final McpToolCallbacks mcpToolCallbacks;
    private final AgentConfigurationRegistry configurationRegistry;
    private AgentRuntimeMetrics metrics = new AgentRuntimeMetrics();

    protected AbstractAgent(ChatClient chatClient, McpToolCallbacks mcpToolCallbacks,
                            AgentConfigurationRegistry configurationRegistry) {
        this.chatClient = chatClient;
        this.mcpToolCallbacks = mcpToolCallbacks;
        this.configurationRegistry = configurationRegistry;
    }

    protected AbstractAgent(ChatClient chatClient, McpToolCallbacks mcpToolCallbacks) {
        this(chatClient, mcpToolCallbacks, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    void setMetrics(AgentRuntimeMetrics metrics) {
        this.metrics = metrics;
    }

    protected abstract String systemPrompt();

    protected Object[] tools() {
        return new Object[0];
    }

    protected ToolCallback[] mcpTools() { return new ToolCallback[0]; }

    /** Share Agent-owned knowledge retrieval policy in both tool modes. */
    protected Object[] localToolsInMcpMode() { return new Object[0]; }

    @Override
    public String process(AgentInvocation invocation) {
        ensureEnabled();
        var request = request(invocation);
        return request.call().content();
    }

    @Override
    public Flux<String> processStream(AgentInvocation invocation) {
        ensureEnabled();
        return request(invocation).stream().content();
    }

    private void ensureEnabled() {
        if (configurationRegistry != null && !configurationRegistry.isEnabled(type())) {
            throw new IllegalStateException("Agent 已在后台配置中停用: " + type());
        }
    }

    private ChatClient.ChatClientRequestSpec request(AgentInvocation invocation) {
        String prompt = systemPrompt();
        if (invocation.deepAnalysis()) {
            prompt += "\n\n深度分析模式：在完成必要的工具查询后，仔细核对数据、条件和不确定性；给出更完整的结论、关键依据与必要限制。不要展示隐藏思维链，不得编造工具未返回的事实，也不得扩大权限或执行额外操作。";
        }
        var request = chatClient.prompt().system(prompt).user(invocation.question());
        String toolMode = null;
        if (configurationRegistry != null) {
            var snapshot = configurationRegistry.configuration(type()).orElse(null);
            if (snapshot != null) toolMode = snapshot.toolMode();
            if (snapshot != null && (StringUtils.hasText(snapshot.modelName()) || snapshot.temperature() != null
                    || snapshot.maxTokens() != null)) {
                var options = ChatOptions.builder();
                if (StringUtils.hasText(snapshot.modelName())) options.model(snapshot.modelName());
                if (snapshot.temperature() != null) options.temperature(snapshot.temperature().doubleValue());
                if (snapshot.maxTokens() != null) options.maxTokens(snapshot.maxTokens());
                request.options(options.build());
            }
        }
        boolean localEnabled = !StringUtils.hasText(toolMode)
                ? !mcpToolCallbacks.enabled() : !"MCP".equalsIgnoreCase(toolMode);
        boolean mcpEnabled = !StringUtils.hasText(toolMode)
                ? mcpToolCallbacks.enabled() : !"LOCAL".equalsIgnoreCase(toolMode);
        Object[] requestTools = localEnabled ? tools() : localToolsInMcpMode();
        ToolCallback[] remoteTools = mcpEnabled ? authorizedMcpTools(invocation) : new ToolCallback[0];
        Map<String, Object> serverContext = new HashMap<>();
        if (invocation.usage() != null) serverContext.put(RequestUsage.CONTEXT_KEY, invocation.usage());
        if (requestTools.length > 0 || remoteTools.length > 0) {
            serverContext.put(AUTHORIZATION_CONTEXT, invocation.authorization());
            if (remoteTools.length > 0) request.toolCallbacks(remoteTools);
            if (requestTools.length > 0) request.toolCallbacks(Arrays.stream(ToolCallbacks.from(requestTools))
                    .map(callback -> new CountedLocalToolCallback(callback, invocation.usage())).toArray(ToolCallback[]::new));
        }
        if (!serverContext.isEmpty()) request.toolContext(Map.copyOf(serverContext));
        return request;
    }

    private ToolCallback[] authorizedMcpTools(AgentInvocation invocation) {
        return Arrays.stream(mcpTools())
                .map(callback -> new AuthorizedMcpToolCallback(callback, invocation.authorization(), metrics, invocation.usage()))
                .toArray(ToolCallback[]::new);
    }

    /**
     * DashScope tool execution does not reliably retain ChatClient.toolContext.
     * Bind the request credential at the callback boundary before MCP converts it to _meta.
     */
    private static final class AuthorizedMcpToolCallback implements ToolCallback {
        private final ToolCallback delegate;
        private final String authorization;
        private final AgentRuntimeMetrics metrics;
        private final RequestUsage usage;

        private AuthorizedMcpToolCallback(ToolCallback delegate, String authorization, AgentRuntimeMetrics metrics, RequestUsage usage) {
            this.delegate = delegate;
            this.authorization = authorization;
            this.metrics = metrics;
            this.usage = usage;
        }

        @Override
        public ToolDefinition getToolDefinition() {
            return delegate.getToolDefinition();
        }

        @Override public ToolMetadata getToolMetadata() { return delegate.getToolMetadata(); }

        @Override
        public String call(String input) {
            metrics.recordToolCall();
            if (usage != null) usage.toolCall();
            RequestUsage.bind(usage);
            try { return delegate.call(input, context(null)); } finally { RequestUsage.clear(); }
        }

        @Override
        public String call(String input, ToolContext toolContext) {
            metrics.recordToolCall();
            if (usage != null) usage.toolCall();
            RequestUsage.bind(usage);
            try { return delegate.call(input, context(toolContext)); } finally { RequestUsage.clear(); }
        }

        private ToolContext context(ToolContext original) {
            Map<String, Object> values = new HashMap<>();
            if (original != null && original.getContext() != null) values.putAll(original.getContext());
            // Local counter state must never be serialized to the remote MCP server.
            values.remove(RequestUsage.CONTEXT_KEY);
            if (StringUtils.hasText(authorization)) values.put(AUTHORIZATION_CONTEXT, authorization);
            return new ToolContext(Map.copyOf(values));
        }
    }

    private static final class CountedLocalToolCallback implements ToolCallback {
        private final ToolCallback delegate;
        private final RequestUsage usage;

        private CountedLocalToolCallback(ToolCallback delegate, RequestUsage usage) {
            this.delegate = delegate;
            this.usage = usage;
        }
        @Override public ToolDefinition getToolDefinition() { return delegate.getToolDefinition(); }
        @Override public ToolMetadata getToolMetadata() { return delegate.getToolMetadata(); }
        @Override public String call(String input) {
            if (usage != null) usage.toolCall();
            RequestUsage.bind(usage);
            try { return delegate.call(input); } finally { RequestUsage.clear(); }
        }
        @Override public String call(String input, ToolContext context) {
            if (usage != null) usage.toolCall();
            RequestUsage.bind(usage);
            try { return delegate.call(input, context); } finally { RequestUsage.clear(); }
        }
    }
}
