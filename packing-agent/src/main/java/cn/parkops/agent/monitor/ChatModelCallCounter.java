package cn.parkops.agent.monitor;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import org.springframework.ai.chat.observation.ChatModelObservationContext;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.stereotype.Component;

/** Each provider observation represents one inference round, including post-tool rounds. */
@Component
public class ChatModelCallCounter implements ObservationHandler<ChatModelObservationContext> {
    private final AgentRuntimeMetrics metrics;

    public ChatModelCallCounter(AgentRuntimeMetrics metrics) { this.metrics = metrics; }

    @Override
    public void onStart(ChatModelObservationContext context) {
        metrics.recordModelCall();
        if (context.getRequest().getOptions() instanceof ToolCallingChatOptions options && options.getToolContext() != null) {
            Object usage = options.getToolContext().get(RequestUsage.CONTEXT_KEY);
            if (usage instanceof RequestUsage requestUsage) requestUsage.modelCall();
        }
    }

    @Override
    public boolean supportsContext(Observation.Context context) {
        return context instanceof ChatModelObservationContext;
    }
}
