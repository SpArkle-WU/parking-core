package cn.parkops.agent.monitor;

import java.time.Instant;

public record AgentMetricsSnapshot(long requestCount,
                                   long successCount,
                                   long failureCount,
                                   double successRate,
                                   long averageDurationMs,
                                   long toolCallCount,
                                   long esFallbackCount,
                                   long reviewInterceptionCount,
                                   Instant startedAt,
                                   Instant updatedAt,
                                   long fastPathCount,
                                   long modelCallCount) {
}
