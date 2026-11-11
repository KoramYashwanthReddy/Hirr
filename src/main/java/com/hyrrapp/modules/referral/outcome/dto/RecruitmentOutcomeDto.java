package com.hyrrapp.modules.referral.outcome.dto;

import com.hyrrapp.modules.referral.outcome.model.*;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentOutcomeDto {
    private Long id;
    private OutcomeTargetEntityType targetEntityType;
    private Long targetEntityId;
    private Long jobApplicationId;
    private Long referralSubmissionId;
    private Long companyId;
    private Long candidateUserId;
    private OutcomeCategory outcomeCategory;
    private String previousState;
    private String resultingState;
    private OutcomeSource outcomeSource;
    private OutcomeReasonCategory reasonCategory;
    private String reasonDetails;
    private String policyVersion;
    private LocalDateTime effectiveAt;
    private OutcomeVerificationStatus verificationStatus;
    private String evidenceReference;
    private ReferralPolicyImpact referralImpactStatus;
    private Long actorUserId;
    private Boolean isCorrection;
    private Long correctedOutcomeId;
    private String idempotencyKey;
    private String correlationId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

