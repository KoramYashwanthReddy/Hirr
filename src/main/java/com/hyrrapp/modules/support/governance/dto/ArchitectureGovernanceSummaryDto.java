package com.hyrrapp.modules.support.governance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArchitectureGovernanceSummaryDto {
    private String system;
    private int phase;
    private int module;
    private int roadmapTotalModules;
    private int roadmapTotalPhases;
    private String version;
    private int totalAdrs;
    private int acceptedAdrs;
    private int proposedAdrs;
    private int totalNfrs;
    private int verifiedNfrs;
    private int totalAcceptanceModules;
    private int passedModules;
    private List<ArchitectureDecisionRecordDto> adrs;
    private List<NonFunctionalRequirementDto> nfrs;
    private List<ModuleAcceptanceCriterionDto> moduleAcceptanceCriteria;
    private GovernanceValidationReportDto validationReport;
}

