package cn.parkops.agent.agent;

import cn.parkops.agent.domain.AgentInvocation;
import cn.parkops.agent.domain.AgentTypeEnum;
import cn.parkops.agent.monitor.AgentRuntimeMetrics;
import cn.parkops.agent.monitor.ChatModelCallCounter;
import cn.parkops.agent.monitor.RequestUsage;
import cn.parkops.agent.tools.McpToolCallbacks;
import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.dashscope.spec.DashScopeApiSpec.ChatCompletion;
import com.alibaba.cloud.ai.dashscope.spec.DashScopeApiSpec.ChatCompletionChunk;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.http.ResponseEntity;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Uses the real provider model/tool loop; only the paid HTTP boundary is mocked. */
class RequestCallCountingTest {
    private static final String TOOL = """
            {"request_id":"round-1","output":{"choices":[{"finish_reason":"tool_calls",
            "message":{"role":"assistant","content":"","tool_calls":[{"id":"call-1",
            "type":"function","function":{"name":"query","arguments":"{}"},"index":0}]}}]}}
            """;
    private static final String ANSWER = """
            {"request_id":"round-2","output":{"choices":[{"finish_reason":"stop",
            "message":{"role":"assistant","content":"查询结果"}}]}}
            """;

    @Test
    void countsActualSynchronousToolAndPostToolInferenceRounds() throws Exception {
        Fixture fixture = new Fixture();
        var mapper = new ObjectMapper();
        when(fixture.api.chatCompletionEntity(any(), any())).thenReturn(
                ResponseEntity.ok(mapper.readValue(TOOL, ChatCompletion.class)),
                ResponseEntity.ok(mapper.readValue(ANSWER, ChatCompletion.class)));
        RequestUsage usage = new RequestUsage("sync-request", "s1");

        assertThat(fixture.agent.process(invocation(usage))).isEqualTo("查询结果");
        assertThat(usage.snapshot("completed").modelCallCount()).isEqualTo(2);
        assertThat(usage.snapshot("completed").toolCallCount()).isEqualTo(1);
        assertThat(fixture.tool.authorization).isEqualTo("Bearer test-token");
        assertThat(fixture.metrics.snapshot().modelCallCount()).isEqualTo(2);
        verify(fixture.api, times(2)).chatCompletionEntity(any(), any());
    }

    @Test
    void countsActualReactiveToolLoopAcrossSchedulerBoundary() throws Exception {
        Fixture fixture = new Fixture();
        var mapper = new ObjectMapper();
        when(fixture.api.chatCompletionStream(any(), any())).thenReturn(
                Flux.just(mapper.readValue(TOOL, ChatCompletionChunk.class)),
                Flux.just(mapper.readValue(ANSWER, ChatCompletionChunk.class)));
        RequestUsage usage = new RequestUsage("stream-request", "s1");

        var content = fixture.agent.processStream(invocation(usage)).collectList().block(Duration.ofSeconds(5));

        assertThat(String.join("", content)).contains("查询结果");
        assertThat(usage.snapshot("completed").modelCallCount()).isEqualTo(2);
        assertThat(usage.snapshot("completed").toolCallCount()).isEqualTo(1);
        assertThat(fixture.tool.authorization).isEqualTo("Bearer test-token");
        verify(fixture.api, times(2)).chatCompletionStream(any(), any());
    }

    @Test
    void concurrentRequestsDoNotShareCounters() throws Exception {
        Fixture fixture = new Fixture();
        var mapper = new ObjectMapper();
        var answer = mapper.readValue(ANSWER, ChatCompletion.class);
        when(fixture.api.chatCompletionEntity(any(), any())).thenReturn(ResponseEntity.ok(answer));
        List<RequestUsage> requests = List.of(new RequestUsage("parallel-a", "s1"), new RequestUsage("parallel-b", "s2"));

        Flux.fromIterable(requests).flatMap(usage -> reactor.core.publisher.Mono.fromCallable(
                () -> fixture.agent.process(invocation(usage))).subscribeOn(Schedulers.parallel())).blockLast(Duration.ofSeconds(5));

        assertThat(requests).allSatisfy(usage -> {
            assertThat(usage.snapshot("completed").modelCallCount()).isEqualTo(1);
            assertThat(usage.snapshot("completed").toolCallCount()).isZero();
        });
        assertThat(fixture.metrics.snapshot().modelCallCount()).isEqualTo(2);
    }

    @Test
    void providerFailureStillCountsAttempt() {
        Fixture fixture = new Fixture();
        when(fixture.api.chatCompletionEntity(any(), any())).thenThrow(new IllegalArgumentException("rejected"));
        RequestUsage usage = new RequestUsage("failed-request", "s1");
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> fixture.agent.process(invocation(usage)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(usage.snapshot("failed").modelCallCount()).isEqualTo(1);
    }

    private static AgentInvocation invocation(RequestUsage usage) {
        return new AgentInvocation("查询设备", "s1", "Bearer test-token", false, usage);
    }

    private static class Fixture {
        final DashScopeApi api = mock(DashScopeApi.class);
        final AgentRuntimeMetrics metrics = new AgentRuntimeMetrics();
        final QueryTool tool = new QueryTool();
        final AbstractAgent agent;
        Fixture() {
            var registry = ObservationRegistry.create();
            registry.observationConfig().observationHandler(new ChatModelCallCounter(metrics));
            var model = DashScopeChatModel.builder().dashScopeApi(api).observationRegistry(registry).build();
            agent = new AbstractAgent(ChatClient.builder(model).build(), new McpToolCallbacks(null, "LOCAL")) {
                @Override public AgentTypeEnum type() { return AgentTypeEnum.OPERATION_QUERY; }
                @Override protected String systemPrompt() { return "只读查询"; }
                @Override protected Object[] tools() { return new Object[]{tool}; }
            };
        }
    }

    static class QueryTool {
        volatile String authorization;
        @Tool(description = "Query authorized devices")
        String query(ToolContext context) {
            authorization = (String) context.getContext().get(AbstractAgent.AUTHORIZATION_CONTEXT);
            return "正常";
        }
    }
}
