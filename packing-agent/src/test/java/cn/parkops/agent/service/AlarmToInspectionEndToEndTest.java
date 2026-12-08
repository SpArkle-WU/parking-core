package cn.parkops.agent.service;

import cn.parkops.agent.agent.DeviceDiagnosisAgent;
import cn.parkops.agent.client.*;
import cn.parkops.agent.config.AgentProperties;
import cn.parkops.agent.domain.*;
import cn.parkops.agent.knowledge.*;
import cn.parkops.agent.monitor.AgentRuntimeMetrics;
import cn.parkops.agent.web.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestClient;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Real controllers/workflows/parser/client; paid model, Redis and Core HTTP are test boundaries. */
class AlarmToInspectionEndToEndTest {
    final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    HttpServer core;
    MockMvc mvc;
    final AtomicInteger creates = new AtomicInteger();
    final AtomicReference<JsonNode> evidence = new AtomicReference<>();
    final AtomicReference<JsonNode> confirmed = new AtomicReference<>();
    String alarmStatus = "ACTIVE";
    DeviceDiagnosisAgent diagnosis;

    @BeforeEach void setup() throws Exception {
        core = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        core.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            String json;
            if (!"Bearer test".equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
                exchange.sendResponseHeaders(401, -1); exchange.close(); return;
            }
            if (path.equals("/getInfo")) json = "{\"code\":200,\"user\":{\"userId\":7}}";
            else if (path.equals("/business/alarmEvent/5")) json = "{\"code\":200,\"data\":{\"id\":5,\"garageId\":2,\"deviceId\":17,\"status\":\"" + alarmStatus + "\",\"ruleCode\":\"POWER\"}}";
            else if (path.equals("/business/alarmResolution")) {
                evidence.set(mapper.readTree(exchange.getRequestBody())); json = "{\"code\":200,\"data\":{\"id\":11}}";
            } else if (path.equals("/business/alarmResolution/11/confirmed-inspection")) {
                confirmed.set(mapper.readTree(exchange.getRequestBody())); creates.incrementAndGet();
                json = "{\"code\":200,\"data\":{\"id\":88}}";
            } else if (path.equals("/business/inspectionOrder/88/progress"))
                json = "{\"code\":200,\"data\":{\"approvalStatus\":\"DRAFT\",\"executionStatus\":\"NOT_STARTED\",\"verificationStatus\":\"PENDING\"}}";
            else { exchange.sendResponseHeaders(404, -1); exchange.close(); return; }
            byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length); exchange.getResponseBody().write(bytes); exchange.close();
        });
        core.start();
        var business = new ParkingBusinessClient(RestClient.builder(), new AgentProperties(
                "http://127.0.0.1:" + core.getAddress().getPort(), Duration.ofSeconds(2), Duration.ofSeconds(2), 3));
        var workflow = new InspectionWorkflowService(business, new InspectionWorkflowServiceTest.MemoryStore());
        var knowledge = mock(LocalKnowledgeBase.class);
        when(knowledge.search(anyString(), eq(4))).thenReturn(List.of(new KnowledgeSnippet("规程", "manual.md", "v2", "电源检查",
                "先断电检查接线", 1, List.of("电源"), "manual/v2")));
        diagnosis = mock(DeviceDiagnosisAgent.class);
        when(diagnosis.process(any())).thenReturn("""
            {"observations":["告警活动，现场供电待核实"],"possibleCauses":["推测接线松动"],
             "verificationItems":[{"action":"断电检查接线","expectedResult":"接线牢固","citationIds":["manual/v2"]}]}
            """);
        var alarmWorkflow = new AlarmResolutionWorkflowService(business, diagnosis, knowledge, workflow, mapper, new DiagnosisEvidenceParser(mapper));
        mvc = MockMvcBuilders.standaloneSetup(new P2BusinessController(business, alarmWorkflow, mock(DailyReportWorkflowService.class), new AgentRuntimeMetrics()),
                new InspectionController(business, workflow, new AgentRuntimeMetrics())).setControllerAdvice(new GlobalExceptionHandler()).build();
    }
    @AfterEach void cleanup() { core.stop(0); }

    @Test void activeAlarmThroughEvidenceDraftHumanConfirmationAndProgress() throws Exception {
        var response = resolve();
        String token = response.path("inspectionDraft").path("confirmationToken").asText();
        assertThat(token).isNotBlank();
        assertThat(creates.get()).isZero();
        assertThat(mapper.readTree(evidence.get().path("diagnosisContent").asText()).path("verificationItems").get(0).path("id").asText()).isEqualTo("V1");
        assertThat(mapper.readTree(evidence.get().path("knowledgeReferences").asText()).get(0).path("version").asText()).isEqualTo("v2");
        assertThat(response.path("inspectionDraft").path("draft").path("alarmId").asLong()).isEqualTo(5);
        for (int attempt = 0; attempt < 2; attempt++)
            mvc.perform(post("/api/agent/inspection/confirm").header("Authorization", "Bearer test")
                    .contentType("application/json").content(mapper.writeValueAsString(new InspectionConfirmationRequest(token))))
                    .andExpect(status().isOk());
        assertThat(creates.get()).isEqualTo(1);
        assertThat(confirmed.get().path("inspectionItems").get(0).path("action").asText()).isEqualTo("断电检查接线");
        var progress = mvc.perform(get("/api/agent/inspection/88/progress").header("Authorization", "Bearer test"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(progress).contains("DRAFT", "NOT_STARTED", "PENDING");
    }

    @Test void recoveredAlarmSavesEvidenceWithoutCreatingDraft() throws Exception {
        alarmStatus = "RECOVERED";
        assertThat(resolve().path("inspectionDraft").isNull()).isTrue();
        assertThat(evidence.get()).isNotNull();
        assertThat(creates.get()).isZero();
    }

    @Test void inventedCitationFailsBeforePersistenceAndOrderCreation() throws Exception {
        when(diagnosis.process(any())).thenReturn("""
            {"observations":[],"possibleCauses":[],"verificationItems":[
              {"action":"检查","expectedResult":"正常","citationIds":["invented"]}]}
            """);
        mvc.perform(post("/api/agent/alarm-resolution").header("Authorization", "Bearer test")
                .contentType("application/json").content("{\"alarmId\":5}" )).andExpect(status().isBadRequest());
        assertThat(evidence.get()).isNull(); assertThat(creates.get()).isZero();
    }

    private JsonNode resolve() throws Exception {
        String json = mvc.perform(post("/api/agent/alarm-resolution").header("Authorization", "Bearer test")
                .contentType("application/json").content("{\"alarmId\":5}" )).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return mapper.readTree(json);
    }
}
