package com.hyrrapp.common.orchestration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrchestrationDashboardSummaryDto {
    private Long totalClusters;
    private Long activeServicesCount;
    private Long totalNetworkPolicies;
    private Long totalPromotions;
    private Double promotionSuccessRate;
    private String runtimeArchitecture;
    private String defaultUserPrivilege;
    private Boolean networkIsolationEnforced;
    private String productionHealthStatus;
    private List<ContainerServiceDto> services;
    private List<EnvironmentPromotionDto> recentPromotions;
}

