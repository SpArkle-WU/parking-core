package cn.parkops.agent.monitor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.List;

/** Bounded diagnostic history. No questions, tool arguments, credentials or model content are stored. */
@Component
public class RequestUsageStore {
    private static final Logger log = LoggerFactory.getLogger(RequestUsageStore.class);
    private static final int MAX_RECORDS = 500;
    private final ArrayDeque<Entry> recent = new ArrayDeque<>();

    public synchronized RequestUsage.Snapshot record(RequestUsage usage, String status) {
        RequestUsage.Snapshot snapshot = usage.snapshot(status);
        if (usage.userId() != null) {
            recent.addFirst(new Entry(usage.userId(), snapshot));
            while (recent.size() > MAX_RECORDS) recent.removeLast();
        }
        log.info("Agent request statistics requestId={} status={} modelCalls={} toolCalls={} fastPath={} intent={} durationMs={}",
                snapshot.requestId(), status, snapshot.modelCallCount(), snapshot.toolCallCount(),
                snapshot.fastPathDecision(), snapshot.fastPathIntent(), snapshot.durationMs());
        return snapshot;
    }

    public synchronized List<RequestUsage.Snapshot> recent(long userId, String sessionId) {
        return recent.stream().filter(entry -> entry.userId == userId)
                .map(Entry::snapshot).filter(item -> sessionId == null || sessionId.equals(item.sessionId()))
                .limit(100).toList();
    }

    private record Entry(long userId, RequestUsage.Snapshot snapshot) { }
}
