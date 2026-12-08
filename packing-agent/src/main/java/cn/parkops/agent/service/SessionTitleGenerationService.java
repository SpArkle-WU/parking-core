package cn.parkops.agent.service;

import org.springframework.stereotype.Service;

import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@Service
public class SessionTitleGenerationService {
    private final SessionSummaryService summaries;
    private final SessionConversationService conversations;
    private final ScheduledThreadPoolExecutor executor = new ScheduledThreadPoolExecutor(1);

    public SessionTitleGenerationService(SessionSummaryService summaries, SessionConversationService conversations) {
        this.summaries = summaries;
        this.conversations = conversations;
    }

    public void schedule(String userId, String sessionId, String transcript) {
        if (transcript == null || transcript.isBlank()) return;
        scheduleAttempt(userId, sessionId, transcript, 0);
    }

    private void scheduleAttempt(String userId, String sessionId, String transcript, int attempt) {
        executor.schedule(() -> {
            try {
                var result = summaries.summarize(sessionId, transcript);
                conversations.generatedSummary(userId, sessionId, result.title(), result.summary());
            } catch (RuntimeException ignored) {
                if (attempt < 3) scheduleAttempt(userId, sessionId, transcript, attempt + 1);
            }
        }, attempt == 0 ? 0 : (long) Math.pow(2, attempt), TimeUnit.SECONDS);
    }
}
