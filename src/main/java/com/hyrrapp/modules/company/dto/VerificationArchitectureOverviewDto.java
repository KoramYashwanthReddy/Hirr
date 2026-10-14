package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerificationArchitectureOverviewDto {

    private String moduleNumber;
    private String moduleName;
    private String version;
    private String architectureStatus;
    private LocalDateTime generatedAt;

    private List<AuditActivityDto> completedAuditActivities;
    private List<DomainAggregateDto> domainAggregates;
    private List<SecurityBoundaryDto> securityBoundaries;
    private List<ReusableComponentDto> reusedComponents;
    private List<ArchitecturalGapDto> identifiedGaps;
    private List<VerificationStageCatalogDto> plannedStages;
    private Map<String, Long> systemMetrics;
    private Map<String, Object> accessPolicySummary;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AuditActivityDto {
        private String category;
        private String description;
        private String inspectedArtifacts;
        private String status;
        private String findings;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DomainAggregateDto {
        private String name;
        private String primaryEntity;
        private String repository;
        private String responsibleTable;
        private String aggregateBoundary;
        private String transactionBoundary;
        private String status;
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SecurityBoundaryDto {
        private String name;
        private String rule;
        private String enforcementMechanism;
        private String status;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReusableComponentDto {
        private String name;
        private String category;
        private String packageLocation;
        private String reuseClassification;
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ArchitecturalGapDto {
        private String gapId;
        private String title;
        private String description;
        private String severity;
        private String resolutionModule;
        private String status;
    }
}
