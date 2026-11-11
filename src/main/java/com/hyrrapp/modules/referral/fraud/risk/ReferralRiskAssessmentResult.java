package com.hyrrapp.modules.referral.fraud.risk;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Comprehensive risk assessment evaluation dossier for a referral submission (Module 100).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralRiskAssessmentResult {
    private Long referralId;
    private Long companyId;
    private Long referrerUserId;
    private int totalRiskScore;
    private RiskTier riskTier;
    private RiskRecommendation recommendation;
    private List<RiskRuleEvaluationResult> triggeredRules;
    private String summaryRationale;
    private LocalDateTime evaluatedAt;
    private String associatedCaseReference;
}

