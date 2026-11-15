package com.hyrrapp.modules.support.sla.compliance.investigation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateInvestigationRequest {

    private String summary;
    private BreachCauseClassification causeClassification;
    private String findings;
    private List<String> evidenceReferences;
}

