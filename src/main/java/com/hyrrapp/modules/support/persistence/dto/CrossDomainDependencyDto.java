package com.hyrrapp.modules.support.persistence.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrossDomainDependencyDto {
    private String sourceDomain;
    private String targetDomain;
    private String interactionType;
    private String integrationMechanism;
    private boolean compliantWithGovernance;
    private String riskEvaluation;
}

