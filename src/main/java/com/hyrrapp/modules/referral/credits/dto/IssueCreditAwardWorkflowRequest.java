package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.HirrCreditSourceType;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IssueCreditAwardWorkflowRequest {

    @NotNull(message = "referralSubmissionId is required")
    private Long referralSubmissionId;

    @NotNull(message = "qualifyingMilestone is required")
    private RewardMilestone qualifyingMilestone;

    private String sourceEligibilityType;
    private Long sourceEligibilityId;
    private HirrCreditSourceType sourceType;

    private String sourceEventId;
    private String policyReference;

    private BigDecimal overrideCreditQuantity;

    private Boolean autoApproveIfRequired;
    private String approvalNotes;
    private String issuanceNotes;

    @NotBlank(message = "idempotencyKey is required")
    private String idempotencyKey;
}

