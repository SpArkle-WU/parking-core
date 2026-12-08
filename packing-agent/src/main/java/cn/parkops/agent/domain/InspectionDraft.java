package cn.parkops.agent.domain;

public record InspectionDraft(String orderNo, long garageId, long deviceId,
                              String inspectionType, String priority, String description,
                              Long alarmId, Long resolutionId, java.util.List<InspectionItem> inspectionItems) {
    public InspectionDraft {
        inspectionItems = inspectionItems == null ? java.util.List.of() : java.util.List.copyOf(inspectionItems);
    }
    public InspectionDraft(String orderNo, long garageId, long deviceId, String inspectionType, String priority, String description) {
        this(orderNo, garageId, deviceId, inspectionType, priority, description, null, null, java.util.List.of());
    }
}
