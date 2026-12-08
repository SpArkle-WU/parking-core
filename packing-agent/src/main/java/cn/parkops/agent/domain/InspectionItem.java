package cn.parkops.agent.domain;

import java.util.List;

/** A proposed human check, never a claim that the check has been performed. */
public record InspectionItem(String id, String action, String expectedResult, List<String> citationIds) {
    public InspectionItem {
        citationIds = citationIds == null ? List.of() : List.copyOf(citationIds);
    }
}
