package cn.parkops.agent.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ChatRequest(
        @NotBlank @Size(max = 2000) String question,
        @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,64}") String sessionId,
        boolean deepAnalysis,
        @Pattern(regexp = "[A-Za-z0-9_-]{8,80}") String requestId) {
    public ChatRequest(String question, String sessionId, boolean deepAnalysis) {
        this(question, sessionId, deepAnalysis, null);
    }
}
