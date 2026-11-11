package com.hyrrapp.modules.referral.outcome.dto;

import com.hyrrapp.modules.referral.outcome.model.OutcomeVerificationStatus;
import com.hyrrapp.modules.referral.outcome.model.ReferralPolicyImpact;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EarlyTerminationDto {
    private Long id;
    private Long jobApplicationId;
    private Long referralSubmissionId;
    private Long joiningConfirmationId;
    private Long companyId;
    private Long candidateUserId;
    private LocalDate joiningDate;
    private LocalDate terminationDate;
    private Integer daysEmployed;
    private Integer requiredRetentionDays;
    private Boolean retentionPeriodMet;
    private String terminationReasonCategory;
    private String terminationDetails;
    private String evidenceReference;
    private OutcomeVerificationStatus verificationStatus;
    private ReferralPolicyImpact rewardPolicyImpact;
    private Long reportedByUserId;
    private Long reviewedByUserId;
    private LocalDateTime reviewedAt;
    private String reviewNotes;
    private String idempotencyKey;
    private String correlationId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

