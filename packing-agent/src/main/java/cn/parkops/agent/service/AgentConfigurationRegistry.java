package cn.parkops.agent.service;

import cn.parkops.agent.client.AgentConfigurationClient;
import cn.parkops.agent.config.AgentRuntimeSnapshot;
import cn.parkops.agent.domain.AgentTypeEnum;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Agent 配置的进程内缓存，Core 暂时不可用时保持上次有效值。 */
@Component
public class AgentConfigurationRegistry {
    private static final long REFRESH_INTERVAL_MS = 60_000L;
    private final AgentConfigurationClient client;
    private final Map<AgentTypeEnum, AgentRuntimeSnapshot> configs = new ConcurrentHashMap<>();
    private final AtomicLong refreshedAt = new AtomicLong();

    public AgentConfigurationRegistry(AgentConfigurationClient client) { this.client = client; }

    @PostConstruct
    public void load() { refresh(); }

    public boolean isEnabled(AgentTypeEnum type) {
        refreshIfDue();
        AgentRuntimeSnapshot snapshot = configs.get(type);
        return snapshot == null || snapshot.enabled();
    }

    public String prompt(AgentTypeEnum type, String fallback) {
        refreshIfDue();
        AgentRuntimeSnapshot snapshot = configs.get(type);
        return snapshot != null && StringUtils.hasText(snapshot.promptContent()) ? snapshot.promptContent() : fallback;
    }

    public Optional<AgentRuntimeSnapshot> configuration(AgentTypeEnum type) {
        refreshIfDue();
        return Optional.ofNullable(configs.get(type));
    }

    public void registerFallback(AgentTypeEnum type) {
        configs.putIfAbsent(type, new AgentRuntimeSnapshot(type, true, null, null, null, null, null, null));
    }

    private void refreshIfDue() {
        if (System.currentTimeMillis() - refreshedAt.get() >= REFRESH_INTERVAL_MS) refresh();
    }

    private synchronized void refresh() {
        if (System.currentTimeMillis() - refreshedAt.get() < REFRESH_INTERVAL_MS) return;
        List<AgentRuntimeSnapshot> loaded = client.fetch();
        if (!loaded.isEmpty()) {
            for (AgentRuntimeSnapshot snapshot : loaded) configs.put(snapshot.type(), snapshot);
        }
        refreshedAt.set(System.currentTimeMillis());
    }
}
