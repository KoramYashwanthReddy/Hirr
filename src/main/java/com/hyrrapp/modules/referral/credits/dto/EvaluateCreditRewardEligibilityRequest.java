package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluateCreditRewardEligibilityRequest {

    @NotNull(message = "Company ID is required")
    private Long companyId;

    @NotNull(message = "Campaign ID is required")
    private Long campaignId;

    private Long jobId;

    @NotNull(message = "Referral submission ID is required")
    private Long referralSubmissionId;

    @NotNull(message = "Referrer user ID is required")
    private Long referrerUserId;

    private Long candidateUserId;
    private String policyReference;
    private HirrCreditAccountType beneficiaryAccountType;
    private RewardMilestone achievedMilestone;
    private BigDecimal requestedCreditQuantity;
    private Boolean campaignActive;
    private Boolean duplicateEventDetected;
    private Boolean alreadyApprovedForMilestone;
    private Boolean fraudInvestigationOpen;
    private Boolean fraudConfirmed;
    private Boolean retentionSatisfied;
    private LocalDateTime evaluationTimestamp;
    private String sourceEventId;
}

