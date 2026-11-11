package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditSourceType;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IssueReferralCreditAwardRequest {

    @NotNull
    private Long companyId;

    @NotNull
    private Long campaignId;

    private Long jobId;

    @NotNull
    private Long referralSubmissionId;

    @NotNull
    private Long referrerUserId;

    private Long candidateUserId;

    @Builder.Default
    private HirrCreditAccountType accountType = HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT;

    @Builder.Default
    private HirrCreditSourceType sourceType = HirrCreditSourceType.REFERRAL_HIRING_REWARD;

    @Builder.Default
    private String sourceEligibilityType = "HIRING_REWARD";

    private Long sourceEligibilityId;

    @Builder.Default
    private RewardMilestone qualifyingMilestone = RewardMilestone.CANDIDATE_HIRED;

    private String policyReference;

    private BigDecimal explicitCreditQuantity;

    private String unitLabel;

    private Integer retentionDaysOverride;

    private Boolean retentionAlreadySatisfied;

    private LocalDateTime retentionStartAt;

    private Boolean fraudInvestigationOpen;

    private Boolean fraudConfirmed;

    private Long monetaryAllocationId;

    private Long monetaryPayableId;

    private String monetaryCorrelationRef;

    private String sourceEventId;

    @NotBlank
    private String idempotencyKey;
}

