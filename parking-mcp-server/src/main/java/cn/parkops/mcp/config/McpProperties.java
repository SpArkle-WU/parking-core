package cn.parkops.mcp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "parkops.mcp")
public record McpProperties(String coreBaseUrl, Duration connectTimeout, Duration responseTimeout) {
    public McpProperties {
        if (coreBaseUrl == null || coreBaseUrl.isBlank()) coreBaseUrl = "http://127.0.0.1:8080";
        if (connectTimeout == null) connectTimeout = Duration.ofSeconds(3);
        if (responseTimeout == null) responseTimeout = Duration.ofSeconds(10);
    }
}
