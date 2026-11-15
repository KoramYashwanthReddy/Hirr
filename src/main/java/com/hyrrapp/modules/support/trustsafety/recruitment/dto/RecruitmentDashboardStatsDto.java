package com.hyrrapp.modules.support.trustsafety.recruitment.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentDashboardStatsDto {

    private long totalRecruitmentInvestigations;
    private long fraudulentJobCount;
    private long suspiciousCompanyCount;
    private long recruitmentScamCount;
    private long employmentOfferFraudCount;
    private long unassignedCount;
    private long awaitingReviewCount;
    private long pendingRecommendationsCount;
    private long overdueCount;
    private long activeRiskIndicatorsCount;
    private long resolvedCount;
}

