package cn.parkops.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "parkops.session.mysql")
public record SessionMysqlProperties(boolean enabled, String url, String username, String password) { }
