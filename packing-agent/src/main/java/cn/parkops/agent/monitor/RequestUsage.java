package cn.parkops.agent.monitor;

import java.time.Instant;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/** Explicit request state; tool callbacks bind it only for the synchronous tool invocation. */
public final class RequestUsage {
    public static final String CONTEXT_KEY = "parkops.requestUsage";
    private final String requestId;
    private final String sessionId;
    private final Instant startedAt = Instant.now();
    private final long startedNanos = System.nanoTime();
    private final AtomicLong modelCalls = new AtomicLong();
    private final AtomicLong toolCalls = new AtomicLong();
    private volatile Long userId;
    private volatile boolean fastPathHit;
    private volatile String fastPathIntent;
    private volatile String fastPathDecision = "NOT_EVALUATED";
    private final AtomicReference<String> retrievalMode = new AtomicReference<>();
    private final AtomicReference<List<String>> retrievedCitations = new AtomicReference<>(List.of());
    private volatile Boolean noAnswer;
    private volatile boolean retrievalDegraded;
    private static final ThreadLocal<RequestUsage> CURRENT = new ThreadLocal<>();

    public RequestUsage(String requestId, String sessionId) {
        if (requestId != null && !requestId.matches("[A-Za-z0-9_-]{8,80}")) {
            throw new IllegalArgumentException("requestId格式错误");
        }
        this.requestId = requestId == null ? "req-" + UUID.randomUUID() : requestId;
        this.sessionId = sessionId;
    }

    public void authenticate(long userId) { this.userId = userId; }
    public Long userId() { return userId; }
    public void modelCall() { modelCalls.incrementAndGet(); }
    public void toolCall() { toolCalls.incrementAndGet(); }
    public static RequestUsage current() { return CURRENT.get(); }
    public static void bind(RequestUsage usage) { if (usage == null) CURRENT.remove(); else CURRENT.set(usage); }
    public static void clear() { CURRENT.remove(); }
    public void knowledge(String mode, List<String> citations, boolean empty, boolean degraded) {
        retrievalMode.set(mode);
        retrievedCitations.set(citations == null ? List.of() : List.copyOf(new ArrayList<>(citations)));
        noAnswer = empty;
        retrievalDegraded = degraded;
    }
    public void fastPath(String decision, String intent) {
        fastPathDecision = decision;
        fastPathIntent = intent;
        fastPathHit = "HIT".equals(decision);
    }

    public Snapshot snapshot(String status) {
        return new Snapshot(requestId, sessionId, modelCalls.get(), toolCalls.get(), fastPathHit,
                fastPathIntent, fastPathDecision, status,
                Math.max(0, (System.nanoTime() - startedNanos) / 1_000_000), startedAt, Instant.now(),
                retrievalMode.get(), retrievedCitations.get(), noAnswer, retrievalDegraded);
    }

    public record Snapshot(String requestId, String sessionId, long modelCallCount, long toolCallCount,
                           boolean fastPathHit, String fastPathIntent, String fastPathDecision,
                           String status, long durationMs, Instant startedAt, Instant recordedAt,
                           String retrievalMode, List<String> retrievedCitations, Boolean noAnswer,
                           boolean retrievalDegraded) {
        public Snapshot {
            retrievedCitations = retrievedCitations == null ? List.of() : List.copyOf(retrievedCitations);
        }
    }
}
