package com.hyrrapp.modules.support.sla.compliance.investigation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateInvestigationRequest {

    @NotBlank(message = "Breach ID is required")
    private String breachId;

    private Long assignedInvestigatorId;
    private String assignedInvestigatorName;
    private String summary;
    private BreachCauseClassification causeClassification;
    private String findings;
    private List<String> evidenceReferences;
}

