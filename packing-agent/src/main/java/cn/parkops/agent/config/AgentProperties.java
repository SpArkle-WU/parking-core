package cn.parkops.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "parkops.agent")
public record AgentProperties(String coreBaseUrl, Duration connectTimeout, Duration responseTimeout,
                              int maxRouteIntents) {
    public AgentProperties {
        if (coreBaseUrl == null || coreBaseUrl.isBlank()) coreBaseUrl = "http://127.0.0.1:8080";
        if (connectTimeout == null) connectTimeout = Duration.ofSeconds(3);
        if (responseTimeout == null) responseTimeout = Duration.ofSeconds(10);
        if (maxRouteIntents < 1) maxRouteIntents = 3;
    }
}
