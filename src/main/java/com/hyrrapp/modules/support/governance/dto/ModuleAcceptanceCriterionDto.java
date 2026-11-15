package com.hyrrapp.modules.support.governance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ModuleAcceptanceCriterionDto {
    private int moduleNumber;
    private String moduleName;
    private String scope;
    private String prerequisites;
    private String acceptanceStatus;
    private String releaseBlockingCriteria;
    private String verificationEvidence;
}

