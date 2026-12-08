package cn.parkops.agent.tools;

import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;

@Component("parkOpsMcpToolCallbacks")
public class McpToolCallbacks {
    private final ObjectProvider<SyncMcpToolCallbackProvider> provider;
    private final boolean enabled;

    public McpToolCallbacks(ObjectProvider<SyncMcpToolCallbackProvider> provider,
                            @Value("${parkops.agent.tool-mode:LOCAL}") String toolMode) {
        this.provider = provider;
        this.enabled = "MCP".equalsIgnoreCase(toolMode);
    }

    public boolean enabled() { return enabled && provider.getIfAvailable() != null; }

    public ToolCallback[] all() {
        if (!enabled) return new ToolCallback[0];
        SyncMcpToolCallbackProvider callbacks = provider.getIfAvailable();
        return callbacks == null ? new ToolCallback[0] : callbacks.getToolCallbacks();
    }

    public ToolCallback[] named(String... names) {
        return Arrays.stream(all())
                .filter(callback -> matches(callback.getToolDefinition().name(), names))
                .toArray(ToolCallback[]::new);
    }

    private static boolean matches(String actual, String[] names) {
        return Arrays.stream(names).anyMatch(name -> actual.equals(name) || actual.endsWith("_" + name));
    }
}
