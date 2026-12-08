package cn.parkops.agent.domain;

import java.util.Locale;
import java.util.Optional;

public enum AgentTypeEnum {
    ROUTE,
    OPERATION_QUERY,
    DEVICE_DIAGNOSIS,
    INSPECTION,
    KNOWLEDGE,
    REVIEW;

    public boolean isRoutable() {
        return this != ROUTE && this != REVIEW;
    }

    public static Optional<AgentTypeEnum> fromModelValue(String value) {
        if (value == null || value.isBlank()) return Optional.empty();
        try {
            return Optional.of(valueOf(value.strip().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException ignored) {
            return Optional.empty();
        }
    }
}
