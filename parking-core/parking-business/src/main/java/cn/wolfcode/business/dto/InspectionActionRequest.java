package cn.wolfcode.business.dto;

import lombok.Data;
import java.util.List;

@Data
public class InspectionActionRequest {
    private Integer version;
    private String content;
    private Boolean passed;
    private List<CheckResult> results;

    @Data
    public static class CheckResult {
        private String itemId;
        private String outcome;
        private String evidence;
    }
}
