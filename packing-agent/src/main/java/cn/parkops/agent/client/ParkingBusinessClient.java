package cn.parkops.agent.client;

import cn.parkops.agent.config.AgentProperties;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Component
public class ParkingBusinessClient implements ParkingBusinessOperations {
    private final RestClient client;

    public ParkingBusinessClient(RestClient.Builder builder, AgentProperties properties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.connectTimeout());
        requestFactory.setReadTimeout(properties.responseTimeout());
        this.client = builder.baseUrl(properties.coreBaseUrl())
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    public ParkingPrincipal currentUser(String authorization) {
        JsonNode response = get("/getInfo", authorization, Map.of());
        JsonNode user = response.path("user");
        long userId = user.path("userId").asLong(0);
        if (userId <= 0) throw new ParkingCoreException(502, "业务服务返回了无效用户身份");
        return new ParkingPrincipal(userId, user.path("userName").asText(""));
    }

    public JsonNode garages(String authorization) {
        return rows(get("/business/parkingGarage/list", authorization, page()));
    }

    public JsonNode parkingSpots(String authorization, long garageId) {
        return rows(get("/business/parkingSpot/list", authorization,
                Map.of("garageId", garageId, "pageNum", 1, "pageSize", 100)));
    }

    public JsonNode devices(String authorization, long garageId) {
        return rows(get("/business/device/list", authorization,
                Map.of("garageId", garageId, "pageNum", 1, "pageSize", 100)));
    }

    public JsonNode sensors(String authorization, long garageId) {
        return rows(get("/business/sensor/list", authorization,
                Map.of("garageId", garageId, "pageNum", 1, "pageSize", 100)));
    }

    public JsonNode sensorData(String authorization, long garageId, Long sensorId) {
        Map<String, Object> query = new java.util.LinkedHashMap<>();
        query.put("garageId", garageId);
        query.put("pageNum", 1);
        query.put("pageSize", 100);
        if (sensorId != null) query.put("sensorId", sensorId);
        return rows(get("/business/sensorData/list", authorization, query));
    }

    public JsonNode activeAlarms(String authorization, long garageId) {
        return rows(get("/business/alarmEvent", authorization,
                Map.of("garageId", garageId, "status", "ACTIVE", "pageNum", 1, "pageSize", 100)));
    }

    @Override
    public JsonNode accessibleGarages(String authorization) {
        var result = com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.arrayNode();
        java.util.Set<Long> ids = new java.util.HashSet<>();
        for (int pageNumber = 1; pageNumber <= 100; pageNumber++) {
            JsonNode response = get("/business/parkingGarage/list", authorization,
                    Map.of("pageNum", pageNumber, "pageSize", 100));
            JsonNode pageRows = rows(response);
            long total = total(response);
            for (JsonNode garage : pageRows) {
                JsonNode id = garage.get("id");
                if (id == null || !id.isIntegralNumber() || !id.canConvertToLong() || id.asLong() <= 0
                        || !ids.add(id.asLong())) {
                    throw new ParkingCoreException(502, "车库分页数据无效或重复，请重试");
                }
                result.add(garage);
            }
            if (result.size() == total) return result;
            if (pageRows.isEmpty() || result.size() > total) break;
        }
        throw new ParkingCoreException(502, "车库列表过大或分页数据变化，无法返回完整列表");
    }

    @Override
    public JsonNode parkingSpotSummary(String authorization, long garageId) {
        requirePositive(garageId);
        return get("/business/parkingSpot/available/" + garageId, authorization, Map.of()).path("data");
    }

    @Override
    public JsonNode deviceCount(String authorization, long garageId) {
        requirePositive(garageId);
        JsonNode response = get("/business/device/list", authorization,
                Map.of("garageId", garageId, "pageNum", 1, "pageSize", 1));
        return countResult(response);
    }

    @Override
    public JsonNode activeAlarmCount(String authorization, long garageId) {
        requirePositive(garageId);
        JsonNode response = get("/business/alarmEvent", authorization,
                Map.of("garageId", garageId, "status", "ACTIVE", "pageNum", 1, "pageSize", 1));
        return countResult(response);
    }

    @Override
    public JsonNode deviceDetail(String authorization, long deviceId) {
        requirePositive(deviceId);
        return get("/business/device/" + deviceId, authorization, Map.of()).path("data");
    }

    private static void requirePositive(long id) {
        if (id <= 0) throw new IllegalArgumentException("ID必须是正整数");
    }

    private static long total(JsonNode response) {
        JsonNode value = response.get("total");
        if (value == null || !value.isIntegralNumber() || !value.canConvertToLong() || value.asLong() < 0) {
            throw new ParkingCoreException(502, "业务服务未返回有效总数量");
        }
        return value.asLong();
    }

    private static JsonNode countResult(JsonNode response) {
        return com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode().put("total", total(response));
    }

    @Override
    public JsonNode alarmDetail(String authorization, long alarmId) {
        if (alarmId <= 0) throw new IllegalArgumentException("告警ID必须为正数");
        return get("/business/alarmEvent/" + alarmId, authorization, Map.of()).path("data");
    }

    @Override
    public JsonNode dailySummary(String authorization, long garageId, String date) {
        if (garageId <= 0) throw new IllegalArgumentException("车库ID必须为正数");
        if (!org.springframework.util.StringUtils.hasText(date) || !date.matches("\\d{4}-\\d{2}-\\d{2}")) {
            throw new IllegalArgumentException("统计日期格式必须为yyyy-MM-dd");
        }
        return get("/business/operations/daily-summary", authorization,
                Map.of("garageId", garageId, "date", date)).path("data");
    }

    @Override
    public JsonNode saveDailyReport(String authorization, Map<String, ?> body) {
        return post("/business/operations/daily-report", authorization, body).path("data");
    }

    @Override
    public JsonNode createInspectionOrder(String authorization, Map<String, ?> body) {
        return post("/business/inspectionOrder", authorization, body);
    }

    @Override
    public JsonNode createInspectionOrderIdempotently(String authorization, Map<String, ?> body) {
        return post("/business/inspectionOrder/confirmed-create", authorization, body);
    }

    @Override
    public JsonNode createAlarmResolution(String authorization, Map<String, ?> body) {
        return post("/business/alarmResolution", authorization, body).path("data");
    }

    @Override
    public JsonNode linkAlarmResolutionOrder(String authorization, long resolutionId, long orderId) {
        if (resolutionId <= 0 || orderId <= 0) throw new IllegalArgumentException("处置记录ID和工单ID必须为正数");
        return put("/business/alarmResolution/" + resolutionId + "/inspection-order/" + orderId,
                authorization, Map.of()).path("data");
    }

    @Override public JsonNode confirmResolutionInspection(String authorization, long resolutionId, Map<String, ?> body) {
        requirePositive(resolutionId);
        return post("/business/alarmResolution/" + resolutionId + "/confirmed-inspection", authorization, body);
    }

    @Override public JsonNode inspectionProgress(String authorization, long orderId) {
        requirePositive(orderId);
        return get("/business/inspectionOrder/" + orderId + "/progress", authorization, Map.of()).path("data");
    }

    @Override public JsonNode resolutionProgress(String authorization, long resolutionId) {
        requirePositive(resolutionId);
        return get("/business/alarmResolution/" + resolutionId + "/progress", authorization, Map.of()).path("data");
    }

    @Override
    public JsonNode submitInspectionAudit(String authorization, long orderId, long assigneeId) {
        if (orderId <= 0 || assigneeId <= 0) throw new IllegalArgumentException("工单ID和审批人ID必须为正数");
        return post("/business/inspectionOrder/submitAudit/" + orderId, authorization, Map.of(),
                Map.of("assigneeId", assigneeId));
    }

    private JsonNode get(String path, String authorization, Map<String, ?> query) {
        requireBearer(authorization);
        try {
            JsonNode response = client.get().uri(builder -> {
                        builder.path(path);
                        query.forEach((name, value) -> builder.queryParam(name, value));
                        return builder.build();
                    }).header(HttpHeaders.AUTHORIZATION, authorization)
                    .retrieve()
                    .onStatus(status -> status.value() == 401 || status.value() == 403,
                            (request, clientResponse) -> {
                                throw new ParkingCoreException(clientResponse.getStatusCode().value(), "登录状态无效或无权访问");
                            })
                    .onStatus(status -> status.isError(),
                            (request, clientResponse) -> {
                                throw new ParkingCoreException(clientResponse.getStatusCode().value(), "停车业务服务调用失败");
                            })
                    .body(JsonNode.class);
            if (response == null) throw new ParkingCoreException(502, "停车业务服务没有返回数据");
            int code = response.path("code").asInt(500);
            if (code != 200) throw new ParkingCoreException(code == 401 ? 401 : 502,
                    response.path("msg").asText("停车业务服务调用失败"));
            return response;
        } catch (ParkingCoreException error) {
            throw error;
        } catch (Exception error) {
            throw new ParkingCoreException(502, "停车业务服务暂时不可用");
        }
    }

    private JsonNode post(String path, String authorization, Map<String, ?> body) {
        return post(path, authorization, body, Map.of());
    }

    private JsonNode post(String path, String authorization, Map<String, ?> body, Map<String, ?> query) {
        requireBearer(authorization);
        try {
            JsonNode response = client.post().uri(builder -> {
                        builder.path(path);
                        query.forEach((name, value) -> builder.queryParam(name, value));
                        return builder.build();
                    })
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body == null ? Map.of() : body)
                    .retrieve()
                    .onStatus(status -> status.value() == 401 || status.value() == 403,
                            (request, clientResponse) -> {
                                throw new ParkingCoreException(clientResponse.getStatusCode().value(), "登录状态无效或无权访问");
                            })
                    .onStatus(status -> status.isError(),
                            (request, clientResponse) -> {
                                throw new ParkingCoreException(clientResponse.getStatusCode().value(), "停车业务服务调用失败");
                            })
                    .body(JsonNode.class);
            if (response == null) throw new ParkingCoreException(502, "停车业务服务没有返回数据");
            int code = response.path("code").asInt(500);
            if (code != 200) throw new ParkingCoreException(code == 401 ? 401 : 502,
                    response.path("msg").asText("停车业务服务调用失败"));
            return response;
        } catch (ParkingCoreException error) {
            throw error;
        } catch (Exception error) {
            throw new ParkingCoreException(502, "停车业务服务暂时不可用");
        }
    }

    private JsonNode put(String path, String authorization, Map<String, ?> body) {
        requireBearer(authorization);
        try {
            JsonNode response = client.put().uri(path)
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body == null ? Map.of() : body)
                    .retrieve()
                    .onStatus(status -> status.value() == 401 || status.value() == 403,
                            (request, clientResponse) -> {
                                throw new ParkingCoreException(clientResponse.getStatusCode().value(), "登录状态无效或无权访问");
                            })
                    .onStatus(status -> status.isError(),
                            (request, clientResponse) -> {
                                throw new ParkingCoreException(clientResponse.getStatusCode().value(), "停车业务服务调用失败");
                            })
                    .body(JsonNode.class);
            if (response == null) throw new ParkingCoreException(502, "停车业务服务没有返回数据");
            int code = response.path("code").asInt(500);
            if (code != 200) throw new ParkingCoreException(code == 401 ? 401 : 502,
                    response.path("msg").asText("停车业务服务调用失败"));
            return response;
        } catch (ParkingCoreException error) {
            throw error;
        } catch (Exception error) {
            throw new ParkingCoreException(502, "停车业务服务暂时不可用");
        }
    }

    private static JsonNode rows(JsonNode response) {
        JsonNode rows = response.path("rows");
        if (!rows.isArray()) throw new ParkingCoreException(502, "停车业务服务返回格式错误");
        return rows;
    }

    private static Map<String, ?> page() {
        return Map.of("pageNum", 1, "pageSize", 100);
    }

    public static void requireBearer(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")
                || authorization.length() <= 7 || authorization.length() > 4096) {
            throw new ParkingCoreException(401, "缺少有效登录凭据");
        }
    }
}
