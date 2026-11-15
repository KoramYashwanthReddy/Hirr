package com.hyrrapp.common.closure.dto;

import lombok.*;
import java.time.Instant;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoadmapClosureSummaryDto {
    private String closureId;
    private String roadmapName;
    private Integer totalPhases;
    private Integer totalModules;
    private Integer modulesVerifiedComplete;
    private Integer modulesPendingVerification;
    private Integer modulesBlocked;
    private Double completionPercentage;
    private String frozenStatus;
    private Boolean noModule121Certified;
    private String leadArchitect;
    private Instant certifiedAt;
    private String formalRecommendation;
    private List<ProductionAcceptanceScorecardDto> domainScorecards;
    private List<ReleaseGateDto> releaseGates;
    private List<ReleaseDecisionDto> releaseDecisions;
    private List<ModuleAuditItemDto> moduleAudits;
    private List<DefectItemDto> defects;
    private List<RiskItemDto> risks;
}

