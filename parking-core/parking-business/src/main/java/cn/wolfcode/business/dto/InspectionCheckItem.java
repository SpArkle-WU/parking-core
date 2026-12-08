package cn.wolfcode.business.dto;

import lombok.Data;
import java.util.List;

@Data
public class InspectionCheckItem {
    private String id;
    private String action;
    private String expectedResult;
    private List<String> citationIds;
}
