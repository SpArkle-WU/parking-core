package cn.parkops.agent.tools;

import cn.parkops.agent.agent.AbstractAgent;
import cn.parkops.agent.client.ParkingBusinessOperations;
import cn.parkops.agent.client.ParkingPrincipal;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ParkingQueryToolsTest {
    private final FakeBusiness business = new FakeBusiness();
    private final ParkingQueryTools tools = new ParkingQueryTools(business);
    private final ToolContext context = new ToolContext(Map.of(
            AbstractAgent.AUTHORIZATION_CONTEXT, "Bearer inbound-token"));

    @Test
    void forwardsServerIdentityAndReturnsTimestampedData() throws Exception {
        var rows = new ObjectMapper().readTree("[{\"id\":7}]");
        business.result = rows;
        ToolResult result = tools.listDevices(2L, context);
        assertThat(result.data()).isSameAs(rows);
        assertThat(result.observedAt()).isNotNull();
        assertThat(business.authorization).isEqualTo("Bearer inbound-token");
        assertThat(business.garageId).isEqualTo(2L);
        assertThat(business.calls).isEqualTo(1);
    }

    @Test
    void invalidGarageIdDoesNotCallBusinessService() {
        assertThatThrownBy(() -> tools.listParkingSpots(0L, context))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> tools.listActiveAlarms(null, context))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(business.calls).isZero();
    }

    @Test
    void missingServerContextDoesNotCallBusinessService() {
        assertThatThrownBy(() -> tools.listGarages(new ToolContext(Map.of())))
                .isInstanceOf(IllegalStateException.class);
        assertThat(business.calls).isZero();
    }

    private static final class FakeBusiness implements ParkingBusinessOperations {
        private com.fasterxml.jackson.databind.JsonNode result;
        private String authorization;
        private long garageId;
        private int calls;
        private com.fasterxml.jackson.databind.JsonNode called(String auth, long garage) {
            authorization = auth; garageId = garage; calls++; return result;
        }
        @Override public ParkingPrincipal currentUser(String auth) { throw new UnsupportedOperationException(); }
        @Override public com.fasterxml.jackson.databind.JsonNode garages(String auth) { return called(auth, 0); }
        @Override public com.fasterxml.jackson.databind.JsonNode parkingSpots(String auth, long garage) { return called(auth, garage); }
        @Override public com.fasterxml.jackson.databind.JsonNode devices(String auth, long garage) { return called(auth, garage); }
        @Override public com.fasterxml.jackson.databind.JsonNode sensors(String auth, long garage) { return called(auth, garage); }
        @Override public com.fasterxml.jackson.databind.JsonNode sensorData(String auth, long garage, Long sensorId) { return called(auth, garage); }
        @Override public com.fasterxml.jackson.databind.JsonNode activeAlarms(String auth, long garage) { return called(auth, garage); }
        @Override public com.fasterxml.jackson.databind.JsonNode createInspectionOrder(String auth, java.util.Map<String, ?> body) { throw new UnsupportedOperationException(); }
        @Override public com.fasterxml.jackson.databind.JsonNode submitInspectionAudit(String auth, long orderId, long assigneeId) { throw new UnsupportedOperationException(); }
    }
}