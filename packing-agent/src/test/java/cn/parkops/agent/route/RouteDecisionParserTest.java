package cn.parkops.agent.route;

import cn.parkops.agent.domain.AgentTypeEnum;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RouteDecisionParserTest {
    private final RouteDecisionParser parser = new RouteDecisionParser(new ObjectMapper());

    @Test
    void parsesStrictSingleAndCompositeIntents() {
        var single = parser.parse("{\"intents\":[\"OPERATION_QUERY\"],\"missingParameters\":[],\"clarification\":null}", 3);
        assertThat(single.intents()).containsExactly(AgentTypeEnum.OPERATION_QUERY);

        var composite = parser.parse("```json\n{\"intents\":[\"OPERATION_QUERY\",\"INSPECTION\"],\"missingParameters\":[]}\n```", 3);
        assertThat(composite.intents()).containsExactly(AgentTypeEnum.OPERATION_QUERY, AgentTypeEnum.INSPECTION);
    }

    @Test
    void invalidOrExcessiveOutputFallsBackWithoutSelectingAnAgent() {
        for (String output : List.of("OPERATION_QUERY", "{\"intents\":[\"ROUTE\"]}",
                "{\"intents\":[\"UNKNOWN\"]}",
                "{\"intents\":[\"OPERATION_QUERY\",\"INSPECTION\"]}")) {
            var decision = parser.parse(output, 1);
            assertThat(decision.intents()).isEmpty();
            assertThat(decision.clarification()).isNotBlank();
        }
    }

    @Test
    void missingParametersRemainStructured() {
        var decision = parser.parse("{\"intents\":[\"OPERATION_QUERY\"],"
                + "\"missingParameters\":[\"garageId\"],\"clarification\":\"请选择车库\"}", 3);
        assertThat(decision.missingParameters()).containsExactly("garageId");
        assertThat(decision.clarification()).isEqualTo("请选择车库");
    }
}
