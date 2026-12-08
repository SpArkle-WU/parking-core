package cn.parkops.agent.service;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import cn.parkops.agent.agent.Agent;
import cn.parkops.agent.agent.ReviewAgent;
import cn.parkops.agent.domain.AgentInvocation;
import cn.parkops.agent.domain.AgentTypeEnum;
import cn.parkops.agent.monitor.AgentRuntimeMetrics;
import reactor.core.publisher.Flux;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.any;
import static org.assertj.core.api.Assertions.assertThat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AgentSupervisorTest {
    @Test
    void singleReadOnlyQueryAndKnowledgeSkipReviewForJsonAndStream() {
        for (AgentTypeEnum type : List.of(AgentTypeEnum.OPERATION_QUERY, AgentTypeEnum.KNOWLEDGE)) {
            Agent specialist = mock(Agent.class);
            when(specialist.type()).thenReturn(type);
            when(specialist.process(any())).thenReturn("结果");
            when(specialist.processStream(any())).thenReturn(Flux.just("结果"));
            ReviewAgent review = mock(ReviewAgent.class);
            var supervisor = new AgentSupervisor(List.of(specialist), review, new AgentRuntimeMetrics());
            var invocation = new AgentInvocation("查询", "s1", "Bearer token");
            assertThat(supervisor.process(List.of(type), invocation)).contains("结果");
            assertThat(supervisor.processStream(List.of(type), invocation).collectList().block())
                    .noneMatch(event -> event.agentType() == AgentTypeEnum.REVIEW);
            verifyNoInteractions(review);
        }
    }

    @Test
    void diagnosisInspectionAndCompoundIntentRetainReview() {
        for (List<AgentTypeEnum> types : List.of(List.of(AgentTypeEnum.DEVICE_DIAGNOSIS),
                List.of(AgentTypeEnum.INSPECTION), List.of(AgentTypeEnum.OPERATION_QUERY, AgentTypeEnum.KNOWLEDGE))) {
            var specialists = types.stream().map(type -> {
                Agent agent = mock(Agent.class);
                when(agent.type()).thenReturn(type);
                when(agent.process(any())).thenReturn("事实");
                when(agent.processStream(any())).thenReturn(Flux.just("事实"));
                return agent;
            }).toList();
            ReviewAgent review = mock(ReviewAgent.class);
            when(review.process(any())).thenReturn("审核");
            when(review.processStream(any())).thenReturn(Flux.just("审核"));
            var supervisor = new AgentSupervisor(specialists, review, new AgentRuntimeMetrics());
            var invocation = new AgentInvocation("复合问题", "s1", "Bearer token");
            assertThat(supervisor.process(types, invocation)).contains("审核");
            assertThat(supervisor.processStream(types, invocation).collectList().block())
                    .anyMatch(event -> event.agentType() == AgentTypeEnum.REVIEW);
            verify(review).process(any());
            verify(review).processStream(any());
        }
    }
    @Test
    void recognizesNestedTransientConnectionFailures() {
        RuntimeException error = new RuntimeException("agent failed",
                new IOException("Connection reset by peer"));

        assertTrue(AgentSupervisor.isTransientConnectionError(error));
        assertEquals("连接暂时中断，自动重试后仍未恢复，请稍后重试",
                AgentSupervisor.safeMessage(error));
    }

    @Test
    void doesNotRetryBusinessFailures() {
        assertFalse(AgentSupervisor.isTransientConnectionError(
                new IllegalArgumentException("车库ID必须为正数")));
    }
}
