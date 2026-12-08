package cn.parkops.agent.domain;

public record AgentInvocation(String question, String conversationId, String authorization, boolean deepAnalysis,
                              cn.parkops.agent.monitor.RequestUsage usage) {
    public AgentInvocation(String question, String conversationId, String authorization, boolean deepAnalysis) {
        this(question, conversationId, authorization, deepAnalysis, null);
    }
    public AgentInvocation(String question, String conversationId, String authorization) {
        this(question, conversationId, authorization, false);
    }
}
