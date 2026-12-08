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

class ParkingDiagnosisToolsTest {
    private final FakeBusiness business = new FakeBusiness();
    private final ParkingDiagnosisTools tools = new ParkingDiagnosisTools(business);
    private final ToolContext context = new ToolContext(Map.of(
            AbstractAgent.AUTHORIZATION_CONTEXT, "Bearer diagnosis-token"));

    @Test
    void readsSensorEvidenceWithInboundAuthorization() throws Exception {
        var rows = new ObjectMapper().readTree("[{\"id\":14,\"alarmLevel\":\"2\"}]");
        business.result = rows;
        ToolResult result = tools.listSensorData(1001L, 14L, context);
        assertThat(result.data()).isSameAs(rows);
        assertThat(result.source()).isEqualTo("parking-core:/business/sensorData/list");
        assertThat(business.authorization).isEqualTo("Bearer diagnosis-token");
        assertThat(business.sensorId).isEqualTo(14L);
    }

    @Test
    void rejectsInvalidSensorIdWithoutCallingBusinessService() {
        assertThatThrownBy(() -> tools.listSensorData(1001L, 0L, context))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(business.calls).isZero();
    }

    private static final class FakeBusiness implements ParkingBusinessOperations {
        private com.fasterxml.jackson.databind.JsonNode result;
        private String authorization;
        private long sensorId;
        private int calls;
        private com.fasterxml.jackson.databind.JsonNode called(String auth, Long sensor) {
            authorization = auth; sensorId = sensor == null ? 0 : sensor; calls++; return result;
        }
        @Override public ParkingPrincipal currentUser(String auth) { throw new UnsupportedOperationException(); }
        @Override public com.fasterxml.jackson.databind.JsonNode garages(String auth) { return called(auth, null); }
        @Override public com.fasterxml.jackson.databind.JsonNode parkingSpots(String auth, long garage) { return called(auth, null); }
        @Override public com.fasterxml.jackson.databind.JsonNode devices(String auth, long garage) { return called(auth, null); }
        @Override public com.fasterxml.jackson.databind.JsonNode sensors(String auth, long garage) { return called(auth, null); }
        @Override public com.fasterxml.jackson.databind.JsonNode sensorData(String auth, long garage, Long sensor) { return called(auth, sensor); }
        @Override public com.fasterxml.jackson.databind.JsonNode activeAlarms(String auth, long garage) { return called(auth, null); }
        @Override public com.fasterxml.jackson.databind.JsonNode createInspectionOrder(String auth, java.util.Map<String, ?> body) { throw new UnsupportedOperationException(); }
        @Override public com.fasterxml.jackson.databind.JsonNode submitInspectionAudit(String auth, long orderId, long assigneeId) { throw new UnsupportedOperationException(); }
    }
}