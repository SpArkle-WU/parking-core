package cn.parkops.agent.monitor;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class AgentRuntimeMetrics {
    private final AtomicLong requestCount = new AtomicLong();
    private final AtomicLong successCount = new AtomicLong();
    private final AtomicLong failureCount = new AtomicLong();
    private final AtomicLong totalDurationMs = new AtomicLong();
    private final AtomicLong toolCallCount = new AtomicLong();
    private final AtomicLong esFallbackCount = new AtomicLong();
    private final AtomicLong reviewInterceptionCount = new AtomicLong();
    private final AtomicLong fastPathCount = new AtomicLong();
    private final AtomicLong modelCallCount = new AtomicLong();
    private final Instant startedAt = Instant.now();

    public RequestTimer startRequest() {
        requestCount.incrementAndGet();
        return new RequestTimer(this, System.nanoTime());
    }

    public void recordToolCall() {
        toolCallCount.incrementAndGet();
    }

    public void recordFastPath() { fastPathCount.incrementAndGet(); }
    public void recordModelCall() { modelCallCount.incrementAndGet(); }

    public void recordEsFallback() {
        esFallbackCount.incrementAndGet();
    }

    public void recordReview(String review) {
        if (review == null) return;
        String normalized = review.toUpperCase(java.util.Locale.ROOT);
        if (normalized.contains("NEEDS_CONFIRMATION") || normalized.contains("REJECT")) {
            reviewInterceptionCount.incrementAndGet();
        }
    }

    public AgentMetricsSnapshot snapshot() {
        long requests = requestCount.get();
        long successes = successCount.get();
        long completed = successes + failureCount.get();
        double rate = completed == 0 ? 0D : Math.round(successes * 10000D / completed) / 100D;
        long average = completed == 0 ? 0L : Math.round(totalDurationMs.get() / (double) completed);
        return new AgentMetricsSnapshot(requests, successes, failureCount.get(), rate, average,
                toolCallCount.get(), esFallbackCount.get(), reviewInterceptionCount.get(),
                startedAt, Instant.now(), fastPathCount.get(), modelCallCount.get());
    }

    private void finish(boolean success, long startedNanos) {
        if (success) successCount.incrementAndGet();
        else failureCount.incrementAndGet();
        totalDurationMs.addAndGet(Math.max(0L, (System.nanoTime() - startedNanos) / 1_000_000L));
    }

    public static final class RequestTimer {
        private final AgentRuntimeMetrics metrics;
        private final long startedNanos;
        private final java.util.concurrent.atomic.AtomicBoolean finished = new java.util.concurrent.atomic.AtomicBoolean();

        private RequestTimer(AgentRuntimeMetrics metrics, long startedNanos) {
            this.metrics = metrics;
            this.startedNanos = startedNanos;
        }

        public void success() { finish(true); }
        public void failure() { finish(false); }

        private void finish(boolean success) {
            if (finished.compareAndSet(false, true)) metrics.finish(success, startedNanos);
        }
    }
}
