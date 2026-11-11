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
public class ReferralIdentitySummaryDto {

    private Long companyId;
    private long totalEvaluations;
    private long selfReferralsDetected;
    private long reviewsRequired;
    private long cleanEvaluations;
    private long insufficientEvidenceCount;
    private Map<String, Long> relationshipBreakdown;
    private Map<String, Long> verificationStatusBreakdown;
}

