package cn.parkops.agent.client;

import cn.parkops.agent.config.AgentProperties;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ParkingBusinessClientTest {
    private HttpServer server;
    private ParkingBusinessClient client;
    private final AtomicReference<String> authorization = new AtomicReference<>();
    private final AtomicReference<String> query = new AtomicReference<>();

    @BeforeEach
    void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/getInfo", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] body = "{\"code\":200,\"user\":{\"userId\":9,\"userName\":\"operator\"}}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.createContext("/business/device/list", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            query.set(exchange.getRequestURI().getQuery());
            byte[] body = "{\"code\":200,\"rows\":[{\"id\":3}],\"total\":1}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        var properties = new AgentProperties("http://127.0.0.1:" + server.getAddress().getPort(),
                Duration.ofSeconds(2), Duration.ofSeconds(2), 3);
        client = new ParkingBusinessClient(RestClient.builder(), properties);
    }

    @AfterEach
    void tearDown() { server.stop(0); }

    @Test
    void verifiesUserAndForwardsTheExactBearerCredential() {
        ParkingPrincipal principal = client.currentUser("Bearer opaque-token");
        assertThat(principal).isEqualTo(new ParkingPrincipal(9, "operator"));
        assertThat(authorization).hasValue("Bearer opaque-token");
    }

    @Test
    void usesAllowListedPathAndValidatedQuery() {
        assertThat(client.devices("Bearer opaque-token", 12).get(0).path("id").asInt()).isEqualTo(3);
        assertThat(query.get()).contains("garageId=12", "pageNum=1", "pageSize=100");
        assertThat(authorization).hasValue("Bearer opaque-token");
    }

    @Test
    void rejectsMalformedCredentialBeforeAnyHttpCall() {
        assertThatThrownBy(() -> client.currentUser("token"))
                .isInstanceOf(ParkingCoreException.class)
                .extracting(error -> ((ParkingCoreException) error).getStatus()).isEqualTo(401);
        assertThat(authorization).hasValue(null);
    }
}
