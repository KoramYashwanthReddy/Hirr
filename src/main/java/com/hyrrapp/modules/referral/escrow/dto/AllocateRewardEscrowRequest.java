package com.hyrrapp.modules.referral.escrow.dto;

import com.hyrrapp.modules.referral.escrow.enums.RewardType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AllocateRewardEscrowRequest {

    @NotNull(message = "Referral submission ID is required")
    private Long referralSubmissionId;

    private Long rewardEligibilityId;

    @Builder.Default
    private RewardType rewardType = RewardType.HIRING_MILESTONE;

    private String reservationReference;

    private String rewardObligationReference;

    @DecimalMin(value = "0.01", message = "Allocated amount must be greater than zero")
    private BigDecimal allocatedAmount;

    private String currency;

    @NotBlank(message = "Idempotency key is required")
    private String idempotencyKey;

    private String sourceEventId;

    private String correlationId;

    @Builder.Default
    private Integer retentionDays = 30;

    private String allocationReason;
}

