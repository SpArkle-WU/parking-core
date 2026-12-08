package cn.parkops.mcp.client;

import cn.parkops.mcp.config.McpProperties;
import cn.parkops.mcp.security.McpRequestContext;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class ParkingCoreClient {
    private final RestClient client;

    public ParkingCoreClient(RestClient.Builder builder, McpProperties properties) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.connectTimeout());
        factory.setReadTimeout(properties.responseTimeout());
        this.client = builder.baseUrl(properties.coreBaseUrl()).requestFactory(factory)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE).build();
    }

    public JsonNode rows(String authorization, String path, Map<String, ?> query) {
        JsonNode response = get(authorization, path, query);
        JsonNode rows = response.path("rows");
        if (!rows.isArray()) throw new IllegalStateException("停车业务返回格式错误");
        return rows;
    }

    private JsonNode get(String authorization, String path, Map<String, ?> query) {
        try {
            JsonNode response = client.get().uri(builder -> {
                builder.path(path);
                query.forEach((name, value) -> builder.queryParam(name, value));
                return builder.build();
            }).header(HttpHeaders.AUTHORIZATION, authorization).retrieve()
                    .body(JsonNode.class);
            if (response == null || response.path("code").asInt(500) != 200) {
                throw new IllegalStateException("停车业务服务调用失败");
            }
            return response;
        } catch (IllegalStateException error) {
            throw error;
        } catch (Exception error) {
            throw new IllegalStateException("停车业务服务暂时不可用");
        }
    }

    public JsonNode garages(String authorization) { return rows(authorization, "/business/parkingGarage/list", page()); }
    public JsonNode parkingSpots(String authorization, long garageId) { return rows(authorization, "/business/parkingSpot/list", scoped(garageId)); }
    public JsonNode devices(String authorization, long garageId) { return rows(authorization, "/business/device/list", scoped(garageId)); }
    public JsonNode sensors(String authorization, long garageId) { return rows(authorization, "/business/sensor/list", scoped(garageId)); }
    public JsonNode sensorData(String authorization, long garageId, Long sensorId) {
        Map<String, Object> query = scoped(garageId);
        if (sensorId != null) query.put("sensorId", sensorId);
        return rows(authorization, "/business/sensorData/list", query);
    }
    public JsonNode activeAlarms(String authorization, long garageId) {
        Map<String, Object> query = scoped(garageId);
        query.put("status", "ACTIVE");
        return rows(authorization, "/business/alarmEvent", query);
    }
    private static Map<String, Object> scoped(long garageId) {
        Map<String, Object> query = page();
        query.put("garageId", garageId);
        return query;
    }
    private static Map<String, Object> page() {
        Map<String, Object> page = new LinkedHashMap<>();
        page.put("pageNum", 1); page.put("pageSize", 100);
        return page;
    }
}
