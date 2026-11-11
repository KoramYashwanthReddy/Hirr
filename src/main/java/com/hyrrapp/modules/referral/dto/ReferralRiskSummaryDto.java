package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralRiskSummaryDto {
    private Long companyId;
    private long totalAssessedReferrals;
    private long requiresReviewCount;
    private long failedAssessmentsCount;
    private Map<String, Long> categoryDistribution;
    private double averageRiskScore;
    private String scoringPolicyVersion;
}

