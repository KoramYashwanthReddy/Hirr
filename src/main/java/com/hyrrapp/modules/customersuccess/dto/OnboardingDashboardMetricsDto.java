package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OnboardingDashboardMetricsDto {
    private long activeOnboardingsCount;
    private long completedOnboardingsCount;
    private long blockedOnboardingsCount;
    private long overdueRequiredMilestonesCount;
    private long unassignedOnboardingsCount;
    private long openBlockersCount;
    private long criticalBlockersCount;
    private long openRecommendationsCount;
    private long criticalRecommendationsCount;
    private Double averageOnboardingProgress;
    private Map<String, Long> onboardingsByStatus;
    private List<CompanyOnboardingDto> stalledOrBlockedOnboardings;
    private List<ProactiveRecommendationDto> urgentRecommendations;
}

