package cn.parkops.agent.client;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.Map;

public interface ParkingBusinessOperations {
    ParkingPrincipal currentUser(String authorization);
    JsonNode garages(String authorization);
    JsonNode parkingSpots(String authorization, long garageId);
    JsonNode devices(String authorization, long garageId);
    JsonNode sensors(String authorization, long garageId);
    JsonNode sensorData(String authorization, long garageId, Long sensorId);
    JsonNode activeAlarms(String authorization, long garageId);
    default JsonNode accessibleGarages(String authorization) {
        throw new UnsupportedOperationException("accessibleGarages is not implemented");
    }
    default JsonNode parkingSpotSummary(String authorization, long garageId) {
        throw new UnsupportedOperationException("parkingSpotSummary is not implemented");
    }
    default JsonNode deviceCount(String authorization, long garageId) {
        throw new UnsupportedOperationException("deviceCount is not implemented");
    }
    default JsonNode activeAlarmCount(String authorization, long garageId) {
        throw new UnsupportedOperationException("activeAlarmCount is not implemented");
    }
    default JsonNode deviceDetail(String authorization, long deviceId) {
        throw new UnsupportedOperationException("deviceDetail is not implemented");
    }
    default JsonNode alarmDetail(String authorization, long alarmId) {
        throw new UnsupportedOperationException("alarmDetail is not implemented");
    }
    default JsonNode dailySummary(String authorization, long garageId, String date) {
        throw new UnsupportedOperationException("dailySummary is not implemented");
    }
    default JsonNode saveDailyReport(String authorization, Map<String, ?> body) {
        throw new UnsupportedOperationException("saveDailyReport is not implemented");
    }
    JsonNode createInspectionOrder(String authorization, Map<String, ?> body);
    default JsonNode createInspectionOrderIdempotently(String authorization, Map<String, ?> body) {
        return createInspectionOrder(authorization, body);
    }
    default JsonNode createAlarmResolution(String authorization, Map<String, ?> body) {
        throw new UnsupportedOperationException("createAlarmResolution is not implemented");
    }
    default JsonNode linkAlarmResolutionOrder(String authorization, long resolutionId, long orderId) {
        throw new UnsupportedOperationException("linkAlarmResolutionOrder is not implemented");
    }
    default JsonNode confirmResolutionInspection(String authorization, long resolutionId, Map<String, ?> body) {
        throw new UnsupportedOperationException("confirmResolutionInspection is not implemented");
    }
    default JsonNode inspectionProgress(String authorization, long orderId) {
        throw new UnsupportedOperationException("inspectionProgress is not implemented");
    }
    default JsonNode resolutionProgress(String authorization, long resolutionId) {
        throw new UnsupportedOperationException("resolutionProgress is not implemented");
    }
    JsonNode submitInspectionAudit(String authorization, long orderId, long assigneeId);
}
