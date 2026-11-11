package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.RiskAssessmentStatus;
import com.hyrrapp.modules.referral.model.RiskCategory;
import com.hyrrapp.modules.referral.model.RiskRecommendedAction;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralRiskAssessmentDto {
    private Long id;
    private String assessmentReference;
    private Long companyId;
    private Long referralId;
    private Long campaignId;
    private String activityType;
    private String activityReference;
    private RiskAssessmentStatus assessmentStatus;
    private Integer riskScore;
    private RiskCategory riskCategory;
    private RiskRecommendedAction recommendedAction;
    private Boolean requiresHumanReview;
    private String ruleSetVersion;
    private String scoringPolicyVersion;
    private String algorithmVersion;
    private String explanationSummary;
    private String idempotencyKey;
    private Long assessedByUserId;
    private LocalDateTime assessedAt;
    private LocalDateTime createdAt;

    @Builder.Default
    private List<ReferralRiskFindingDto> findings = new ArrayList<>();
}

