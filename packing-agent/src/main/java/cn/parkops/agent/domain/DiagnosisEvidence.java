package cn.parkops.agent.domain;

import java.util.List;

public record DiagnosisEvidence(List<String> observations, List<String> possibleCauses,
                               List<InspectionItem> verificationItems) {
    public DiagnosisEvidence {
        observations = List.copyOf(observations);
        possibleCauses = List.copyOf(possibleCauses);
        verificationItems = List.copyOf(verificationItems);
    }
}
