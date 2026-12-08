package cn.parkops.agent.service;

import cn.parkops.agent.agent.RouteAgent;
import cn.parkops.agent.client.ParkingBusinessOperations;
import cn.parkops.agent.client.ParkingCoreException;
import cn.parkops.agent.client.ParkingPrincipal;
import cn.parkops.agent.domain.*;
import cn.parkops.agent.fastpath.*;
import cn.parkops.agent.knowledge.KnowledgeSnippet;
import cn.parkops.agent.knowledge.LocalKnowledgeBase;
import cn.parkops.agent.monitor.AgentRuntimeMetrics;
import cn.parkops.agent.monitor.RequestUsage;
import cn.parkops.agent.monitor.RequestUsageStore;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ParkingWorkflowOrchestratorTest {
    @Test
    void businessFastPathsUseCoreAndNeverInvokeRouterSupervisorOrTitleModel() throws Exception {
        Fixture f = new Fixture(true);
        var mapper = new ObjectMapper();
        when(f.business.parkingSpotSummary(anyString(), eq(2L))).thenReturn(mapper.readTree(
                "{\"total\":9,\"available\":3,\"occupied\":4,\"maintenance\":1,\"reserved\":1}"));
        when(f.business.deviceCount(anyString(), eq(2L))).thenReturn(mapper.readTree("{\"total\":123}"));
        when(f.business.activeAlarmCount(anyString(), eq(2L))).thenReturn(mapper.readTree("{\"total\":7}"));
        when(f.business.deviceDetail(anyString(), eq(17L))).thenReturn(mapper.readTree(
                "{\"id\":17,\"garageId\":2,\"status\":1,\"deviceName\":\"灯\"}"));
        String[] questions = {"2号车库有多少个车位", "2号车库设备数量", "2号车库活动告警总数", "2号车库设备17当前状态"};
        String[] answers = {"9个车位", "123台设备", "7条活动告警", "故障"};
        for (int i = 0; i < questions.length; i++) {
            var response = f.orchestrator.chat(questions[i], "s1", "Bearer token", false, "request-" + i);
            assertThat(response.content()).contains(answers[i], "来源：");
            assertThat(response.statistics().modelCallCount()).isZero();
            assertThat(response.statistics().toolCallCount()).isEqualTo(1);
            assertThat(response.statistics().fastPathHit()).isTrue();
            assertThat(response.statistics().requestId()).isEqualTo("request-" + i);
        }
        verifyNoInteractions(f.route, f.supervisor, f.titles);
        verify(f.conversations, times(4)).append(eq(7L), eq("s1"), eq("assistant"), anyString(), eq("completed"));
    }

    @Test
    void knowledgeMetadataAndOriginalUseExactLoadedTextWithoutModelOrVectorSearch() {
        Fixture f = new Fixture(true);
        when(f.knowledge.all()).thenReturn(List.of(snippet("灯具巡检", "先断电，再检查接线。")));
        assertThat(f.orchestrator.chat("查询《设备操作规程》的版本", "s1", "Bearer token").content()).contains("v2.0");
        assertThat(f.orchestrator.chat("查询《设备操作规程》的章节", "s1", "Bearer token").content()).contains("灯具巡检");
        var result = f.orchestrator.chat("返回《设备操作规程》“灯具巡检”章节原文", "s1", "Bearer token");
        assertThat(result.content()).contains("先断电，再检查接线。", "v2.0", "manual.md");
        assertThat(result.statistics().modelCallCount()).isZero();
        verify(f.knowledge, times(3)).all();
        verifyNoMoreInteractions(f.knowledge);
        verifyNoInteractions(f.route, f.supervisor, f.titles);
    }

    @Test
    void streamEndsWithPerRequestStatisticsAndDoesNotGenerateModelTitle() throws Exception {
        Fixture f = new Fixture(true);
        when(f.business.deviceCount(anyString(), anyLong())).thenReturn(new ObjectMapper().readTree("{\"total\":2}"));
        var events = f.orchestrator.chatStream("2号车库设备数量", "s1", "Bearer token", false, "sse-request")
                .collectList().block(Duration.ofSeconds(5));
        assertThat(events).extracting(AgentStreamEvent::type).containsExactly("status", "content", "done", "statistics");
        var statistics = events.get(3).statistics();
        assertThat(statistics.modelCallCount()).isZero();
        assertThat(statistics.toolCallCount()).isEqualTo(1);
        assertThat(statistics.fastPathIntent()).isEqualTo("DEVICE_COUNT");
        verifyNoInteractions(f.route, f.supervisor, f.titles);
    }

    @Test
    void deepAnalysisAndDisabledSwitchBypassFastPathAndPreserveUsage() {
        for (boolean enabled : List.of(true, false)) {
            Fixture f = new Fixture(enabled);
            when(f.conversations.promptWithHistory(7L, "s1", "2号车库设备数量")).thenReturn("带历史的问题");
            when(f.route.route(eq("带历史的问题"), any(RequestUsage.class))).thenAnswer(call -> {
                RequestUsage usage = call.getArgument(1);
                usage.modelCall();
                return new RouteDecision(List.of(AgentTypeEnum.OPERATION_QUERY), List.of(), null);
            });
            when(f.supervisor.process(anyList(), any())).thenAnswer(call -> {
                AgentInvocation invocation = call.getArgument(1);
                invocation.usage().modelCall();
                invocation.usage().toolCall();
                return "普通工作流";
            });
            var result = f.orchestrator.chat("2号车库设备数量", "s1", "Bearer token", enabled, "bypass-request");
            assertThat(result.fastPath()).isNull();
            assertThat(result.statistics().modelCallCount()).isEqualTo(2);
            assertThat(result.statistics().fastPathDecision()).isEqualTo(enabled ? "DEEP_ANALYSIS" : "DISABLED");
            verify(f.business, never()).deviceCount(anyString(), anyLong());
        }
    }

    @Test
    void fastPathFailureRecordsAttemptAndDoesNotFallbackToModel() {
        Fixture f = new Fixture(true);
        when(f.business.deviceCount(anyString(), anyLong())).thenThrow(new ParkingCoreException(403, "无车库权限"));
        assertThatThrownBy(() -> f.orchestrator.chat("2号车库设备数量", "s1", "Bearer token"))
                .isInstanceOf(ParkingCoreException.class);
        var record = f.store.recent(7, "s1").get(0);
        assertThat(record.status()).isEqualTo("failed");
        assertThat(record.toolCallCount()).isEqualTo(1);
        assertThat(record.modelCallCount()).isZero();
        verifyNoInteractions(f.route, f.supervisor, f.titles);
    }

    @Test
    void authenticationFailureRunsNeitherQueryNorModel() {
        Fixture f = new Fixture(true);
        when(f.business.currentUser(anyString())).thenThrow(new ParkingCoreException(401, "未登录"));
        assertThatThrownBy(() -> f.orchestrator.chat("2号车库设备数量", "s1", "Bearer bad"))
                .isInstanceOf(ParkingCoreException.class);
        assertThat(f.store.recent(7, null)).isEmpty();
        verifyNoInteractions(f.route, f.supervisor, f.titles, f.knowledge);
        verify(f.business, never()).deviceCount(anyString(), anyLong());
    }

    @Test
    void cancellationKeepsPartialConversationAndRecordsCancelledStatistics() throws Exception {
        Fixture f = new Fixture(true);
        when(f.conversations.promptWithHistory(7L, "s1", "请分析设备故障")).thenReturn("请分析设备故障");
        when(f.route.route(anyString(), any(RequestUsage.class))).thenAnswer(call -> {
            ((RequestUsage) call.getArgument(1)).modelCall();
            return new RouteDecision(List.of(AgentTypeEnum.DEVICE_DIAGNOSIS), List.of(), null);
        });
        when(f.supervisor.processStream(anyList(), any())).thenAnswer(call -> {
            ((AgentInvocation) call.getArgument(1)).usage().modelCall();
            return Flux.concat(Flux.just(AgentStreamEvent.content(AgentTypeEnum.DEVICE_DIAGNOSIS, "已生成部分")), Flux.never());
        });
        CountDownLatch stored = new CountDownLatch(1);
        doAnswer(call -> { stored.countDown(); return call.callRealMethod(); }).when(f.store).record(any(), eq("cancelled"));
        StepVerifier.create(f.orchestrator.chatStream("请分析设备故障", "s1", "Bearer token", false, "cancel-request"))
                .expectNextMatches(event -> "已生成部分".equals(event.content())).thenCancel().verify(Duration.ofSeconds(5));
        assertThat(stored.await(2, TimeUnit.SECONDS)).isTrue();
        var record = f.store.recent(7, "s1").get(0);
        assertThat(record.status()).isEqualTo("cancelled");
        assertThat(record.modelCallCount()).isEqualTo(2);
        assertThat(record.fastPathHit()).isFalse();
        verify(f.conversations, timeout(2000)).append(7L, "s1", "assistant", "已生成部分", "cancelled");
    }

    private static KnowledgeSnippet snippet(String section, String content) {
        return new KnowledgeSnippet("设备操作规程", "manual.md", "v2.0", section, content, 0, List.of(), "引用");
    }

    private static class Fixture {
        final ParkingBusinessOperations business = mock(ParkingBusinessOperations.class);
        final LocalKnowledgeBase knowledge = mock(LocalKnowledgeBase.class);
        final RouteAgent route = mock(RouteAgent.class);
        final AgentSupervisor supervisor = mock(AgentSupervisor.class);
        final SessionConversationService conversations = mock(SessionConversationService.class);
        final SessionTitleGenerationService titles = mock(SessionTitleGenerationService.class);
        final RequestUsageStore store = spy(new RequestUsageStore());
        final ParkingWorkflowOrchestrator orchestrator;
        Fixture(boolean enabled) {
            when(business.currentUser(anyString())).thenReturn(new ParkingPrincipal(7, "operator"));
            orchestrator = new ParkingWorkflowOrchestrator(business, route, supervisor, conversations, titles,
                    new DeterministicQueryRouter(), new FastPathExecutor(business, knowledge,
                    new DeterministicResponseFormatter(), new AgentRuntimeMetrics()), enabled, store);
        }
    }
}
