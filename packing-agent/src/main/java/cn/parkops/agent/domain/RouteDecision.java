package cn.parkops.agent.domain;

import java.util.List;

public record RouteDecision(List<AgentTypeEnum> intents, List<String> missingParameters,
                            String clarification) {
    public RouteDecision {
        intents = intents == null ? List.of() : List.copyOf(intents);
        missingParameters = missingParameters == null ? List.of() : List.copyOf(missingParameters);
    }

    public static RouteDecision clarify(String message) {
        return new RouteDecision(List.of(), List.of(), message);
    }
}
