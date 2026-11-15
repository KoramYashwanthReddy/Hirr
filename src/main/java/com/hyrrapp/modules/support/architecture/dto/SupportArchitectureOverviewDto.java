package com.hyrrapp.modules.support.architecture.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportArchitectureOverviewDto {
    private String system;
    private int phase;
    private int module;
    private int roadmapTotalModules;
    private int roadmapTotalPhases;
    private String version;
    private int totalBoundedContexts;
    private int totalCandidateServices;
    private int totalDomainEvents;
    private int totalDataOwnershipItems;
    private List<BoundedContextDto> boundedContexts;
    private List<CandidateServiceDto> candidateServices;
    private List<DomainEventDefinitionDto> domainEvents;
    private List<DataOwnershipItemDto> dataOwnership;
    private ArchitectureValidationReportDto validationReport;
}

