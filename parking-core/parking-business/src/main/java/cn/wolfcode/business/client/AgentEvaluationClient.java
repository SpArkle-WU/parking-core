package cn.wolfcode.business.client;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class AgentEvaluationClient {
    private final RestTemplate restTemplate;
    private final String chatUrl;

    public AgentEvaluationClient(@Value("${parkops.agent.base-url:http://127.0.0.1:8090}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(180000);
        this.restTemplate = new RestTemplate(factory);
        this.chatUrl = trimTrailingSlash(baseUrl) + "/api/agent/chat";
    }

    public JsonNode chat(String question, String sessionId, String authorization) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(java.util.Collections.singletonList(MediaType.APPLICATION_JSON));
        headers.set(HttpHeaders.AUTHORIZATION, authorization);
        Map<String, String> request = new LinkedHashMap<>();
        request.put("question", question);
        request.put("sessionId", sessionId);
        return restTemplate.postForObject(chatUrl, new HttpEntity<>(request, headers), JsonNode.class);
    }

    private static String trimTrailingSlash(String value) {
        String result = value == null || value.trim().isEmpty() ? "http://127.0.0.1:8090" : value.trim();
        while (result.endsWith("/")) result = result.substring(0, result.length() - 1);
        return result;
    }
}
